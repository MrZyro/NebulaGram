package tw.nekomimi.nekogram.nebula;

import com.google.gson.JsonObject;

import org.telegram.tgnet.TLRPC;

/** Check the original Telegram source before handing a caption to the rules engine. */
final class PublicCharacterCards {
    private PublicCharacterCards() {}

    static String source(TLRPC.Chat chat, TLRPC.Message message, TLRPC.User author) {
        if (chat == null || chat.id <= 0 || chat.noforwards || !publicAddress(chat)
                || message == null || message.noforwards || message.out || message.fwd_from != null
                || message.peer_id == null || message.peer_id.channel_id != chat.id) return null;
        if (chat.broadcast && !chat.megagroup) {
            if (!message.post || message.from_id != null && message.from_id.channel_id != chat.id) return null;
            return "channel";
        }
        if (!chat.megagroup || author == null || !author.bot || author.id <= 0
                || message.from_id == null || message.from_id.user_id != author.id) return null;
        return "group";
    }

    private static boolean publicAddress(TLRPC.Chat chat) {
        if (chat.username != null && !chat.username.isEmpty()) return true;
        if (chat.usernames != null) {
            for (var alias : chat.usernames) {
                if (alias != null && alias.active && alias.username != null && !alias.username.isEmpty()) return true;
            }
        }
        return false;
    }

    static boolean isCard(JsonObject row, String caption) {
        if (row == null || !row.has("name") || caption == null) return false;
        // A catch-all pattern must not be able to turn an entire caption into a field.
        String text = caption.trim();
        for (var field : row.entrySet()) {
            if (text.equals(field.getValue().getAsString())) return false;
        }
        return row.has("anime") || row.has("character_id") || row.has("rarity");
    }
}
