package org.telegram.messenger.supportmode;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.SQLite.SQLitePreparedStatement;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.support.LongSparseIntArray;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_update;

import java.util.ArrayList;

final class SupportDeletedUsers extends BaseController {

    private static final long SWEEP_DELAY_MS = 30_000;
    private static final int SWEEP_BATCH_SIZE = 50;
    private static final long SWEEP_BATCH_PAUSE_MS = 50;
    private static final String SELECT_UNREAD_DIALOGS = "SELECT did FROM dialogs"
        + " WHERE unread_count > 0 OR (flags & 1) != 0 OR inbox_max < last_mid";
    private static final String CLEAR_READ_STATE = "UPDATE dialogs"
        + " SET unread_count = 0, inbox_max = MAX(inbox_max, last_mid), flags = flags & ~1"
        + " WHERE did = ?";

    SupportDeletedUsers(int accountNum) {
        super(accountNum);
    }

    void clearReadStates(ArrayList<TLRPC.Dialog> dialogs, ArrayList<TLRPC.User> users) {
        if (dialogs == null) {
            return;
        }
        for (int i = 0, size = dialogs.size(); i < size; i++) {
            final TLRPC.Dialog dialog = dialogs.get(i);
            if (dialog != null && isDeletedUserDialog(dialogIdOf(dialog), users)) {
                applyNothingUnread(dialog);
            }
        }
    }

    boolean ignoresUpdate(TLRPC.Update update) {
        if (update instanceof TL_update.TL_updateReadHistoryInbox) {
            final TLRPC.Peer peer = ((TL_update.TL_updateReadHistoryInbox) update).peer;
            return peer != null && peer.user_id != 0 && isDeletedUserDialog(peer.user_id, null);
        }
        if (update instanceof TL_update.TL_updateDialogUnreadMark) {
            final TL_update.TL_updateDialogUnreadMark mark =
                (TL_update.TL_updateDialogUnreadMark) update;
            final boolean mainThreadMark = mark.unread && mark.saved_peer_id == null;
            if (!mainThreadMark || !(mark.peer instanceof TLRPC.TL_dialogPeer)) {
                return false;
            }
            final TLRPC.Peer peer = ((TLRPC.TL_dialogPeer) mark.peer).peer;
            return peer != null && peer.user_id != 0 && isDeletedUserDialog(peer.user_id, null);
        }
        return false;
    }

    boolean keepsNoReadState(long dialogId) {
        return isDeletedUserDialog(dialogId, null);
    }

    boolean ignoresUnreadMark(long dialogId, long taskId) {
        if (!isDeletedUserDialog(dialogId, null)) {
            return false;
        }
        if (taskId != 0) {
            getMessagesStorage().removePendingTask(taskId);
        }
        return true;
    }

    void scheduleSweep() {
        getMessagesStorage().getStorageQueue().postRunnable(this::startSweep, SWEEP_DELAY_MS);
    }

