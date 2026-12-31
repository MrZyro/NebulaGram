package tw.nekomimi.nekogram.nebula;

import org.junit.Test;
import org.telegram.tgnet.TLRPC;

import static org.junit.Assert.assertEquals;
import static tw.nekomimi.nekogram.nebula.NebulaPhotoAccess.*;

public class NebulaPhotoAccessTest {
    @Test public void restrictedBotPhotosAskBeforeUpload() {
        var bot = new TLRPC.TL_user();
        bot.bot = true;
        assertEquals(ALLOW, forPeer(null, bot, false));
        assertEquals(CONFIRM, forPeer(null, bot, true));
    }

    @Test public void restrictionCanComeFromOnePhotoOrTheGroup() {
        var group = new TLRPC.TL_chat();
        assertEquals(ALLOW, forPeer(group, null, false));
        assertEquals(CONFIRM, forPeer(group, null, true));
        group.noforwards = true;
        assertEquals(CONFIRM, forPeer(group, null, false));
    }

    @Test public void bothPrivateAndPublicSupergroupsShowSearch() {
        var group = new TLRPC.TL_channel();
        group.megagroup = true;
        group.noforwards = true;
        assertEquals(CONFIRM, forPeer(group, null, false));
        group.username = "public_group";
        assertEquals(CONFIRM, forPeer(group, null, false));
        group.noforwards = false;
        assertEquals(CONFIRM, forPeer(group, null, true));
    }

    @Test public void otherProtectedPeersStayExcluded() {
        assertEquals(HIDDEN, forPeer(null, null, true));
        assertEquals(HIDDEN, forPeer(null, new TLRPC.TL_user(), true));
        var channel = new TLRPC.TL_channel();
        channel.broadcast = true;
        assertEquals(HIDDEN, forPeer(channel, null, true));
        assertEquals(ALLOW, forPeer(channel, null, false));
    }
}
