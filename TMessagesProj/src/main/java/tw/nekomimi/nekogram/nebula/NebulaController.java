package tw.nekomimi.nekogram.nebula;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.ImageReceiver;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;

import tw.nekomimi.nekogram.NekoConfig;
import tw.nekomimi.nekogram.nebula.NebulaCache.Key;

/** All state and callbacks live on the UI thread. Workers never retain a chat cell. */
public final class NebulaController {
    private static final NebulaCache cache = new NebulaCache();
    private static final Set<NebulaOverlay> visible = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<Key, Runnable> transientResults = new HashMap<>();
    private static final Map<Key, NebulaClient.Stage> pending = new HashMap<>();
    private static final ExecutorService uploads = Executors.newFixedThreadPool(2);

    private static class Http {
        static final NebulaClient client = new NebulaClient();
    }

    private static NebulaPhotoAccess access(MessageObject message) {
        long dialogId = message.getDialogId();
        var controller = MessagesController.getInstance(message.currentAccount);
        boolean noForwards = message.messageOwner.noforwards || controller.isPeerNoForwards(dialogId);
        return NebulaPhotoAccess.forPeer(dialogId < 0 ? controller.getChat(-dialogId) : null,
                dialogId > 0 && noForwards ? controller.getUser(dialogId) : null, noForwards);
    }

    static Key key(MessageObject message) {
        if (!NekoConfig.nebulaButton || message == null
                || message.messageOwner == null || !message.isSent() || message.sendPreview || message.previewForward
                || message.preview || message.isRepostPreview || message.useCustomPhoto || message.isSponsored()
                || message.isSecret() || DialogObject.isEncryptedDialog(message.getDialogId())
                || message.isHiddenSensitive()
                || message.hasMediaSpoilers() && !message.isMediaSpoilersRevealed
                || message.hasRevealedExtendedMedia()) return null;
        var media = MessageObject.getMedia(message.messageOwner);
        if (media == null || media.ttl_seconds != 0) return null;
        boolean video = message.type == MessageObject.TYPE_VIDEO || message.type == MessageObject.TYPE_GIF;
        long id;
        if (video && CheatbotLookup.enabled() && media instanceof TLRPC.TL_messageMediaDocument
                && media.document != null && media.document.key == null) {
            id = media.document.id;
        } else if (message.type == MessageObject.TYPE_PHOTO && media instanceof TLRPC.TL_messageMediaPhoto
                && media.photo != null) {
            id = media.photo.id;
        } else return null;
        if (id == 0 || access(message) == NebulaPhotoAccess.HIDDEN) return null;
        long user = UserConfig.getInstance(message.currentAccount).getClientUserId();
        return user == 0 ? null : new Key(message.currentAccount, user, id, video);
    }

    static void observe(NebulaOverlay overlay, boolean attached) {
        if (attached) visible.add(overlay);
        else visible.remove(overlay);
    }

    static CheatbotMedia visibleMedia(Key key) {
        for (NebulaOverlay overlay : visible) {
            var media = overlay.source(key);
            if (media != null) return media;
        }
        return null;
    }

    static void mediaVisible(Key key, boolean loaded) {
        if (CheatbotLookup.enabled() && !pending.containsKey(key) && !transientResults.containsKey(key)
                && result(key) == null) CheatbotLookup.visible(key, loaded);
    }

    public static void refreshVisiblePhotos() {
        if (!CheatbotLookup.enabled()) CheatbotLookup.clear(-1);
        for (NebulaOverlay overlay : new ArrayList<>(visible)) overlay.changed(null);
    }

    static void changed(Key key) {
        for (NebulaOverlay overlay : new ArrayList<>(visible)) overlay.changed(key);
    }

    static int buttonLabel(Key key) {
        NebulaClient.Stage stage = pending.get(key);
        if (stage == null) return R.string.NebulaSearch;
        return switch (stage) {
            case UPLOADING -> R.string.NebulaUploading;
            case SEARCHING -> R.string.NebulaSearching;
            case RETRYING -> R.string.NebulaRetrying;
        };
    }

    static NebulaResult result(Key key) {
        return key.video() ? null : cache.get(key);
    }

    static int notice(Key key, NebulaResult result) {
        if (!transientResults.containsKey(key)) return 0;
        return result == null ? R.string.NebulaTryAgain : R.string.NebulaNoMatch;
    }

    private static void brief(Key key) {
        Runnable old = transientResults.remove(key);
        if (old != null) AndroidUtilities.cancelRunOnUIThread(old);
        Runnable hide = () -> {
            transientResults.remove(key);
            changed(key);
        };
        transientResults.put(key, hide);
        AndroidUtilities.runOnUIThread(hide, 2500);
        changed(key);
    }

    // Return false only when the same photo needs explicit confirmation before upload.
    static boolean search(MessageObject message, ImageReceiver image, Key confirmed) {
        Key key = key(message);
        if (key == null || key.video() || pending.containsKey(key)) return true;
        NebulaResult saved = cache.get(key);
        if (saved != null) {
            if ("no_match".equals(saved.status)) brief(key);
            else changed(key);
            return true;
        }
        if (pending.size() >= 2) {
            brief(key);
            return true;
        }
        if (access(message) == NebulaPhotoAccess.CONFIRM && !key.equals(confirmed)) return false;
        CheatbotLookup.dismiss(key);
        var photo = MessageObject.getMedia(message.messageOwner).photo;
        var preferred = NebulaImageHelper.preferred(photo.sizes);
        ImageReceiver.BitmapHolder holder = image.getBitmapSafe();
        if (holder == null || holder.bitmap == null || holder.bitmap.isRecycled()) {
            if (holder != null) holder.release();
            brief(key);
            return true;
        }
        Runnable old = transientResults.remove(key);
        if (old != null) AndroidUtilities.cancelRunOnUIThread(old);
        pending.put(key, NebulaClient.Stage.UPLOADING);
        changed(key);
        uploads.execute(() -> {
            NebulaResult result = null;
            try {
                byte[] jpeg;
                try {
                    jpeg = NebulaImageHelper.jpeg(key.account(), preferred, holder.bitmap);
                } finally {
                    AndroidUtilities.runOnUIThread(holder::release);
                }
                if (UserConfig.getInstance(key.account()).getClientUserId() == key.user()) {
                    result = Http.client.identify(jpeg, stage -> AndroidUtilities.runOnUIThread(() -> {
                        NebulaClient.Stage oldStage = pending.get(key);
                        if (oldStage != null && oldStage != stage) {
                            pending.put(key, stage);
                            changed(key);
                        }
                    }));
                }
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (Exception | OutOfMemoryError unavailable) {
                // No photo, response data or account identifiers in logs or error reports.
            } finally {
                NebulaResult answer = result;
                AndroidUtilities.runOnUIThread(() -> {
                    if (pending.remove(key) == null || UserConfig.getInstance(key.account()).getClientUserId() != key.user()) return;
                    if (answer != null) cache.put(key, answer);
                    if (answer == null || "no_match".equals(answer.status)) brief(key);
                    else changed(key);
                });
            }
        });
        return true;
    }

    public static void logout(int account) {
        Contributions.logout(account);
        AndroidUtilities.runOnUIThread(() -> {
            pending.keySet().removeIf(key -> key.account() == account);
            transientResults.entrySet().removeIf(entry -> {
                if (entry.getKey().account() != account) return false;
                AndroidUtilities.cancelRunOnUIThread(entry.getValue());
                return true;
            });
            CheatbotLookup.clear(account);
            cache.clear(account);
        });
    }
}
