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

/** A one-photo, local gallery action. Never expands a selection to the rest of an album. */
public final class NebulaGallery {
    private NebulaGallery() {}

    static long photoId(long dialogId, TLRPC.Message owner) {
        if (!DialogObject.isChatDialog(dialogId) || owner == null || owner.id <= 0
                || owner.ttl != 0 || owner.ttl_period != 0 || owner.destroyTime != 0
                || !(owner.media instanceof TLRPC.TL_messageMediaPhoto media)
                || media.ttl_seconds != 0 || media.photo == null || media.document != null) return 0;
        return media.photo.id;
    }

    public static boolean eligible(MessageObject message) {
        return message != null && message.messageOwner != null && message.type == MessageObject.TYPE_PHOTO
                && photoId(message.getDialogId(), message.messageOwner) != 0
                && message.isSent() && !message.isLivePhoto() && !message.isSponsored()
                && !message.isSecret() && !message.isSecretMedia() && !message.isEphemeral()
                && !message.preview && !message.previewForward && !message.sendPreview
                && !message.isRepostPreview && !message.useCustomPhoto && !message.isHiddenSensitive()
                && !message.hasRevealedExtendedMedia() && !message.needDrawBluredPreview()
                && (!message.hasMediaSpoilers() || message.isMediaSpoilersRevealed
                    || message.isMediaSpoilersRevealedInSharedMedia);
    }

    public static void confirm(Activity activity, MessageObject message,
                               Utilities.Callback<AlertDialog.Builder> show, Runnable saved) {
        if (activity == null || activity.isFinishing() || !eligible(message)) return;
        if ((Build.VERSION.SDK_INT <= 28 || BuildVars.NO_SCOPED_STORAGE)
                && activity.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 4);
            return;
        }
        long dialogId = message.getDialogId();
        long id = photoId(dialogId, message.messageOwner);
        show.run(new AlertDialog.Builder(activity)
                .setTitle(getString(R.string.SaveToGallery))
                .setMessage(getString(R.string.NebulaGalleryConfirm))
                .setNegativeButton(getString(R.string.Cancel), null)
                .setPositiveButton(getString(R.string.Save), (dialog, which) -> {
                    if (activity.isFinishing() || activity.isDestroyed() || !eligible(message)
                            || message.getDialogId() != dialogId || photoId(dialogId, message.messageOwner) != id) return;
                    FileLoader loader = FileLoader.getInstance(message.currentAccount);
                    File photo = loader.getPathToMessage(message.messageOwner);
                    if (!ready(photo)) photo = loader.getPathToMessage(message.messageOwner, true, true);
                    if (!ready(photo)) {
                        Toast.makeText(activity, getString(R.string.PleaseDownload), Toast.LENGTH_SHORT).show();
                        return;
                    }
                    MediaController.saveFile(photo.getPath(), activity, 0, null, null, uri -> {
                        if (!activity.isFinishing() && !activity.isDestroyed()) saved.run();
                    });
                }));
    }

    private static boolean ready(File file) {
        return file != null && file.isFile() && file.length() > 0;
    }
}
