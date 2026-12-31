package tw.nekomimi.nekogram.nebula;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okio.ByteString;

/** No attachment, Telegram file reference or access hash leaves the Android client. */
final class CheatbotClient {
    static final int MAX_BATCH = 12;
    private final OkHttpClient http;

    CheatbotClient(OkHttpClient client) {
        http = client.newBuilder().callTimeout(5, TimeUnit.SECONDS)
                .followRedirects(false).retryOnConnectionFailure(false).build();
    }

    // Kurigram Photo._parse uses FileUniqueType.DOCUMENT even for a photo.
    // RLE over little-endian int32(2) + int64(photo.id), then unpadded base64url.
    static String uniqueId(long photo) {
        if (photo == 0) throw new IllegalArgumentException("Missing photo ID");
        byte[] encoded = new byte[20];
        encoded[0] = 2;
        int zeros = 3, length = 1;
        for (int i = 0; i < 8; i++, photo >>>= 8) {
            byte next = (byte) photo;
            if (next == 0) {
                zeros++;
            } else {
                if (zeros > 0) {
                    encoded[length++] = 0;
                    encoded[length++] = (byte) zeros;
                    zeros = 0;
                }
                encoded[length++] = next;
            }
        }
        if (zeros > 0) {
            encoded[length++] = 0;
            encoded[length++] = (byte) zeros;
        }
        return ByteString.of(encoded, 0, length).base64Url().replace("=", "");
    }

    record Hints(boolean video, String sha256, String phash, List<String> frames) {
        boolean hashed() {
            return sha256 != null || phash != null || !frames.isEmpty();
        }

        JsonObject json() {
            var obj = new JsonObject();
            if (video) obj.addProperty("video", true);
            if (sha256 != null) obj.addProperty("sha256", sha256);
            if (phash != null) obj.addProperty("phash", phash);
            if (!frames.isEmpty()) {
                var hashes = new JsonArray();
                for (String frame : frames) hashes.add(frame);
                obj.add("frame_hashes", hashes);
            }
            return obj;
        }
    }

    Map<Long, String> lookup(List<Long> photos) throws IOException {
        return lookup(photos, java.util.Collections.emptyMap());
    }

    Map<Long, String> lookup(List<Long> photos, Map<Long, Hints> hints) throws IOException {
        if (photos.isEmpty() || photos.size() > MAX_BATCH) throw new IllegalArgumentException();
        JsonArray ids = new JsonArray();
        for (long photo : photos) ids.add(uniqueId(photo));
        JsonObject body = new JsonObject();
        body.add("ids", ids);
        var fields = new JsonObject();
        for (long photo : photos) {
            var info = hints.get(photo);
            if (info != null && (info.hashed() || info.video())) fields.add(uniqueId(photo), info.json());
        }
        if (fields.size() > 0) body.add("hints", fields);
        var request = new Request.Builder().url(NebulaClient.BASE + "/api/v1/cheatbot/lookup")
                .post(RequestBody.create(body.toString(), MediaType.get("application/json"))).build();
        try (var response = http.newCall(request).execute()) {
            if (response.code() != 200 || response.body().source().request(16385)) throw new IOException();
            var data = JsonParser.parseString(response.body().source().readUtf8()).getAsJsonObject();
            if (!NebulaResult.ok(data) || !data.has("matches")) throw new IOException();
            var matches = data.getAsJsonObject("matches");
            Map<Long, String> results = new HashMap<>();
            for (long photo : photos) {
                var field = matches.get(uniqueId(photo));
                if (field == null || !field.isJsonPrimitive() || !field.getAsJsonPrimitive().isString()) continue;
                String name = field.getAsString().trim();
                if (!name.isEmpty() && name.length() <= 160 && name.codePoints().noneMatch(
                        c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029)) results.put(photo, name);
            }
            return results;
        }
    }
}
