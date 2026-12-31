package tw.nekomimi.nekogram.nebula;

import org.telegram.messenger.ChatObject;
import org.telegram.messenger.UserObject;
import org.telegram.tgnet.TLRPC;

/** Chat visibility and per-message search must agree even when only the photo is protected. */
public enum NebulaPhotoAccess {
    HIDDEN, CONFIRM, ALLOW;

    public static NebulaPhotoAccess forPeer(TLRPC.Chat chat, TLRPC.User user, boolean noForwards) {
        if (!noForwards && (chat == null || !chat.noforwards)) return ALLOW;
        boolean groupOrBot = chat != null ? !ChatObject.isChannelAndNotMegaGroup(chat) : UserObject.isBot(user);
        return groupOrBot ? CONFIRM : HIDDEN;
    }
}
