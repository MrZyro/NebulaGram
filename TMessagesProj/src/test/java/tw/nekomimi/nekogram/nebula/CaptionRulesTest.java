package tw.nekomimi.nekogram.nebula;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import org.junit.Test;

import static org.junit.Assert.*;

public class CaptionRulesTest {
    private CaptionRules rules(String... patterns) {
        JsonArray rows = new JsonArray();
        for (String pattern : patterns) {
            JsonObject row = new JsonObject();
            row.addProperty("id", "d".repeat(24));
            row.addProperty("pattern", pattern);
            rows.add(row);
        }
        JsonObject obj = new JsonObject();
        obj.addProperty("version", "a".repeat(64));
        obj.add("patterns", rows);
        return new CaptionRules(obj.toString());
    }

    @Test public void extractsOnlyAllowedFields() {
        var rules = rules("(?<=unsupported)x", "Name: (?P<name>.+?)\\n📚 (?P<anime>.+?)\\n#(?P<id>\\d+) (?P<person>.+)");
        var result = rules.extract("name: Luna\n📚 Moon\n#123 someone");
        assertEquals("Luna", result.get("name").getAsString());
        assertEquals("Moon", result.get("anime").getAsString());
        assertEquals("123", result.get("character_id").getAsString());
        assertFalse(result.toString().contains("someone"));
        assertEquals(5, result.size());
        assertNull(rules.extract("You guessed Luna!"));
    }

    @Test public void rejectsMultilineAndPrivateCaptures() {
        var rules = rules("(?P<name>.+)");
        assertNull(rules.extract("First line\nSecond line"));
        assertNull(rules.extract("@someone"));
        assertNull(rules.extract("x".repeat(4097)));
        assertNull(rules().extract("Empty list"));
    }
}
