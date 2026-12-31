package tw.nekomimi.nekogram.nebula;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Toast;

import org.telegram.messenger.BuildVars;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MediaController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;

import java.io.File;

import static org.telegram.messenger.LocaleController.getString;

/** Save only the selected, downloaded attachment, never the rest of its album. */
public final class NebulaGallery {
    private NebulaGallery() {}

    public enum Target {
        PHOTO(0), VIDEO(1), DOWNLOADS(2);

        final int mediaType;
        Target(int mediaType) { this.mediaType = mediaType; }
    }

    // Snapshot the identity before showing the dialog. An edit can replace the attachment.
    record Item(long dialogId, int messageId, long mediaId, Target target) {}

    static Item item(long dialogId, TLRPC.Message owner, int type) {
        if (!DialogObject.isChatDialog(dialogId) || owner == null || owner.id <= 0
                || owner.ttl != 0 || owner.ttl_period != 0 || owner.destroyTime != 0
                || owner.destroyTimeMillis != 0 || owner.media == null || owner.media.ttl_seconds != 0
                || owner.media.live_photo) return null;
        if (owner.media instanceof TLRPC.TL_messageMediaPhoto media) {
            if (type != MessageObject.TYPE_PHOTO || media.photo == null || media.photo.id == 0
                    || media.document != null) return null;
            return new Item(dialogId, owner.id, media.photo.id, Target.PHOTO);
        }
        if (!(owner.media instanceof TLRPC.TL_messageMediaDocument media)
                || media.document == null || media.document.id == 0 || media.document.key != null
                || media.document.size <= 0) return null;
        Target target = switch (type) {
            case MessageObject.TYPE_VIDEO -> Target.VIDEO;
            case MessageObject.TYPE_FILE, MessageObject.TYPE_GIF, MessageObject.TYPE_MUSIC -> Target.DOWNLOADS;
            default -> null;
        };
        return target == null ? null : new Item(dialogId, owner.id, media.document.id, target);
    }

    private static Item selected(MessageObject message) {
        if (message == null || message.messageOwner == null) return null;
        Item selection = item(message.getDialogId(), message.messageOwner, message.type);
        if (selection == null || !message.isSent() || message.isLivePhoto() || message.isSponsored()
                || message.isSecret() || message.isSecretMedia() || message.isEphemeral()
                || message.preview || message.previewForward || message.sendPreview
                || message.isRepostPreview || message.useCustomPhoto || message.isHiddenSensitive()
                || message.hasRevealedExtendedMedia() || message.needDrawBluredPreview()
                || message.hasMediaSpoilers() && !message.isMediaSpoilersRevealed
                    && !message.isMediaSpoilersRevealedInSharedMedia) return null;
        return selection;
    }

    public static Target target(MessageObject message) {
        Item selection = selected(message);
        return selection == null ? null : selection.target;
    }

    public static boolean canSaveToGallery(MessageObject message) {
        Target target = target(message);
        return target == Target.PHOTO || target == Target.VIDEO;
    }

    public static void confirm(Activity activity, MessageObject message,
                               Utilities.Callback<AlertDialog.Builder> show, Utilities.Callback<Target> saved) {
        Item selection = selected(message);
        if (activity == null || activity.isFinishing() || selection == null) return;
        if ((Build.VERSION.SDK_INT <= 28 || BuildVars.NO_SCOPED_STORAGE)
                && activity.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 4);
            return;
        }
        boolean downloads = selection.target == Target.DOWNLOADS;
        show.run(new AlertDialog.Builder(activity)
                .setTitle(getString(downloads ? R.string.SaveToDownloads : R.string.SaveToGallery))
                .setMessage(getString(downloads ? R.string.NebulaDownloadsConfirm : R.string.NebulaGalleryConfirm))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.Save), (dialog, which) -> {
                    if (activity.isFinishing() || activity.isDestroyed() || !selection.equals(selected(message))) return;
                    File source = localFile(message, selection.target);
                    if (source == null) {
                        Toast.makeText(activity, getString(R.string.PleaseDownload), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    TLRPC.Document document = message.messageOwner.media.document;
                    String name = downloads ? downloadName(FileLoader.getDocumentFileName(document), source.getName()) : null;
                    MediaController.saveFile(source.getPath(), activity, selection.target.mediaType,
                            name, downloads ? document.mime_type : null, uri -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) saved.run(selection.target);
                    });
                }));
    }

    static String downloadName(String name, String fallback) {
        if (name == null || name.trim().isEmpty() || name.equals(".") || name.equals("..")
                || name.indexOf('/') >= 0 || name.indexOf('\\') >= 0 || name.indexOf(0) >= 0) return fallback;
        return name;
    }

    private static File localFile(MessageObject message, Target target) {
        FileLoader loader = FileLoader.getInstance(message.currentAccount);
        TLRPC.Message owner = message.messageOwner;
        long size = target == Target.PHOTO ? 0 : owner.media.document.size;
        File file = loader.getPathToMessage(owner);
        if (complete(file, size)) return file;
        file = loader.getPathToMessage(owner, true, true);
        if (complete(file, size)) return file;

        // Telegram may have downloaded a different quality from the original video.
        if (target == Target.VIDEO && owner.media instanceof TLRPC.TL_messageMediaDocument media) {
            File best = null;
            for (TLRPC.Document alt : media.alt_documents) {
                if (alt == null || alt.key != null || alt.size <= 0 || alt.mime_type == null
                        || !alt.mime_type.startsWith("video/")) continue;
                File copy = loader.getPathToAttach(alt);
                if (!complete(copy, alt.size)) copy = loader.getPathToAttach(alt, true);
                if (complete(copy, alt.size) && (best == null || copy.length() > best.length())) best = copy;
            }
            return best;
        }
        return null;
    }

    static boolean complete(File file, long expected) {
        return file != null && file.isFile() && file.length() > 0 && (expected == 0 || file.length() == expected);
    }
}
