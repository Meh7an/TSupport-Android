package org.telegram.messenger.supportmode;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

final class SupportChatSwitch {

    private final MessagesController controller;
    private final SupportChatListLoader loader;
    private final SupportChatOrder order;
    private final long currentDialogId;
    private final boolean currentHidden;
    private final SupportSearchReads searchReads;
    private final boolean anyChat;

    SupportChatSwitch(
        int account,
        SupportChatListLoader loader,
        SupportChatOrder order,
        long currentDialogId,
        boolean currentHidden,
        SupportSearchReads searchReads,
        boolean anyChat
    ) {
        this.controller = MessagesController.getInstance(account);
        this.loader = loader;
        this.order = order;
        this.currentDialogId = currentDialogId;
        this.currentHidden = currentHidden;
        this.searchReads = searchReads;
        this.anyChat = anyChat;
    }

    long target(int filterId, long[] searchResults, boolean downward) {
        if (searchResults != null) {
            return SupportChatWalk.searchTarget(
                searchResults,
                currentDialogId,
                downward,
                this::isTarget
            );
        }
        final MessagesController.DialogFilter filter =
            filterId == 0 ? null : controller.dialogFiltersById.get(filterId);
        if (filter != null) {
            return folderTarget(filter, downward);
        }
        final TLRPC.Dialog current = controller.dialogs_dict.get(currentDialogId);
        if (current == null) {
            return SupportChatWalk.NO_TARGET;
        }
        final ArrayList<TLRPC.Dialog> dialogs = controller.getDialogs(current.folder_id);
        final ArrayList<SupportChatWalk.Row> rows = new ArrayList<>(dialogs.size());
        for (int i = 0, n = dialogs.size(); i < n; i++) {
            final TLRPC.Dialog dialog = dialogs.get(i);
            if (dialog instanceof TLRPC.TL_dialogFolder) {
                continue;
            }
            final long date = order.listDate(dialog);
            rows.add(new SupportChatWalk.Row(
                dialog.id,
                dialog.pinned,
                date,
                hole(dialog.folder_id),
                false
            ));
        }
        if (currentHidden) {
            final SupportChatWalk.Row currentRow = new SupportChatWalk.Row(
                current.id,
                current.pinned,
                order.listDate(current),
                hole(current.folder_id),
                false
            );
            return SupportChatWalk.folderTarget(rows, currentRow, downward, this::isTarget);
        }
        return SupportChatWalk.listTarget(rows, currentDialogId, downward, this::isTarget);
    }

    private long folderTarget(MessagesController.DialogFilter filter, boolean downward) {
        final ArrayList<SupportChatWalk.Row> rows = new ArrayList<>(filter.dialogs.size());
        for (int i = 0, n = filter.dialogs.size(); i < n; i++) {
            final TLRPC.Dialog dialog = filter.dialogs.get(i);
            if (dialog instanceof TLRPC.TL_dialogFolder) {
                continue;
            }
            rows.add(folderRow(filter, dialog, hole(dialog.folder_id)));
        }
        final TLRPC.Dialog current = controller.dialogs_dict.get(currentDialogId);
        final SupportChatWalk.Row currentRow =
            current == null ? null : folderRow(filter, current, folderHole(filter));
        return SupportChatWalk.folderTarget(rows, currentRow, downward, this::isTarget);
    }

    private SupportChatWalk.Row folderRow(
        MessagesController.DialogFilter filter,
        TLRPC.Dialog dialog,
        long holeDate
    ) {
        final boolean pinned = filter.pinnedDialogs.indexOfKey(dialog.id) >= 0;
        final boolean named = pinned || filter.alwaysShow.contains(dialog.id);
        return new SupportChatWalk.Row(dialog.id, pinned, order.listDate(dialog), holeDate, named);
    }

    private long folderHole(MessagesController.DialogFilter filter) {
        final long main = hole(0);
        if ((filter.flags & MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_ARCHIVED) != 0) {
            return main;
        }
        return Math.max(main, hole(1));
    }

    private long hole(int folderId) {
        return loader.serverHole(folderId);
    }

    private boolean isTarget(long dialogId) {
        final TLRPC.Dialog dialog = controller.dialogs_dict.get(dialogId);
        final boolean unread = anyChat || (dialog != null
            ? dialog.unread_count > 0 || dialog.unread_mark
            : searchReads != null
                && (searchReads.unreadCount(dialogId) > 0 || searchReads.unreadMark(dialogId)));
        final boolean forum = controller.isForum(dialogId) || controller.isMonoForum(dialogId);
        return SupportChatWalk.isTarget(
            dialogId,
            currentDialogId,
            unread,
            isKnown(dialogId),
            forum
        );
    }

    private boolean isKnown(long dialogId) {
        if (DialogObject.isEncryptedDialog(dialogId)) {
            final int chatId = DialogObject.getEncryptedChatId(dialogId);
            return controller.getEncryptedChat(chatId) != null;
        }
        if (DialogObject.isUserDialog(dialogId)) {
            return controller.getUser(dialogId) != null;
        }
        return controller.getChat(-dialogId) != null;
    }
}
