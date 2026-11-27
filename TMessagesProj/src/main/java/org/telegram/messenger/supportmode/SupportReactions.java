package org.telegram.messenger.supportmode;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessageObject;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Locale;

final class SupportReactions extends BaseController {

    private static final int FLAG_REACTIONS = 1048576;
    private static final String SELECT_STORED =
        "SELECT data FROM messages_v2 WHERE mid = %d AND uid = %d";

    SupportReactions(int accountNum) {
        super(accountNum);
    }

    void keepStored(ArrayList<TLRPC.Message> messages) {
        if (messages == null) {
            return;
        }
        for (int i = 0, size = messages.size(); i < size; i++) {
            keepStored(messages.get(i));
        }
    }

    void keepStored(TLRPC.Message message) {
        if (message == null || !SupportReactionKeep.needsStored(message.reactions != null, message.id)) {
            return;
        }
        final TLRPC.TL_messageReactions stored = loadStored(message);
        if (stored != null) {
            applyReactions(message, stored);
        }
    }

    void keepInMemory(TLRPC.Message incoming, TLRPC.Message old) {
        if (incoming == null || old == null || incoming.reactions != null || old.reactions == null) {
            return;
        }
        applyReactions(incoming, old.reactions);
    }

    void storeSent(MessageObject messageObject) {
        if (messageObject == null || messageObject.messageOwner == null || messageObject.getId() <= 0) {
            return;
        }
        final TLRPC.Message message = messageObject.messageOwner;
        final TLRPC.TL_messageReactions reactions =
            message.reactions != null ? message.reactions : new TLRPC.TL_messageReactions();
        syncFlags(reactions);
        getMessagesStorage().updateMessageReactions(messageObject.getDialogId(), message.id, reactions);
    }

    private static void syncFlags(TLRPC.TL_messageReactions reactions) {
        reactions.flags = SupportReactionKeep.reactionsFlags(
            reactions.flags,
            !reactions.recent_reactions.isEmpty(),
            !reactions.top_reactors.isEmpty()
        );
        for (int i = 0, size = reactions.results.size(); i < size; i++) {
            final TLRPC.ReactionCount count = reactions.results.get(i);
            count.flags = SupportReactionKeep.countFlags(count.flags, count.chosen);
        }
    }

    private TLRPC.TL_messageReactions loadStored(TLRPC.Message message) {
        final long dialogId = MessageObject.getDialogId(message);
        SQLiteCursor cursor = null;
        try {
            cursor = getMessagesStorage().getDatabase().queryFinalized(
                String.format(Locale.US, SELECT_STORED, message.id, dialogId)
            );
            if (!cursor.next()) {
                return null;
            }
            final NativeByteBuffer data = cursor.byteBufferValue(0);
            if (data == null) {
                return null;
            }
            final TLRPC.Message stored = TLRPC.Message.TLdeserialize(data, data.readInt32(false), false);
            data.reuse();
            return stored != null ? stored.reactions : null;
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
    }

    private static void applyReactions(TLRPC.Message message, TLRPC.TL_messageReactions reactions) {
        message.reactions = SupportReactionKeep.keep(message.reactions, reactions);
        message.flags |= FLAG_REACTIONS;
    }
}
