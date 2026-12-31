package tw.nekomimi.nekogram.nebula;

import org.junit.Test;
import org.telegram.tgnet.TLRPC;

import static org.junit.Assert.assertEquals;
import static tw.nekomimi.nekogram.nebula.NebulaGallery.photoId;

public class NebulaGalleryTest {
    private TLRPC.Message photo() {
        var message = new TLRPC.TL_message();
        message.id = 42;
        message.media = new TLRPC.TL_messageMediaPhoto();
        message.media.photo = new TLRPC.TL_photo();
        message.media.photo.id = 97;
        return message;
    }

    @Test public void groupAndChannelPhotosKeepTheirIdentity() {
        var message = photo();
        message.peer_id = new TLRPC.TL_peerChat();
        assertEquals(97, photoId(-222, message));
        message.peer_id = new TLRPC.TL_peerChannel();
        message.noforwards = true;
        assertEquals(97, photoId(-333, message));
        message.media.photo.id = 98;
        assertEquals(98, photoId(-333, message));
    }

    @Test public void privateChatsAndMissingPhotosAreExcluded() {
        var message = photo();
        assertEquals(0, photoId(123, message));
        assertEquals(0, photoId(0, message));
        assertEquals(0, photoId(-123, null));
        message.media.photo = null;
        assertEquals(0, photoId(-123, message));
        message.media = new TLRPC.TL_messageMediaPaidMedia();
        assertEquals(0, photoId(-123, message));
        message.media = new TLRPC.TL_messageMediaDocument();
        assertEquals(0, photoId(-123, message));
    }

    @Test public void disappearingAndLiveMediaAreExcluded() {
        var message = photo();
        message.media.ttl_seconds = Integer.MAX_VALUE;
        assertEquals(0, photoId(-222, message));
        message.media.ttl_seconds = 0;
        message.ttl_period = 60;
        assertEquals(0, photoId(-222, message));
        message.ttl_period = 0;
        message.ttl = 5;
        assertEquals(0, photoId(-222, message));
        message.ttl = 0;
        message.destroyTime = 10;
        assertEquals(0, photoId(-222, message));
        message.destroyTime = 0;
        message.media.document = new TLRPC.TL_document();
        assertEquals(0, photoId(-222, message));
    }
}
