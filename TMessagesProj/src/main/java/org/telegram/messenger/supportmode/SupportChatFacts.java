package org.telegram.messenger.supportmode;

import androidx.collection.LongSparseArray;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MediaDataController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.TLRPC;

import java.util.HashSet;

final class SupportChatFacts {

    private final MessagesController controller;
    private final MediaDataController mediaDataController;
    private final SupportController supportController;
    private final long selfId;
    private final HashSet<Long> folderPeerIds;

    private SupportChatFacts(int account) {
        controller = MessagesController.getInstance(account);
        mediaDataController = MediaDataController.getInstance(account);
        supportController = SupportController.getInstance(account);
        selfId = UserConfig.getInstance(account).getClientUserId();
        folderPeerIds = new HashSet<>(
            SupportFolderChats.namedDialogIds(controller.getDialogFilters())
        );
    }

    static SupportChatFacts read(int account) {
        return new SupportChatFacts(account);
    }

    SupportChatCleanupRules.Chat chat(long dialogId, boolean storedPinned, boolean unsent) {
        final TLRPC.Dialog dialog = controller.dialogs_dict.get(dialogId);
        final SupportChatCleanupRules.Chat chat = new SupportChatCleanupRules.Chat();
        chat.oneToOne = DialogObject.isUserDialog(dialogId);
        chat.self = dialogId == selfId;
        chat.serviceUser = chat.oneToOne && SupportChatCleanupRules.isServiceUser(dialogId);
        chat.namedByFolder = folderPeerIds.contains(dialogId);
        chat.pinned = storedPinned || dialog != null && dialog.pinned;
        chat.composerState = hasComposerState(dialogId);
        chat.unsent = unsent;
        chat.open = controller.isDialogOpen(dialogId);
        return chat;
    }

    boolean isListed(long dialogId) {
        return controller.dialogs_dict.get(dialogId) != null;
    }

    boolean hasComposerState(long dialogId) {
        final LongSparseArray<TLRPC.DraftMessage> threads =
            mediaDataController.getDrafts().get(dialogId);
        return threads != null && threads.size() > 0;
    }

    long realDate(long dialogId, long storedDate) {
        final TLRPC.Dialog dialog = controller.dialogs_dict.get(dialogId);
        if (dialog == null) {
            return storedDate;
        }
        return DialogObject.getLastMessageOrDraftDate(dialog, supportController.sortDraft(dialogId));
    }
}
