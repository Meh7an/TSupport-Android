package org.telegram.messenger.supportmode;

import android.os.SystemClock;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.MessagesStorage;
import org.telegram.messenger.NotificationCenter;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;

public final class SupportChatOrder {

    private enum ResetPhase {
        NONE,
        RESETTING,
        RELOADING
    }

    private final int account;
    private final SupportSettings settings;
    private final SupportChatListLoader chatListLoader;
    private final SupportHeldOrder order = new SupportHeldOrder();
    private volatile boolean syncReported;
    private boolean synced;
    private ResetPhase resetPhase = ResetPhase.NONE;

    SupportChatOrder(int account, SupportSettings settings, SupportChatListLoader chatListLoader) {
        this.account = account;
        this.settings = settings;
        this.chatListLoader = chatListLoader;
    }

    public long sortDate(TLRPC.Dialog dialog, long realDate) {
        return order.sortDate(dialog.id, realDate);
    }

    long listDate(TLRPC.Dialog dialog) {
        return order.sortDate(dialog.id, realDate(SupportController.getInstance(account), dialog));
    }

    boolean isHeld(long dialogId, long realDate) {
        return SupportChatCleanupRules.isHeld(order.sortDate(dialogId, realDate), realDate);
    }

    SupportChatOrder prepare(ArrayList<TLRPC.Dialog> dialogs) {
        if (!order.isHolding()) {
            return null;
        }
        if (resetPhase == ResetPhase.RELOADING
            && chatListLoader.storedState().kind != SupportChatPeriod.Kind.LOADING) {
            resetPhase = ResetPhase.NONE;
            order.setKeepsAbsentRows(false);
        }
        final long mainHole = chatListLoader.serverHole(0);
        final long archiveHole = chatListLoader.serverHole(1);
        final SupportController supportController = SupportController.getInstance(account);
        order.beginPass();
        for (int i = 0, n = dialogs.size(); i < n; i++) {
            final TLRPC.Dialog dialog = dialogs.get(i);
            if (dialog instanceof TLRPC.TL_dialogFolder) {
                continue;
            }
            final long realDate = realDate(supportController, dialog);
            final long hole = dialog.folder_id == 1 ? archiveHole : mainHole;
            order.track(dialog.id, dialog.pinned, dialog.folder_id, realDate, hole);
        }
        order.endPass();
        return this;
    }

    void onUpdatesSynced() {
        if (syncReported) {
            return;
        }
        syncReported = true;
        MessagesStorage.getInstance(account).getStorageQueue().postRunnable(
            () -> AndroidUtilities.runOnUIThread(this::startHolding)
        );
    }

    void onSettingChanged() {
        if (synced) {
            followSetting();
        }
    }

    void onResetStarted() {
        resetPhase = ResetPhase.RESETTING;
        order.setKeepsAbsentRows(true);
    }

    void onReset() {
        if (resetPhase == ResetPhase.RESETTING) {
            resetPhase = ResetPhase.RELOADING;
        }
    }

    private void startHolding() {
        if (synced) {
            return;
        }
        synced = true;
        followSetting();
    }

    private void followSetting() {
        final boolean value = settings.isFixChatsOrder();
        if (value == order.isHolding()) {
            return;
        }
        log("holding order: " + value);
        final MessagesController controller = MessagesController.getInstance(account);
        if (value) {
            order.setHolding(true);
            prepare(controller.getAllDialogs());
            return;
        }
        final long startedAt = SystemClock.elapsedRealtime();
        final int count = heldCount(controller.getAllDialogs());
        order.setHolding(false);
        controller.sortDialogs(null);
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
        log("setting off: re-sorted " + count + " rows in "
            + (SystemClock.elapsedRealtime() - startedAt) + " ms");
    }

    private int heldCount(ArrayList<TLRPC.Dialog> dialogs) {
        final SupportController supportController = SupportController.getInstance(account);
        int count = 0;
        for (int i = 0, n = dialogs.size(); i < n; i++) {
            final TLRPC.Dialog dialog = dialogs.get(i);
            final long realDate = realDate(supportController, dialog);
            if (order.sortDate(dialog.id, realDate) != realDate) {
                count++;
            }
        }
        return count;
    }

    private static long realDate(SupportController supportController, TLRPC.Dialog dialog) {
        return DialogObject.getLastMessageOrDraftDate(dialog, supportController.sortDraft(dialog.id));
    }

    private void log(String text) {
        FileLog.d("SupportController account " + account + " " + text);
    }
}
