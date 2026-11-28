package org.telegram.messenger.supportmode;

import android.text.TextUtils;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

final class SupportClaims implements SupportClaimState.Port,
    NotificationCenter.NotificationCenterDelegate {

    private static final class OpenChat {
        final int token;
        final long dialogId;

        OpenChat(int token, long dialogId) {
            this.token = token;
            this.dialogId = dialogId;
        }
    }

    private final int account;
    private final long installationTag;
    private final SupportClaimState state;
    private final ArrayList<OpenChat> openChats = new ArrayList<>();
    private final Runnable closeRunnable = this::applyClosed;
    private final Runnable reclaimRunnable = this::reclaim;
    private final Runnable expiryRunnable = this::expire;
    private int nextToken;
    private long publishedDialogId;
    private int readRequestId;
    private int claimRequestId;
    private boolean stopped;

    SupportClaims(int account, SupportClaimStore store) {
        this.account = account;
        installationTag = store.installationTag();
        state = new SupportClaimState(SupportClaimText.ownTag(installationTag), this);
        AndroidUtilities.runOnUIThread(this::start);
    }

    int update(int token, long dialogId) {
        if (stopped) {
            return 0;
        }
        if (token != 0) {
            for (int i = 0; i < openChats.size(); i++) {
                final OpenChat chat = openChats.get(i);
                if (chat.token == token) {
                    if (chat.dialogId == dialogId) {
                        return token;
                    }
                    openChats.remove(i);
                    break;
                }
            }
        }
        int result = 0;
        if (dialogId != 0) {
            result = ++nextToken;
            openChats.add(new OpenChat(result, dialogId));
        }
        publish();
        return result;
    }

    SupportClaimText.Claim claim(long dialogId) {
        return stopped ? null : state.claim(dialogId);
    }

    void onReceivedDraft(long dialogId, TLRPC.DraftMessage draft) {
        final String text = draftText(draft);
        AndroidUtilities.runOnUIThread(() -> {
            if (!stopped && tracks(dialogId)) {
                final boolean shown = state.claim(dialogId) != null;
                state.apply(dialogId, text, now());
                if (shown || state.claim(dialogId) != null) {
                    FileLog.d("SupportClaims account " + account + " claim draft received: "
                        + (state.claim(dialogId) != null ? "held" : "cleared"));
                }
            }
        });
    }

    void releaseOnLogout() {
        if (!stopped) {
            state.release(now(), null);
        }
    }

    void release(Runnable done) {
        AndroidUtilities.runOnUIThread(() -> {
            if (stopped) {
                done.run();
                return;
            }
            state.release(now(), done);
        });
    }

    void stop() {
        AndroidUtilities.runOnUIThread(() -> {
            stopped = true;
            NotificationCenter.getInstance(account)
                .removeObserver(this, NotificationCenter.messageReceivedByServer);
            AndroidUtilities.cancelRunOnUIThread(closeRunnable);
            AndroidUtilities.cancelRunOnUIThread(expiryRunnable);
            cancelRead();
            cancelClaim();
            openChats.clear();
        });
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id != NotificationCenter.messageReceivedByServer || stopped || args.length < 4) {
            return;
        }
        if (args.length > 6 && Boolean.TRUE.equals(args[6])) {
            return;
        }
        if (args[3] instanceof Long) {
            state.onDelivered((Long) args[3], now());
        }
    }

    @Override
    public void readDraft(long dialogId) {
        cancelRead();
        final TLRPC.TL_inputDialogPeer peer = new TLRPC.TL_inputDialogPeer();
        peer.peer = MessagesController.getInstance(account).getInputPeer(dialogId);
        final TLRPC.TL_messages_getPeerDialogs request = new TLRPC.TL_messages_getPeerDialogs();
        request.peers.add(peer);
        readRequestId = connections().sendRequest(request, (response, error) ->
            AndroidUtilities.runOnUIThread(() -> onDraftRead(dialogId, response))
        );
    }

    @Override
    public void cancelRead() {
        if (readRequestId != 0) {
            connections().cancelRequest(readRequestId, true);
            readRequestId = 0;
        }
    }

    @Override
    public void saveClaim(long dialogId, String text) {
        cancelClaimRequest();
        FileLog.d("SupportClaims account " + account + " claim sent");
        claimRequestId = connections().sendRequest(saveDraft(dialogId, text), (response, error) -> {
        });
    }

    @Override
    public void cancelClaim() {
        cancelClaimRequest();
        AndroidUtilities.cancelRunOnUIThread(reclaimRunnable);
    }

    @Override
    public void release(long dialogId, Runnable done) {
        FileLog.d("SupportClaims account " + account + " release sent");
        connections().sendRequest(saveDraft(dialogId, ""), (response, error) -> {
            if (done != null) {
                AndroidUtilities.runOnUIThread(done);
            }
        });
    }

    @Override
    public void startReclaimTimer() {
        AndroidUtilities.cancelRunOnUIThread(reclaimRunnable);
        AndroidUtilities.runOnUIThread(reclaimRunnable, SupportClaimText.RECLAIM_MS);
    }

    @Override
    public void scheduleExpiry(long delaySeconds) {
        AndroidUtilities.cancelRunOnUIThread(expiryRunnable);
        if (delaySeconds != SupportClaimState.NO_EXPIRY) {
            AndroidUtilities.runOnUIThread(expiryRunnable, Math.max(0, delaySeconds) * 1000L);
        }
    }

    @Override
    public void claimsChanged() {
        FileLog.d("SupportClaims account " + account + " claims changed");
        NotificationCenter.getInstance(account)
            .postNotificationName(NotificationCenter.supportClaimsDidChange);
    }

    private void start() {
        if (stopped) {
            return;
        }
        NotificationCenter.getInstance(account)
            .addObserver(this, NotificationCenter.messageReceivedByServer);
        connections().sendRequest(new TLRPC.TL_help_getSupportName(), (response, error) -> {
            final boolean known = response instanceof TLRPC.TL_help_supportName;
            final String name = known
                ? ((TLRPC.TL_help_supportName) response).name
                : SupportClaimText.fallbackName(installationTag);
            AndroidUtilities.runOnUIThread(() -> {
                if (stopped) {
                    return;
                }
                FileLog.d("SupportClaims account " + account + " name "
                    + (known ? "from server" : "fallback"));
                state.setName(name == null ? "" : name, now());
            });
        });
    }

    private void publish() {
        final long top = openChats.isEmpty() ? 0 : openChats.get(openChats.size() - 1).dialogId;
        if (top == publishedDialogId) {
            return;
        }
        publishedDialogId = top;
        AndroidUtilities.cancelRunOnUIThread(closeRunnable);
        if (top == 0) {
            AndroidUtilities.runOnUIThread(closeRunnable, SupportClaimText.RELEASE_DELAY_MS);
        } else {
            state.setOpenChat(top, tracks(top), now());
        }
    }

    private void applyClosed() {
        if (!stopped) {
            state.setOpenChat(0, false, now());
        }
    }

    private void reclaim() {
        if (stopped) {
            return;
        }
        AndroidUtilities.runOnUIThread(reclaimRunnable, SupportClaimText.RECLAIM_MS);
        state.onReclaimTimer(now());
    }

    private void expire() {
        if (!stopped) {
            state.onExpiryTimer(now());
        }
    }

    private void onDraftRead(long dialogId, TLObject response) {
        if (stopped) {
            return;
        }
        final boolean read = response instanceof TLRPC.TL_messages_peerDialogs;
        String text = null;
        if (read) {
            for (TLRPC.Dialog dialog : ((TLRPC.TL_messages_peerDialogs) response).dialogs) {
                if (dialog.peer != null && DialogObject.getPeerDialogId(dialog.peer) == dialogId) {
                    text = draftText(dialog.draft);
                    break;
                }
            }
        }
        state.onDraftRead(dialogId, read, text, now());
    }

    private void cancelClaimRequest() {
        if (claimRequestId != 0) {
            connections().cancelRequest(claimRequestId, true);
            claimRequestId = 0;
        }
    }

    private boolean tracks(long dialogId) {
        final TLRPC.User user = dialogId > 0
            ? MessagesController.getInstance(account).getUser(dialogId)
            : null;
        final long selfId = UserConfig.getInstance(account).getClientUserId();
        return SupportClaimText.tracks(dialogId, selfId, user != null && user.bot);
    }

    private TLRPC.TL_messages_saveDraft saveDraft(long dialogId, String text) {
        final TLRPC.TL_messages_saveDraft request = new TLRPC.TL_messages_saveDraft();
        request.peer = MessagesController.getInstance(account).getInputPeer(dialogId);
        request.message = text;
        return request;
    }

    private ConnectionsManager connections() {
        return ConnectionsManager.getInstance(account);
    }

    private int now() {
        return connections().getCurrentTime();
    }

    private static String draftText(TLRPC.DraftMessage draft) {
        return draft == null || TextUtils.isEmpty(draft.message) ? null : draft.message;
    }
}
