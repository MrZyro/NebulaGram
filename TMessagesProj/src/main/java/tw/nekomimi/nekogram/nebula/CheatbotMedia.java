package tw.nekomimi.nekogram.nebula;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Movie;
import android.media.MediaMetadataRetriever;
import android.os.Build;

import org.telegram.messenger.FileLoader;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

/** Work only on complete files already present in Telegram's cache. No downloads. */
final class CheatbotMedia {
    static final long MAX_VIDEO = 32L * 1024 * 1024;
    private static final long MAX_PIXELS = 8_000_000;
    private final int account;
    private final List<TLRPC.PhotoSize> sizes;
    private final TLRPC.Document document;

    CheatbotMedia(MessageObject message) {
        account = message.currentAccount;
        var media = MessageObject.getMedia(message.messageOwner);
        sizes = media.photo == null ? null : new ArrayList<>(media.photo.sizes);
        document = media.document;
    }

    List<String> metadata(com.google.gson.JsonObject row) {
        var files = new ArrayList<String>();
        if (document != null) {
            files.add(FileLoader.getAttachFileName(document));
            if (document.size > 0) row.addProperty("file_size", document.size);
            if (document.mime_type != null && document.mime_type.matches("(video|image)/[a-zA-Z0-9.+-]+")) {
                row.addProperty("mime_type", document.mime_type);
            }
            for (var attr : document.attributes) {
                if (attr instanceof TLRPC.TL_documentAttributeVideo v) {
                    if (v.w > 0) row.addProperty("width", v.w);
                    if (v.h > 0) row.addProperty("height", v.h);
                    if (v.duration > 0) row.addProperty("duration", v.duration);
                }
            }
        } else if (sizes != null) {
            long area = 0;
            for (var s : sizes) {
                if (s.location == null || s.location.key != null || s.size <= 0) continue;
                files.add(FileLoader.getAttachFileName(s));
                if ((long) s.w * s.h <= area) continue;
                area = (long) s.w * s.h;
                row.addProperty("width", s.w);
                row.addProperty("height", s.h);
                row.addProperty("file_size", s.size);
                row.addProperty("mime_type", "image/jpeg");
            }
        }
        return files;
    }

    private File local(TLObject attachment, long bytes) {
        var loader = FileLoader.getInstance(account);
        File file = loader.getPathToAttach(attachment);
        if (file.length() != bytes) file = loader.getPathToAttach(attachment, true);
        return file.isFile() && file.length() == bytes ? file : null;
    }

    private File cached() {
        if (document != null) {
            return document.key == null && document.size > 0 && document.size <= MAX_VIDEO
                    ? local(document, document.size) : null;
        }
        if (sizes == null) return null;
        sizes.sort((a, b) -> Long.compare((long) b.w * b.h, (long) a.w * a.h));
        for (var size : sizes) {
            if (!(size instanceof TLRPC.TL_photoSize || size instanceof TLRPC.TL_photoSizeProgressive)
                    || size.location == null || size.location.key != null || size.size <= 0
                    || size.size > NebulaClient.MAX_BYTES || Math.max(size.w, size.h) < 160) continue;
            File file = local(size, size.size);
            if (file != null) return file;
        }
        return null;
    }

    CheatbotClient.Hints read() {
        boolean video = document != null;
        String sha = null, phash = null;
        var frames = new ArrayList<String>(3);
        try {
            File file = cached();
            if (file != null) {
                try (FileInputStream stream = new FileInputStream(file)) {
                    sha = CheatbotHash.sha256(stream, file.length());
                }
                if (video) {
                    if ("image/gif".equals(document.mime_type)) gif(file, frames);
                    else video(file, frames);
                } else if (safeImage(file)) {
                    phash = fingerprint(BitmapFactory.decodeFile(file.getPath()));
                }
            }
        } catch (Exception | OutOfMemoryError unavailable) {
            // Keep any available exact match when a decoder or local file is unavailable.
        }
        return new CheatbotClient.Hints(video, sha, phash, frames);
    }

    private static boolean safeImage(File file) {
        var opts = new BitmapFactory.Options();
        opts.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), opts);
        return safeSize(opts.outWidth, opts.outHeight);
    }

    private static boolean safeSize(int w, int h) {
        return w > 0 && h > 0 && w <= 8192 && h <= 8192 && (long) w * h <= MAX_PIXELS;
    }

    private static String fingerprint(Bitmap bitmap) {
        if (bitmap == null) return null;
        try {
            int w = bitmap.getWidth(), h = bitmap.getHeight();
            return CheatbotHash.phash(w, h, (row, y) -> bitmap.getPixels(row, 0, w, 0, y, w, 1));
        } finally {
            bitmap.recycle();
        }
    }

    private static void add(List<String> frames, Bitmap image) {
        String hash = fingerprint(image);
        if (hash != null && !frames.contains(hash)) frames.add(hash);
    }

    private static void video(File file, List<String> frames) throws Exception {
        var reader = new MediaMetadataRetriever();
        try (FileInputStream stream = new FileInputStream(file)) {
            reader.setDataSource(stream.getFD());
            int width = Integer.parseInt(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            int height = Integer.parseInt(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            if (!safeSize(width, height)) return;
            String count = Build.VERSION.SDK_INT >= 28
                    ? reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT) : null;
            int total = count == null ? 0 : Integer.parseInt(count);
            long duration = Long.parseLong(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if (duration <= 0 || duration > 300000) return;
            for (int i = 1; i <= 3; i++) {
                Bitmap image = null;
                if (Build.VERSION.SDK_INT >= 28 && total > 0) {
                    try {
                        image = reader.getFrameAtIndex((int) ((long) total * i / 4));
                    } catch (RuntimeException unsupported) {
                        // Certain containers support time seeking only.
                    }
                }
                if (image == null) {
                    image = reader.getFrameAtTime(duration * 1000L * i / 4, MediaMetadataRetriever.OPTION_CLOSEST);
                }
                add(frames, image);
            }
        } finally {
            reader.release();
        }
    }

    @SuppressWarnings("deprecation")
    private static void gif(File file, List<String> frames) {
        if (file.length() > NebulaClient.MAX_BYTES || !safeImage(file)) return;
        Movie movie = Movie.decodeFile(file.getPath());
        if (movie == null || !safeSize(movie.width(), movie.height())) return;
        for (int i = 1; i <= 3; i++) {
            movie.setTime(movie.duration() * i / 4);
            Bitmap image = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888);
            movie.draw(new Canvas(image), 0, 0);
            add(frames, image);
        }
    }
}
