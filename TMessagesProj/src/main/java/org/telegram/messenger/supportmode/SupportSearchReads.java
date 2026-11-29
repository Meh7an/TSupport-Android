package org.telegram.messenger.supportmode;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;

public final class SupportSearchReads extends BaseController {

    private static final int PEERS_PER_REQUEST = 100;

    private static final class State {
        final int unreadCount;
        final boolean unreadMark;

        State(int unreadCount, boolean unreadMark) {
            this.unreadCount = unreadCount;
            this.unreadMark = unreadMark;
        }
    }

    private final HashMap<Long, State> states = new HashMap<>();
    private final HashSet<Long> requested = new HashSet<>();

    SupportSearchReads(int accountNum) {
        super(accountNum);
    }

    public int unreadCount(long dialogId) {
        final TLRPC.Dialog dialog = getMessagesController().dialogs_dict.get(dialogId);
        if (dialog != null) {
            return dialog.unread_count;
        }
        final State state = states.get(dialogId);
        return state == null ? 0 : state.unreadCount;
    }

    public boolean unreadMark(long dialogId) {
        final TLRPC.Dialog dialog = getMessagesController().dialogs_dict.get(dialogId);
        if (dialog != null) {
            return dialog.unread_mark;
        }
        final State state = states.get(dialogId);
        return state != null && state.unreadMark;
    }

    public void resetRequests() {
        requested.clear();
    }

    public void fetchMissing(Collection<Long> dialogIds, Runnable loaded) {
        final MessagesController controller = getMessagesController();
        final ArrayList<TLRPC.InputDialogPeer> peers = new ArrayList<>();
        for (Long dialogId : dialogIds) {
            if (DialogObject.isEncryptedDialog(dialogId)
                || controller.dialogs_dict.get(dialogId) != null
                || !requested.add(dialogId)) {
                continue;
            }
            final TLRPC.InputPeer inputPeer = controller.getInputPeer(dialogId);
            if (inputPeer == null || inputPeer instanceof TLRPC.TL_inputPeerEmpty
                || inputPeer instanceof TLRPC.TL_inputPeerChannel && inputPeer.access_hash == 0) {
                continue;
            }
            final TLRPC.TL_inputDialogPeer peer = new TLRPC.TL_inputDialogPeer();
            peer.peer = inputPeer;
            peers.add(peer);
        }
        for (int start = 0; start < peers.size(); start += PEERS_PER_REQUEST) {
            final int end = Math.min(start + PEERS_PER_REQUEST, peers.size());
            request(new ArrayList<>(peers.subList(start, end)), loaded);
        }
    }

    private void request(ArrayList<TLRPC.InputDialogPeer> peers, Runnable loaded) {
        final TLRPC.TL_messages_getPeerDialogs req = new TLRPC.TL_messages_getPeerDialogs();
        req.peers = peers;
        getConnectionsManager().sendRequest(req, (response, error) -> {
            if (!(response instanceof TLRPC.TL_messages_peerDialogs)) {
                FileLog.d("SupportSearchReads account " + currentAccount + " fetch of "
                    + peers.size() + " failed");
                return;
            }
            final TLRPC.TL_messages_peerDialogs res = (TLRPC.TL_messages_peerDialogs) response;
            AndroidUtilities.runOnUIThread(() -> store(res, loaded));
        });
    }

    private void store(TLRPC.TL_messages_peerDialogs res, Runnable loaded) {
        final MessagesController controller = getMessagesController();
        getSupportController().clearDeletedUsersReadStates(res.dialogs, res.users);
        controller.putUsers(res.users, false);
        controller.putChats(res.chats, false);
        int stored = 0;
        for (int i = 0, n = res.dialogs.size(); i < n; i++) {
            final TLRPC.Dialog dialog = res.dialogs.get(i);
            DialogObject.initDialog(dialog);
            if (dialog.id == 0 || controller.dialogs_dict.get(dialog.id) != null) {
                continue;
            }
            states.put(dialog.id, new State(dialog.unread_count, dialog.unread_mark));
            raise(controller.dialogs_read_inbox_max, dialog.id, dialog.read_inbox_max_id);
            raise(controller.dialogs_read_outbox_max, dialog.id, dialog.read_outbox_max_id);
            if (dialog.notify_settings != null) {
                getNotificationsController().getNotificationsSettingsFacade()
                    .applyDialogNotificationsSettings(dialog.id, 0, dialog.notify_settings);
            }
            stored++;
        }
        FileLog.d("SupportSearchReads account " + currentAccount + " stored " + stored
            + " of " + res.dialogs.size());
        loaded.run();
    }

    private static void raise(ConcurrentHashMap<Long, Integer> readMax, long dialogId, int value) {
        final Integer current = readMax.get(dialogId);
        readMax.put(dialogId, current == null ? value : Math.max(current, value));
    }
}
