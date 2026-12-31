package tw.nekomimi.nekogram.nebula;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.re2j.Pattern;

import java.util.ArrayList;
import java.util.List;

/** Shared wire format with Nebula. Never send the original caption or arbitrary captures. */
final class CaptionRules {
    private record Rule(String id, Pattern regex) {}
    private static final String[] FIELDS = {"name", "anime", "rarity", "id", "price", "rarity_color"};
    private final List<Rule> rules = new ArrayList<>();
    final String version;

    CaptionRules(String text) {
        JsonObject root = JsonParser.parseString(text).getAsJsonObject();
        version = root.get("version").getAsString();
        var rows = root.getAsJsonArray("patterns");
        if (!version.matches("[a-f0-9]{64}") || rows.size() > 512) throw new IllegalArgumentException();
        for (var value : rows) {
            var row = value.getAsJsonObject();
            String id = row.get("id").getAsString(), source = row.get("pattern").getAsString();
            if (!id.matches("[a-f0-9]{24}") || source.length() > 2048) continue;
            try {
                Pattern regex = Pattern.compile(source, Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
                if (regex.namedGroups().containsKey("name") && regex.programSize() <= 8192) {
                    rules.add(new Rule(id, regex));
                }
            } catch (com.google.re2j.PatternSyntaxException unsupported) {
                // Legacy Python-only syntax must not break other rules.
            }
        }
        if (!rows.isEmpty() && rules.isEmpty()) throw new IllegalArgumentException();
    }

    JsonObject extract(String caption) {
        if (caption == null || caption.isEmpty() || caption.length() > 4096) return null;
        for (Rule rule : rules) {
            var matcher = rule.regex.matcher(caption);
            if (!matcher.find()) continue;
            JsonObject data = new JsonObject();
            for (String key : FIELDS) {
                Integer index = rule.regex.namedGroups().get(key);
                if (index == null || matcher.group(index) == null) continue;
                String field = matcher.group(index).trim();
                if (field.isEmpty() || field.length() > 160 || field.contains("://") || field.contains("@")
                        || field.codePoints().anyMatch(c -> Character.isISOControl(c) || c == 0x2028 || c == 0x2029)) continue;
                if (("price".equals(key) || "id".equals(key)) && !field.matches("[0-9]{1,20}")) continue;
                data.addProperty("id".equals(key) ? "character_id" : key, field);
            }
            if (!data.has("name")) continue;
            data.addProperty("pattern_id", rule.id);
            data.addProperty("pattern_version", version);
            return data;
        }
        return null;
    }
}
