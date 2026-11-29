package org.telegram.messenger.supportmode;

import android.util.SparseBooleanArray;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.support.LongSparseIntArray;
import org.telegram.tgnet.TLRPC;

import java.util.HashSet;

public final class SupportOutgoingOnlyFilter {

    private final MessagesController controller;
    private final long selfId;
    private final SparseBooleanArray foldersWithChats = new SparseBooleanArray();
    private final HashSet<Long> hiddenIds = new HashSet<>();

    SupportOutgoingOnlyFilter(int account) {
        controller = MessagesController.getInstance(account);
        selfId = UserConfig.getInstance(account).getClientUserId();
    }

    void begin() {
        foldersWithChats.clear();
        hiddenIds.clear();
    }

    public boolean keepsInFolder(TLRPC.Dialog dialog) {
        foldersWithChats.put(dialog instanceof TLRPC.TL_dialogFolder ? 0 : dialog.folder_id, true);
        return keeps(dialog, dialog.pinned);
    }

    public boolean keepsInFilter(MessagesController.DialogFilter filter, TLRPC.Dialog dialog) {
        return keeps(dialog, filter.pinnedDialogs.indexOfKey(dialog.id) >= 0);
    }

    public boolean hasFolder(int folderId) {
        return foldersWithChats.get(folderId);
    }

    boolean isHidden(long dialogId) {
        return hiddenIds.contains(dialogId);
    }

    boolean flips(long dialogId) {
        final TLRPC.Dialog dialog = controller.dialogs_dict.get(dialogId);
        return dialog != null && hiddenIds.contains(dialogId) != hides(dialog, false);
    }

    boolean flips(LongSparseIntArray dialogIds) {
        for (int i = 0, n = dialogIds.size(); i < n; i++) {
            if (flips(dialogIds.keyAt(i))) {
                return true;
            }
        }
        return false;
    }

    private boolean keeps(TLRPC.Dialog dialog, boolean pinned) {
        if (!hides(dialog, pinned)) {
            return true;
        }
        hiddenIds.add(dialog.id);
        return false;
    }

    private boolean hides(TLRPC.Dialog dialog, boolean pinned) {
        final boolean userChat = dialog instanceof TLRPC.TL_dialog
            && DialogObject.isUserDialog(dialog.id);
        if (!userChat) {
            return false;
        }
        final Integer readMax = controller.dialogs_read_inbox_max.get(dialog.id);
        return SupportOutgoingOnlyRules.hides(
            dialog.id,
            selfId,
            true,
            pinned,
            dialog.unread_count,
            dialog.unread_mark,
            Math.max(readMax == null ? 0 : readMax, dialog.read_inbox_max_id)
        );
    }
}
