package org.telegram.messenger.supportmode;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

public final class SupportNotes {

    private final int account;
    private final SupportNoteStore<SupportNote, SupportNoteContent> store;

    SupportNotes(int account) {
        this.account = account;
        this.store = new SupportNoteStore<>(userId ->
            NotificationCenter.getInstance(account)
                .postNotificationName(NotificationCenter.supportNotesDidChange, userId)
        );
    }

    public SupportNote get(long userId) {
        return store.get(userId);
    }

    public int refresh(TLRPC.User user, Utilities.Callback<Boolean> done) {
        final TLRPC.TL_help_getUserInfo req = new TLRPC.TL_help_getUserInfo();
        req.user_id = MessagesController.getInstance(account).getInputUser(user);
        final long userId = user.id;
        return ConnectionsManager.getInstance(account).sendRequest(req, (response, error) ->
            AndroidUtilities.runOnUIThread(() -> {
                final boolean ok = error == null && response instanceof TLRPC.help_UserInfo;
                if (ok) {
                    store.apply(userId, SupportNote.of((TLRPC.help_UserInfo) response));
                }
                if (done != null) {
                    done.run(ok);
                }
            })
        );
    }

    public void cancel(int requestId) {
        ConnectionsManager.getInstance(account).cancelRequest(requestId, true);
    }

    public void save(
        TLRPC.User user,
        SupportNoteContent content,
        Utilities.Callback<Boolean> done
    ) {
        store.save(user.id, content, (value, reply) -> send(user, value, reply), saved -> {
            FileLog.d("SupportNotes account " + account + " save " + (saved ? "done" : "failed"));
            done.run(saved);
        });
    }

    void clear() {
        AndroidUtilities.runOnUIThread(store::clear);
    }

    private SupportNoteStore.Request send(
        TLRPC.User user,
        SupportNoteContent content,
        SupportNoteStore.Reply<SupportNote> reply
    ) {
        final TLRPC.TL_help_editUserInfo req = new TLRPC.TL_help_editUserInfo();
        req.user_id = MessagesController.getInstance(account).getInputUser(user);
        req.message = content.text;
        req.entities = content.entities();
        final int requestId = ConnectionsManager.getInstance(account).sendRequest(
            req,
            (response, error) ->
                AndroidUtilities.runOnUIThread(() -> answer(response, error, reply))
        );
        return () -> cancel(requestId);
    }

    private static void answer(
        TLObject response,
        TLRPC.TL_error error,
        SupportNoteStore.Reply<SupportNote> reply
    ) {
        final boolean ok = error == null && response instanceof TLRPC.help_UserInfo;
        reply.done(ok, ok ? SupportNote.of((TLRPC.help_UserInfo) response) : null);
    }
}
