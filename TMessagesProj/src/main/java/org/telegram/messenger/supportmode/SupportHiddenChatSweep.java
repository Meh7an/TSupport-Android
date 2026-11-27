package org.telegram.messenger.supportmode;

import android.os.SystemClock;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;

import java.util.ArrayList;
import java.util.HashSet;

final class SupportHiddenChatSweep extends BaseController {

    private static final long START_DELAY_MS = 90_000;
    private static final long BATCH_PAUSE_MS = 50;
    private static final int BATCH_SIZE = 500;
    private static final String SELECT_ORPHANS = "SELECT DISTINCT uid FROM messages_v2"
        + " WHERE uid > 0 AND mid > 0 AND uid NOT IN (SELECT did FROM dialogs)";

    private final SupportChatRemoval removal;
    private volatile boolean stopped;
    private int clearedCount;
    private long startedAt;

    SupportHiddenChatSweep(int accountNum, SupportChatRemoval removal) {
        super(accountNum);
        this.removal = removal;
    }

    void start() {
        post(this::begin, START_DELAY_MS);
    }

    void stop() {
        stopped = true;
    }

    private void begin() {
        if (stopped) {
            return;
        }
        startedAt = SystemClock.elapsedRealtime();
        final ArrayList<Long> dialogIds = readOrphans();
        if (dialogIds == null) {
            return;
        }
        log("found " + dialogIds.size() + " one-to-one histories outside the list");
        sweepBatch(dialogIds, 0);
    }

    private void sweepBatch(ArrayList<Long> dialogIds, int from) {
        if (stopped) {
            return;
        }
        if (from >= dialogIds.size()) {
            log("cleared " + clearedCount + " of " + dialogIds.size() + " in "
                + (SystemClock.elapsedRealtime() - startedAt) + " ms");
            return;
        }
        final int to = Math.min(from + BATCH_SIZE, dialogIds.size());
        final ArrayList<Long> batch = new ArrayList<>(dialogIds.subList(from, to));
        final HashSet<Long> unsent;
        try {
            unsent = removal.unsentAmong(batch);
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            final ArrayList<Long> eligible = eligibleAmong(batch, unsent);
            post(() -> clear(dialogIds, to, eligible), 0);
        });
    }

    private ArrayList<Long> eligibleAmong(ArrayList<Long> batch, HashSet<Long> unsent) {
        final SupportChatFacts facts = SupportChatFacts.read(currentAccount);
        final ArrayList<Long> eligible = new ArrayList<>();
        for (int i = 0, size = batch.size(); i < size; i++) {
            final long dialogId = batch.get(i);
            if (facts.isListed(dialogId)) {
                continue;
            }
            final boolean isUnsent = unsent.contains(dialogId);
            if (SupportChatCleanupRules.removesChat(facts.chat(dialogId, false, isUnsent))) {
                eligible.add(dialogId);
            }
        }
        return eligible;
    }

    private void clear(ArrayList<Long> dialogIds, int next, ArrayList<Long> eligible) {
        if (stopped) {
            return;
        }
        try {
            removal.remove(eligible);
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        clearedCount += eligible.size();
        post(() -> sweepBatch(dialogIds, next), BATCH_PAUSE_MS);
    }

    private ArrayList<Long> readOrphans() {
        final long selfId = getUserConfig().getClientUserId();
        final ArrayList<Long> result = new ArrayList<>();
        SQLiteCursor cursor = null;
        try {
            cursor = getMessagesStorage().getDatabase().queryFinalized(SELECT_ORPHANS);
            while (cursor.next()) {
                final long dialogId = cursor.longValue(0);
                if (DialogObject.isUserDialog(dialogId) && dialogId != selfId) {
                    result.add(dialogId);
                }
            }
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
        return result;
    }

    private void post(Runnable runnable, long delayMs) {
        getMessagesStorage().getStorageQueue().postRunnable(runnable, delayMs);
    }

    private void log(String text) {
        FileLog.d("SupportHiddenChatSweep account " + currentAccount + " " + text);
    }
}
