package tw.nekomimi.nekogram.nebula;

import android.graphics.Bitmap;
import android.os.Build;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

final class NebulaImageHelper {
    private static final int MAX_SIDE = 512;

    // Always re-encode the image pixels. No original file name, Exif, caption or UI decorations.
    static byte[] jpeg(Bitmap source) throws IOException {
        if (source == null || source.isRecycled()) throw new IOException("Image unavailable");
        float scale = Math.min(1f, MAX_SIDE / (float) Math.max(source.getWidth(), source.getHeight()));
        Bitmap scaled = Bitmap.createScaledBitmap(source, Math.max(1, Math.round(source.getWidth() * scale)),
                Math.max(1, Math.round(source.getHeight() * scale)), true);
        Bitmap pixels = scaled;
        try {
            if (Build.VERSION.SDK_INT >= 26 && scaled.getConfig() == Bitmap.Config.HARDWARE) {
                pixels = scaled.copy(Bitmap.Config.ARGB_8888, false);
            }
            ByteArrayOutputStream bytes = new ByteArrayOutputStream(32 * 1024);
            if (pixels == null || !pixels.compress(Bitmap.CompressFormat.JPEG, 80, bytes)
                    || bytes.size() > NebulaClient.MAX_BYTES) throw new IOException("Image unavailable");
            return bytes.toByteArray();
        } finally {
            if (pixels != null && pixels != scaled) pixels.recycle();
            if (scaled != source) scaled.recycle();
        }
    }
}