    private void startSweep() {
        if (!getSupportController().isActive()) {
            return;
        }
        final ArrayList<Long> dialogIds;
        try {
            dialogIds = loadDeletedUserDialogsWithUnread();
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        FileLog.d("SupportDeletedUsers account " + currentAccount + " sweep " + dialogIds.size());
        if (!dialogIds.isEmpty()) {
            sweepBatch(dialogIds, 0);
        }
    }

    private ArrayList<Long> loadDeletedUserDialogsWithUnread() throws Exception {
        final long selfId = getUserConfig().getClientUserId();
        final ArrayList<Long> userIds = new ArrayList<>();
        final SQLiteDatabase database = getMessagesStorage().getDatabase();
        final SQLiteCursor cursor = database.queryFinalized(SELECT_UNREAD_DIALOGS);
        try {
            while (cursor.next()) {
                final long dialogId = cursor.longValue(0);
                if (DialogObject.isUserDialog(dialogId) && dialogId != selfId) {
                    userIds.add(dialogId);
                }
            }
        } finally {
            cursor.dispose();
        }
        final ArrayList<Long> result = new ArrayList<>();
        if (userIds.isEmpty()) {
            return result;
        }
        final ArrayList<TLRPC.User> users = new ArrayList<>();
        getMessagesStorage().getUsersInternal(userIds, users);
        for (int i = 0, size = users.size(); i < size; i++) {
            final TLRPC.User user = users.get(i);
            if (isDeleted(user)) {
                result.add(user.id);
            }
        }
        return result;
    }

    private void sweepBatch(ArrayList<Long> dialogIds, int from) {
        if (!getSupportController().isActive()) {
            return;
        }
        final int to = Math.min(from + SWEEP_BATCH_SIZE, dialogIds.size());
        final ArrayList<Long> batch = new ArrayList<>(dialogIds.subList(from, to));
        try {
            writeBatch(batch);
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        AndroidUtilities.runOnUIThread(() -> applyInMemory(batch));
        if (to < dialogIds.size()) {
            getMessagesStorage().getStorageQueue().postRunnable(
                () -> sweepBatch(dialogIds, to),
                SWEEP_BATCH_PAUSE_MS
            );
        } else {
            finishSweep();
        }
    }

    private void writeBatch(ArrayList<Long> batch) throws Exception {
        final SQLiteDatabase database = getMessagesStorage().getDatabase();
        SQLitePreparedStatement state = null;
        database.beginTransaction();
        try {
            state = database.executeFast(CLEAR_READ_STATE);
            for (int i = 0, size = batch.size(); i < size; i++) {
                state.requery();
                state.bindLong(1, batch.get(i));
                state.step();
            }
        } finally {
            if (state != null) {
                state.dispose();
            }
            database.commitTransaction();
        }
    }

    private void applyInMemory(ArrayList<Long> batch) {
        final MessagesController controller = getMessagesController();
        final LongSparseIntArray updated = new LongSparseIntArray(batch.size());
        for (int i = 0, size = batch.size(); i < size; i++) {
            final long dialogId = batch.get(i);
            final TLRPC.Dialog dialog = controller.dialogs_dict.get(dialogId);
            if (dialog == null) {
                continue;
            }
            applyNothingUnread(dialog);
            final Integer stored = controller.dialogs_read_inbox_max.get(dialogId);
            final int inboxMax = Math.max(stored != null ? stored : 0, dialog.read_inbox_max_id);
            controller.dialogs_read_inbox_max.put(dialogId, inboxMax);
            updated.put(dialogId, 0);
        }
        if (updated.size() == 0) {
            return;
        }
        controller.sortDialogs(null);
        getNotificationsController().processDialogsUpdateRead(updated);
        getNotificationCenter().postNotificationName(
            NotificationCenter.updateInterfaces,
            MessagesController.UPDATE_MASK_READ_DIALOG_MESSAGE
        );
        getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
    }

    private void finishSweep() {
        getMessagesStorage().resetAllUnreadCounters(false);
        AndroidUtilities.runOnUIThread(() -> {
            getMessagesController().sortDialogs(null);
            getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload, true);
        });
    }

    private boolean isDeletedUserDialog(long dialogId, ArrayList<TLRPC.User> users) {
        final long selfId = getUserConfig().getClientUserId();
        if (!DialogObject.isUserDialog(dialogId) || dialogId == selfId) {
            return false;
        }
        return isDeleted(findUser(dialogId, users));
    }

    private TLRPC.User findUser(long userId, ArrayList<TLRPC.User> users) {
        if (users != null) {
            for (int i = 0, size = users.size(); i < size; i++) {
                final TLRPC.User user = users.get(i);
                if (user != null && user.id == userId) {
                    return user;
                }
            }
        }
        return getMessagesController().getUser(userId);
    }

    private static boolean isDeleted(TLRPC.User user) {
        return user != null && !(user instanceof TLRPC.TL_userEmpty) && UserObject.isDeleted(user);
    }

    private static long dialogIdOf(TLRPC.Dialog dialog) {
        if (dialog.id != 0 || dialog.peer == null) {
            return dialog.id;
        }
        return DialogObject.getPeerDialogId(dialog.peer);
    }

    private static void applyNothingUnread(TLRPC.Dialog dialog) {
        final SupportReadState state =
            SupportReadState.nothingUnread(dialog.top_message, dialog.read_inbox_max_id);
        dialog.read_inbox_max_id = state.readInboxMaxId;
        dialog.unread_count = state.unreadCount;
        dialog.unread_mark = state.unreadMark;
    }
}
