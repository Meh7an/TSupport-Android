package org.telegram.ui.supportmode;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportUnreadDivider;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ChatActivity;

import java.util.ArrayList;

public final class SupportChatDivider {

    private final ChatActivity chat;
    private final int account;
    private int boundary = SupportUnreadDivider.STOCK;
    private int newestIncomingId;

    private SupportChatDivider(ChatActivity chat) {
        this.chat = chat;
        this.account = chat.getCurrentAccount();
    }

    public static SupportChatDivider create(ChatActivity chat) {
        if (!SupportController.getInstance(chat.getCurrentAccount()).isActive()) {
            return null;
        }
        return new SupportChatDivider(chat);
    }

    public void prepare(ArrayList<MessageObject> shown) {
        boundary = SupportClaimScreens.isPlainChat(chat)
            ? currentBoundary()
            : SupportUnreadDivider.STOCK;
        newestIncomingId = 0;
        if (boundary == SupportUnreadDivider.STOCK || boundary == SupportUnreadDivider.NEVER) {
            return;
        }
        for (int i = 0, size = shown.size(); i < size; i++) {
            final MessageObject message = shown.get(i);
            final int id = message.getId();
            if (id <= 0 || message.isSponsored()) {
                continue;
            }
            if (id <= boundary) {
                return;
            }
            if (isIncoming(message)) {
                newestIncomingId = id;
                return;
            }
        }
    }

    public boolean applies() {
        return boundary != SupportUnreadDivider.STOCK;
    }

    public int openUnreadAfterId() {
        final int open = SupportClaimScreens.isPlainChat(chat)
            ? currentBoundary()
            : SupportUnreadDivider.STOCK;
        return SupportUnreadDivider.unreadAfterId(open);
    }

    public boolean clears(ArrayList<MessageObject> shown) {
        prepare(shown);
        return applies() && newestIncomingId == 0;
    }

    public boolean takes(MessageObject incoming) {
        final int id = incoming.getId();
        final boolean divides = SupportUnreadDivider.divides(boundary, id, newestIncomingId);
        newestIncomingId = Math.max(newestIncomingId, id);
        return divides;
    }

    private int currentBoundary() {
        final long dialogId = chat.getDialogId();
        final TLRPC.Dialog dialog =
            MessagesController.getInstance(account).dialogs_dict.get(dialogId);
        if (dialog == null || DialogObject.isEncryptedDialog(dialogId)) {
            return SupportUnreadDivider.STOCK;
        }
        return SupportUnreadDivider.boundary(
            true,
            dialog.unread_count > 0 || dialog.unread_mark,
            dialog.read_inbox_max_id,
            SupportController.getInstance(account).keepsNoReadState(dialogId),
            dialog.top_message
        );
    }

    private static boolean isIncoming(MessageObject message) {
        return !message.isOut() || message.messageOwner.from_scheduled;
    }
}
