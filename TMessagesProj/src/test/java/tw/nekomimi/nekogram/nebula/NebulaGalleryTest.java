package tw.nekomimi.nekogram.nebula;

import org.junit.Test;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;

import java.io.File;
import java.nio.file.Files;

import static org.junit.Assert.*;
import static tw.nekomimi.nekogram.nebula.NebulaGallery.*;

public class NebulaGalleryTest {
    private TLRPC.Message photo() {
        var message = new TLRPC.TL_message();
        message.id = 42;
        message.media = new TLRPC.TL_messageMediaPhoto();
        message.media.photo = new TLRPC.TL_photo();
        message.media.photo.id = 97;
        return message;
    }

    private TLRPC.Message document(String mime) {
        var message = new TLRPC.TL_message();
        message.id = 43;
        message.noforwards = true;
        message.media = new TLRPC.TL_messageMediaDocument();
        message.media.document = new TLRPC.TL_document();
        message.media.document.id = 123;
        message.media.document.mime_type = mime;
        message.media.document.size = 8000;
        return message;
    }

    @Test public void groupAndChannelPhotosKeepTheirIdentity() {
        var message = photo();
        message.peer_id = new TLRPC.TL_peerChat();
        assertEquals(new Item(-222, 42, 97, Target.PHOTO), item(-222, message, MessageObject.TYPE_PHOTO));
        message.peer_id = new TLRPC.TL_peerChannel();
        message.noforwards = true;
        Item before = item(-333, message, MessageObject.TYPE_PHOTO);
        assertEquals(new Item(-333, 42, 97, Target.PHOTO), before);
        message.media.photo.id = 98;
        assertNotEquals(before, item(-333, message, MessageObject.TYPE_PHOTO));
    }

    @Test public void privateChatsAndMissingPhotosAreExcluded() {
        var message = photo();
        assertNull(item(123, message, MessageObject.TYPE_PHOTO));
        assertNull(item(0, message, MessageObject.TYPE_PHOTO));
        assertNull(item(-123, null, MessageObject.TYPE_PHOTO));
        message.media.photo = null;
        assertNull(item(-123, message, MessageObject.TYPE_PHOTO));
        message.media = new TLRPC.TL_messageMediaPaidMedia();
        assertNull(item(-123, message, MessageObject.TYPE_PHOTO));
        message.media = new TLRPC.TL_messageMediaDocument();
        assertNull(item(-123, message, MessageObject.TYPE_PHOTO));
    }

    @Test public void disappearingAndLiveMediaAreExcluded() {
        var message = photo();
        message.media.ttl_seconds = Integer.MAX_VALUE;
        assertNull(item(-222, message, MessageObject.TYPE_PHOTO));
        message.media.ttl_seconds = 0;
        message.ttl_period = 60;
        assertNull(item(-222, message, MessageObject.TYPE_PHOTO));
        message.ttl_period = 0;
        message.ttl = 5;
        assertNull(item(-222, message, MessageObject.TYPE_PHOTO));
        message.ttl = 0;
        message.destroyTime = 10;
        assertNull(item(-222, message, MessageObject.TYPE_PHOTO));
        message.destroyTime = 0;
        message.media.document = new TLRPC.TL_document();
        assertNull(item(-222, message, MessageObject.TYPE_PHOTO));
    }

    @Test public void videosUseGalleryAndAttachmentsUseDownloads() {
        var video = document("video/mp4");
        assertEquals(new Item(-23, 43, 123, Target.VIDEO), item(-23, video, MessageObject.TYPE_VIDEO));
        for (String mime : new String[]{"application/pdf", "application/zip", "text/plain", "application/octet-stream"}) {
            assertEquals(Target.DOWNLOADS, item(-22, document(mime), MessageObject.TYPE_FILE).target());
        }
        assertEquals(Target.DOWNLOADS, item(-22, document("image/gif"), MessageObject.TYPE_GIF).target());
        assertEquals(Target.DOWNLOADS, item(-22, document("audio/mpeg"), MessageObject.TYPE_MUSIC).target());
    }

    @Test public void confirmationCannotTransferToAnAlbumSiblingOrEdit() {
        var video = document("video/mp4");
        video.grouped_id = 40;
        Item original = item(-23, video, MessageObject.TYPE_VIDEO);
        video.id++;
        assertNotEquals(original, item(-23, video, MessageObject.TYPE_VIDEO));
        video.id--;
        video.media.document.id++;
        assertNotEquals(original, item(-23, video, MessageObject.TYPE_VIDEO));
    }

    @Test public void rejectEphemeralAndNonFileMedia() {
        var video = document("video/mp4");
        assertNull(item(22, video, MessageObject.TYPE_VIDEO));
        assertNull(item(-22, video, MessageObject.TYPE_ROUND_VIDEO));
        assertNull(item(-22, video, MessageObject.TYPE_VOICE));
        assertNull(item(-22, video, MessageObject.TYPE_STICKER));
        video.media.ttl_seconds = 1;
        assertNull(item(-22, video, MessageObject.TYPE_VIDEO));
        video.media.ttl_seconds = 0;
        video.media.document.key = new byte[]{1};
        assertNull(item(-22, video, MessageObject.TYPE_FILE));
        video.media = new TLRPC.TL_messageMediaPaidMedia();
        assertNull(item(-22, video, MessageObject.TYPE_VIDEO));
    }

    @Test public void preservesDocumentNamesAndRejectsPathComponents() {
        assertEquals("Report 31.pdf", downloadName("Report 31.pdf", "cache.pdf"));
        for (String name : new String[]{null, " ", ".", "..", "folder/report.pdf", "folder\\report.pdf"}) {
            assertEquals("cache.pdf", downloadName(name, "cache.pdf"));
        }
    }

    @Test public void neverSavePartialVideo() throws Exception {
        File file = File.createTempFile("video", ".mp4");
        try {
            assertFalse(complete(file, 3));
            Files.write(file.toPath(), new byte[]{1, 2, 3});
            assertFalse(complete(file, 4));
            assertTrue(complete(file, 3));
        } finally {
            Files.deleteIfExists(file.toPath());
        }
    }
}
