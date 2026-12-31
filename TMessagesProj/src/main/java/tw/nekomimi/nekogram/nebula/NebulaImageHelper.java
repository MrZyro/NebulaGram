package tw.nekomimi.nekogram.nebula;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;

import org.telegram.messenger.FileLoader;
import org.telegram.tgnet.TLRPC;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.List;

final class NebulaImageHelper {
    private static final int MAX_SIDE = 1280;

    // Match the bot's default recognition_media selection, excluding inline thumbnails.
    static TLRPC.PhotoSize preferred(List<TLRPC.PhotoSize> sizes) {
        TLRPC.PhotoSize largest = null;
        TLRPC.PhotoSize candidate = null;
        for (var size : sizes) {
            if (!(size instanceof TLRPC.TL_photoSize || size instanceof TLRPC.TL_photoSizeProgressive)) continue;
            if (size.w <= 0 || size.h <= 0) continue;
            largest = size;
            if (Math.min(size.w, size.h) >= 512 && Math.max(size.w, size.h) >= 800
                    && size.size > 0 && (candidate == null || size.size < candidate.size)) {
                candidate = size;
            }
        }
        return candidate != null && candidate.size <= largest.size - largest.size / 4 ? candidate : largest;
    }

    static byte[] jpeg(int account, TLRPC.PhotoSize preferred, Bitmap displayed) throws IOException {
        Bitmap cached = cachedPhoto(account, preferred);
        if (cached == null) {
            int side = preferred == null ? MAX_SIDE : Math.max(preferred.w, preferred.h);
            return jpeg(displayed, Math.min(MAX_SIDE, side));
        }
        try {
            return jpeg(cached, MAX_SIDE);
        } finally {
            cached.recycle();
        }
    }

    // Only read Telegram's completed local variant. Never fetch another photo or use an attachment path.
    private static Bitmap cachedPhoto(int account, TLRPC.PhotoSize size) {
        if (size == null || size.location == null || size.location.key != null
                || size.size <= 0 || size.size > NebulaClient.MAX_BYTES) return null;
        try {
            FileLoader loader = FileLoader.getInstance(account);
            File file = loader.getPathToAttach(size);
            if (file.length() != size.size) file = loader.getPathToAttach(size, true);
            if (file.length() != size.size || !file.isFile()) return null;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            if (options.outWidth != size.w || options.outHeight != size.h) return null;
            options.inJustDecodeBounds = false;
            options.inSampleSize = 1;
            while (Math.max(size.w, size.h) / options.inSampleSize > MAX_SIDE * 2) {
                options.inSampleSize *= 2;
            }
            return BitmapFactory.decodeFile(file.getPath(), options);
        } catch (RuntimeException unavailable) {
            return null;
        }
    }

    // Always re-encode the image pixels. No original file name, Exif, caption or UI decorations.
    private static byte[] jpeg(Bitmap source, int maxSide) throws IOException {
        if (source == null || source.isRecycled()) throw new IOException("Image unavailable");
        float scale = Math.min(1f, maxSide / (float) Math.max(source.getWidth(), source.getHeight()));
        Bitmap scaled = Bitmap.createScaledBitmap(source, Math.max(1, Math.round(source.getWidth() * scale)),
                Math.max(1, Math.round(source.getHeight() * scale)), true);
        Bitmap pixels = scaled;
        try {
            if (Build.VERSION.SDK_INT >= 26 && scaled.getConfig() == Bitmap.Config.HARDWARE) {
                pixels = scaled.copy(Bitmap.Config.ARGB_8888, false);
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(32 * 1024);
            if (pixels == null || !pixels.compress(Bitmap.CompressFormat.JPEG, 92, bytes)
                    || bytes.size() > NebulaClient.MAX_BYTES) throw new IOException("Image unavailable");
            return bytes.toByteArray();
        } finally {
            if (pixels != null && pixels != scaled) pixels.recycle();
            if (scaled != source) scaled.recycle();
        }
    }
}
