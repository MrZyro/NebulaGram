package tw.nekomimi.nekogram.nebula;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Keep only the display fields. The report, scores and other metadata stay out of the cache. */
final class NebulaResult {
    final String status;
    final List<Entry> entries = new ArrayList<>();
    private final JsonObject data = new JsonObject();

    record Entry(int index, String status, String name, String shortName, String anime) {
        String label() {
            if (name.isEmpty()) return shortName;
            return shortName.isEmpty() || name.equalsIgnoreCase(shortName) ? name : name + " (" + shortName + ")";
        }
    }

    private NebulaResult(String status) {
        this.status = status;
        data.addProperty("ok", true);
        data.addProperty("status", status);
    }

    static boolean ok(JsonObject json) {
        JsonElement ok = json.get("ok");
        return ok != null && ok.isJsonPrimitive() && ok.getAsJsonPrimitive().isBoolean() && ok.getAsBoolean();
    }

    private static String field(JsonObject json, String key) {
        JsonElement value = json.get(key);
        if (value == null || value.isJsonNull()) return "";
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Invalid field");
        }
        if (value.getAsString().length() > 512) throw new IllegalArgumentException("Field too long");
        return value.getAsString().replace('\n', ' ').replace('\r', ' ').trim();
    }

    private void add(JsonObject source, JsonObject dest, int index, String state) {
        String name = field(source, "name");
        String shortName = field(source, "short_name");
        String anime = field(source, "anime");
        if (!state.equals("unknown") && name.isEmpty() && shortName.isEmpty()) {
            throw new IllegalArgumentException("Missing character");
        }
        dest.addProperty("name", name);
        dest.addProperty("short_name", shortName);
        dest.addProperty("anime", anime);
        entries.add(new Entry(index, state, name, shortName, anime));
    }

    static NebulaResult parse(String text) {
        JsonObject json = JsonParser.parseString(text).getAsJsonObject();
        if (!ok(json)) throw new IllegalArgumentException("Unsuccessful response");
        String status = field(json, "status");
        NebulaResult result = new NebulaResult(status);
        switch (status) {
            case "match", "not_sure" -> {
                result.add(json, result.data, 0, status);
                if ("not_sure".equals(status) && json.has("suggestions") && !json.get("suggestions").isJsonNull()) {
                    JsonArray alternatives = new JsonArray();
                    for (JsonElement item : json.getAsJsonArray("suggestions")) {
                        if (alternatives.size() == 2) break;
                        JsonObject choice = new JsonObject();
                        result.add(item.getAsJsonObject(), choice, 0, "possible");
                        alternatives.add(choice);
                    }
                    result.data.add("suggestions", alternatives);
                }
            }
            case "multiple" -> {
                JsonArray faces = new JsonArray();
                for (JsonElement item : json.getAsJsonArray("faces")) {
                    JsonObject face = item.getAsJsonObject();
                    int index = face.get("index").getAsInt();
                    String state = field(face, "status");
                    if (index < 1 || !(state.equals("match") || state.equals("possible") || state.equals("unknown"))) {
                        throw new IllegalArgumentException("Invalid face");
                    }
                    JsonObject compact = new JsonObject();
                    compact.addProperty("index", index);
                    compact.addProperty("status", state);
                    result.add(face, compact, index, state);
                    faces.add(compact);
                }
                if (faces.size() == 0) throw new IllegalArgumentException("Missing faces");
                result.entries.sort(Comparator.comparingInt(Entry::index));
                result.data.add("faces", faces);
            }
            case "no_match" -> { }
            default -> throw new IllegalArgumentException("Unexpected status");
        }
        return result;
    }

    String toCache() {
        return data.toString();
    }
}
