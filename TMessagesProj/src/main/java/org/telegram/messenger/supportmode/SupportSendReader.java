package org.telegram.messenger.supportmode;

import org.telegram.messenger.BaseController;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.TLRPC;

final class SupportSendReader extends BaseController {

    SupportSendReader(int accountNum) {
        super(accountNum);
    }

    void read(TLRPC.Message message, boolean deferred) {
        if (message == null) {
            return;
        }
        final long dialogId = MessageObject.getDialogId(message);
        final TLRPC.Chat chat = chatOf(dialogId);
        read(dialogId, chat, threadIdOf(chat, message), deferred);
    }

    void read(long dialogId) {
        read(dialogId, chatOf(dialogId), 0, false);
    }

    private void read(long dialogId, TLRPC.Chat chat, long threadId, boolean deferred) {
        final SupportSendRead.Target target = SupportSendRead.select(
            dialogId,
            deferred,
            isUnjoinedChannel(chat),
            isThreaded(chat),
            threadId
        );
        if (target == null) {
            return;
        }
        if (target.isThread()) {
            readThread(target);
        } else {
            readDialog(target.dialogId);
        }
    }

    private void readDialog(long dialogId) {
        final TLRPC.Dialog dialog = getMessagesController().dialogs_dict.get(dialogId);
        if (dialog == null) {
            return;
        }
        final boolean encrypted = DialogObject.isEncryptedDialog(dialogId);
        final int newestId = dialog.top_message;
        final int newestDate = dialog.last_message_date;
        if (!SupportSendRead.hasReadableNewest(newestId, newestDate, encrypted)) {
            return;
        }
        getMessagesController().markDialogAsRead(
            dialogId, newestId, newestId, newestDate, false, 0, 0, true, 0
        );
    }

    private void readThread(SupportSendRead.Target target) {
        final long chatId = -target.dialogId;
        final TLRPC.TL_forumTopic topic = getMessagesController().getTopicsController()
            .findTopic(chatId, target.threadId);
        if (topic == null || !SupportSendRead.hasReadableNewest(topic.top_message, 0, false)) {
            return;
        }
        final int newestDate = topic.topMessage != null ? topic.topMessage.date : 0;
        getMessagesController().markDialogAsRead(
            target.dialogId, topic.top_message, 0, newestDate, false, target.threadId, 0, true, 0
        );
        getMessagesStorage().updateRepliesMaxReadId(
            chatId, target.threadId, topic.top_message, 0, true
        );
    }

    private TLRPC.Chat chatOf(long dialogId) {
        if (!DialogObject.isChatDialog(dialogId)) {
            return null;
        }
        return getMessagesController().getChat(-dialogId);
    }

    private long threadIdOf(TLRPC.Chat chat, TLRPC.Message message) {
        if (chat == null) {
            return 0;
        }
        if (ChatObject.isForum(chat)) {
            return MessageObject.getTopicId(currentAccount, message, true);
        }
        if (isManagedMonoForum(chat) && message.saved_peer_id != null) {
            return DialogObject.getPeerDialogId(message.saved_peer_id);
        }
        return 0;
    }

    private boolean isThreaded(TLRPC.Chat chat) {
        return chat != null && (ChatObject.isForum(chat) || isManagedMonoForum(chat));
    }

    private boolean isManagedMonoForum(TLRPC.Chat chat) {
        return ChatObject.isMonoForum(chat) && ChatObject.canManageMonoForum(currentAccount, chat);
    }

    private static boolean isUnjoinedChannel(TLRPC.Chat chat) {
        return chat != null
            && ChatObject.isChannel(chat)
            && !ChatObject.isMonoForum(chat)
            && ChatObject.isNotInChat(chat);
    }
}
