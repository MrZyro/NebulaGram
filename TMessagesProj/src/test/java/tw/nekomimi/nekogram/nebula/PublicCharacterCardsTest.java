package tw.nekomimi.nekogram.nebula;

import com.google.gson.JsonObject;
import org.junit.Test;
import org.telegram.tgnet.TLRPC;
import static org.junit.Assert.*;
import static tw.nekomimi.nekogram.nebula.PublicCharacterCards.*;

public class PublicCharacterCardsTest {
    private final TLRPC.TL_channel group = new TLRPC.TL_channel();
    private final TLRPC.TL_message message = new TLRPC.TL_message();
    private final TLRPC.TL_user bot = new TLRPC.TL_user();

    public PublicCharacterCardsTest() {
        group.id = 42;
        group.username = "public_cards";
        group.megagroup = true;
        message.peer_id = new TLRPC.TL_peerChannel();
        message.peer_id.channel_id = group.id;
        bot.bot = true;
        bot.id = 53;
        message.from_id = new TLRPC.TL_peerUser();
        message.from_id.user_id = bot.id;
    }

    @Test public void publicGroupRequiresRealBotSender() {
        assertEquals("group", source(group, message, bot));
        assertNull(source(group, message, null));
        bot.bot = false;
        message.via_bot_id = 100;
        assertNull(source(group, message, bot));
        bot.bot = true;
        bot.id++;
        assertNull(source(group, message, bot));
    }

    @Test public void privateAndDirectChatsNeverContribute() {
        assertNull(source(null, message, bot));
        group.username = null;
        assertNull(source(group, message, bot));
        var alias = new TLRPC.TL_username();
        alias.username = "public_alias";
        alias.editable = true;
        group.usernames.add(alias);
        assertNull(source(group, message, bot));
        alias.active = true;
        assertEquals("group", source(group, message, bot));
        message.peer_id = new TLRPC.TL_peerUser();
        message.peer_id.user_id = bot.id;
        assertNull(source(group, message, bot));
    }

    @Test public void onlyOriginalPublicChannelPostsQualify() {
        group.megagroup = false;
        group.broadcast = true;
        message.from_id = null;
        assertNull(source(group, message, null));
        message.post = true;
        assertEquals("channel", source(group, message, null));
        message.from_id = new TLRPC.TL_peerChannel();
        message.from_id.channel_id = group.id;
        assertEquals("channel", source(group, message, null));
        message.from_id.channel_id++;
        assertNull(source(group, message, null));
        message.from_id = null;
        group.username = "";
        assertNull(source(group, message, null));
    }

    @Test public void skipProtectedOutgoingAndForwardedMessages() {
        group.noforwards = true;
        assertNull(source(group, message, bot));
        group.noforwards = false;
        message.noforwards = true;
        assertNull(source(group, message, bot));
        message.noforwards = false;
        message.out = true;
        assertNull(source(group, message, bot));
        message.out = false;
        message.fwd_from = new TLRPC.TL_messageFwdHeader();
        assertNull(source(group, message, bot));
    }

    @Test public void requireCharacterDetailsAndRejectWholeCaptionCapture() {
        JsonObject row = new JsonObject();
        row.addProperty("name", "Luna");
        assertFalse(isCard(row, "Name: Luna"));
        row.addProperty("character_id", "21");
        assertTrue(isCard(row, "Name: Luna #21"));
        row.addProperty("anime", "Name: Luna #21");
        assertFalse(isCard(row, " Name: Luna #21 "));
        assertFalse(isCard(null, ""));
    }
}
