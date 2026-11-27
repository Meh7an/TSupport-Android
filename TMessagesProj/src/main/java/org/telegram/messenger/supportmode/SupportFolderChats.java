package org.telegram.messenger.supportmode;

import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.support.LongSparseIntArray;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;

final class SupportFolderChats extends BaseController
    implements NotificationCenter.NotificationCenterDelegate {

    private static final int BATCH_SIZE = 100;

    private final HashSet<Long> tried = new HashSet<>();
    private final ArrayList<Long> queue = new ArrayList<>();
    private boolean started;
    private boolean requesting;

    SupportFolderChats(int accountNum) {
        super(accountNum);
    }

    void start() {
        AndroidUtilities.runOnUIThread(() -> {
            if (started) {
                return;
            }
            started = true;
            getNotificationCenter().addObserver(this, NotificationCenter.dialogFiltersUpdated);
            collect();
        });
    }

    void restart() {
        AndroidUtilities.runOnUIThread(() -> {
            if (!started) {
                return;
            }
            tried.clear();
            queue.clear();
            collect();
        });
    }

    void stop() {
        AndroidUtilities.runOnUIThread(() -> {
            if (!started) {
                return;
            }
            started = false;
            getNotificationCenter().removeObserver(this, NotificationCenter.dialogFiltersUpdated);
            tried.clear();
            queue.clear();
        });
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.dialogFiltersUpdated && started) {
            collect();
        }
    }

    private void collect() {
        final MessagesController controller = getMessagesController();
        if (!controller.dialogFiltersLoaded) {
            return;
        }
        final ArrayList<Long> candidates = new ArrayList<>();
        for (final long dialogId : namedDialogIds(controller.getDialogFilters())) {
            if (tried.contains(dialogId) || controller.dialogs_dict.get(dialogId) != null) {
                continue;
            }
            if (!isKnownPeer(controller, dialogId)) {
                continue;
            }
            tried.add(dialogId);
            candidates.add(dialogId);
        }
        if (candidates.isEmpty()) {
            return;
        }
        getMessagesStorage().getStorageQueue().postRunnable(() -> {
            final ArrayList<Long> missing = withoutStored(candidates);
            AndroidUtilities.runOnUIThread(() -> enqueue(missing));
        });
    }

    private static LinkedHashSet<Long> namedDialogIds(
        ArrayList<MessagesController.DialogFilter> filters
    ) {
        final LinkedHashSet<Long> pinned = new LinkedHashSet<>();
        final LinkedHashSet<Long> included = new LinkedHashSet<>();
        for (int i = 0, size = filters.size(); i < size; i++) {
            final MessagesController.DialogFilter filter = filters.get(i);
            final LongSparseIntArray pinnedDialogs = filter.pinnedDialogs;
            for (int j = 0, count = pinnedDialogs.size(); j < count; j++) {
                pinned.add(pinnedDialogs.keyAt(j));
            }
            included.addAll(filter.alwaysShow);
        }
        pinned.addAll(included);
        pinned.removeIf(DialogObject::isEncryptedDialog);
        return pinned;
    }

    private static boolean isKnownPeer(MessagesController controller, long dialogId) {
        if (DialogObject.isUserDialog(dialogId)) {
            return controller.getUser(dialogId) != null;
        }
        return dialogId < 0 && controller.getChat(-dialogId) != null;
    }

    private ArrayList<Long> withoutStored(ArrayList<Long> candidates) {
        final HashSet<Long> stored = new HashSet<>();
        SQLiteCursor cursor = null;
        try {
            cursor = getMessagesStorage().getDatabase().queryFinalized(
                "SELECT did FROM dialogs WHERE did IN (" + TextUtils.join(",", candidates) + ")"
            );
            while (cursor.next()) {
                stored.add(cursor.longValue(0));
            }
        } catch (Exception e) {
            FileLog.e(e);
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
        final ArrayList<Long> missing = new ArrayList<>();
        for (int i = 0, size = candidates.size(); i < size; i++) {
            final Long dialogId = candidates.get(i);
            if (!stored.contains(dialogId)) {
                missing.add(dialogId);
            }
        }
        return missing;
    }

    private void enqueue(ArrayList<Long> missing) {
        if (!started || missing.isEmpty()) {
            return;
        }
        FileLog.d("SupportFolderChats account " + currentAccount + " fetch " + missing.size());
        queue.addAll(missing);
        requestNext();
    }

    private void requestNext() {
        if (!started || requesting || queue.isEmpty()) {
            return;
        }
        final MessagesController controller = getMessagesController();
        final TLRPC.TL_messages_getPeerDialogs request = new TLRPC.TL_messages_getPeerDialogs();
        while (!queue.isEmpty() && request.peers.size() < BATCH_SIZE) {
            final TLRPC.TL_inputDialogPeer peer = new TLRPC.TL_inputDialogPeer();
            peer.peer = controller.getInputPeer(queue.remove(0));
            request.peers.add(peer);
        }
        requesting = true;
        getConnectionsManager().sendRequest(request, (response, error) -> {
            if (response instanceof TLRPC.TL_messages_peerDialogs) {
                store((TLRPC.TL_messages_peerDialogs) response);
            } else if (error != null) {
                FileLog.d("SupportFolderChats account " + currentAccount + " error " + error.text);
            }
            AndroidUtilities.runOnUIThread(() -> {
                requesting = false;
                requestNext();
            });
        });
    }

    private void store(TLRPC.TL_messages_peerDialogs response) {
        if (response.dialogs.isEmpty()) {
            return;
        }
        final TLRPC.TL_messages_dialogs dialogs = new TLRPC.TL_messages_dialogs();
        dialogs.dialogs.addAll(response.dialogs);
        dialogs.messages.addAll(response.messages);
        dialogs.users.addAll(response.users);
        dialogs.chats.addAll(response.chats);
        getMessagesController().processLoadedDialogs(
            dialogs,
            null,
            null,
            0,
            0,
            dialogs.dialogs.size(),
            MessagesController.DIALOGS_LOAD_TYPE_UNKNOWN,
            false,
            false,
            false
        );
    }
}
