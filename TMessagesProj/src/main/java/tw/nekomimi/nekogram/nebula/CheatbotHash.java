package tw.nekomimi.nekogram.nebula;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/** 1XBOT uses hashlib.sha256 and ImageHash's default phash (Pillow L, Lanczos, DCT). */
final class CheatbotHash {
    private static final int SIDE = 32;
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final double[][] COS = new double[8][SIDE / 2];

    static {
        for (int k = 0; k < 8; k++) {
            for (int i = 0; i < SIDE / 2; i++) {
                COS[k][i] = Math.cos(Math.PI * k * (2 * i + 1) / (2 * SIDE));
            }
        }
    }

    static String sha256(InputStream input, long length) throws IOException {
        MessageDigest md;
        try {
            md = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new AssertionError(impossible);
        }
        byte[] buf = new byte[32768];
        for (int n; (n = input.read(buf)) >= 0; ) {
            length -= n;
            if (length < 0) return null;
            md.update(buf, 0, n);
        }
        return length == 0 ? hex(md.digest()) : null;
    }

    private static String hex(byte[] bytes) {
        char[] out = new char[bytes.length * 2];
        int i = 0;
        for (byte b : bytes) {
            out[i++] = HEX[(b & 255) >>> 4];
            out[i++] = HEX[b & 15];
        }
        return new String(out);
    }

    interface Pixels { void read(int[] row, int y); }

    // Pillow's 8-bit separable Lanczos resizer rounds once after each pass.
    private static final class Filter {
        final int[] start = new int[SIDE];
        final int[][] weights = new int[SIDE][];

        Filter(int size) {
            double scale = size / (double) SIDE;
            double radius = Math.max(1, scale);
            for (int i = 0; i < SIDE; i++) {
                double center = (i + .5) * scale;
                int lo = Math.max(0, (int) (center - 3 * radius + .5));
                int hi = Math.min(size, (int) (center + 3 * radius + .5));
                start[i] = lo;
                double[] raw = new double[hi - lo];
                double sum = 0;
                for (int j = 0; j < raw.length; j++) {
                    double x = (lo + j + .5 - center) / radius;
                    raw[j] = Math.abs(x) < 3 ? sinc(x) * sinc(x / 3) : 0;
                    sum += raw[j];
                }
                weights[i] = new int[raw.length];
                for (int j = 0; j < raw.length; j++) {
                    weights[i][j] = (int) Math.round(raw[j] * (1 << 22) / sum);
                }
            }
        }

        private static double sinc(double x) {
            return x == 0 ? 1 : Math.sin(Math.PI * x) / (Math.PI * x);
        }

        int sample(int[] data, int offset, int stride, int i) {
            int p = offset + start[i] * stride;
            long sum = 1 << 21;
            for (int w : weights[i]) {
                sum += (long) data[p] * w;
                p += stride;
            }
            return Math.max(0, Math.min(255, (int) (sum >> 22)));
        }
    }

    static String phash(int width, int height, Pixels pixels) {
        if (width <= 0 || height <= 0 || width > 8192 || height > 8192) return null;
        Filter horizontal = new Filter(width), vertical = new Filter(height);
        int[] row = new int[width], temp = new int[SIDE * height];
        for (int y = 0; y < height; y++) {
            pixels.read(row, y);
            for (int x = 0; x < width; x++) {
                int p = row[x];
                row[x] = (19595 * ((p >>> 16) & 255) + 38470 * ((p >>> 8) & 255)
                        + 7471 * (p & 255) + 32768) >>> 16;
            }
            for (int x = 0; x < SIDE; x++) temp[y * SIDE + x] = horizontal.sample(row, 0, 1, x);
        }
        double[] small = new double[SIDE * SIDE];
        for (int y = 0; y < SIDE; y++) {
            for (int x = 0; x < SIDE; x++) small[y * SIDE + x] = vertical.sample(temp, x, SIDE, y);
        }
        double[] first = new double[8 * SIDE], low = new double[64];
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < SIDE; x++) first[y * SIDE + x] = dct(small, x, SIDE, y);
            for (int x = 0; x < 8; x++) low[y * 8 + x] = dct(first, y * SIDE, 1, x);
        }
        double[] ordered = low.clone();
        Arrays.sort(ordered);
        double median = (ordered[31] + ordered[32]) / 2;
        byte[] bits = new byte[8];
        for (int i = 0; i < 64; i++) {
            if (low[i] > median) bits[i / 8] |= (byte) (128 >>> (i % 8));
        }
        return hex(bits);
    }

    private static double dct(double[] samples, int offset, int step, int k) {
        double sum = 0;
        int sign = (k & 1) == 0 ? 1 : -1;
        for (int i = 0; i < SIDE / 2; i++) {
            sum += (samples[offset + step * i] + sign * samples[offset + step * (SIDE - 1 - i)]) * COS[k][i];
        }
        return 2 * sum;
    }
}
