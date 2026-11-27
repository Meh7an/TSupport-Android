package org.telegram.messenger.supportmode;

import android.os.SystemClock;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Locale;

final class SupportChatCleanup extends BaseController {

    private static final long START_DELAY_MS = 30_000;
    private static final long STILL_FILLING_RETRY_MS = 60_000;
    private static final long BATCH_PAUSE_MS = 50;
    private static final int BATCH_SIZE = 50;
    private static final int[] FOLDERS = {0, 1};
    private static final String SELECT_ROWS = "SELECT did, date, last_mid, pinned FROM dialogs"
        + " WHERE folder_id = %d AND (date, did) < (%d, %d)"
        + " ORDER BY date DESC, did DESC LIMIT " + BATCH_SIZE;

    private static final class Row {
        final long dialogId;
        final int date;
        final int topMessageId;
        final boolean pinned;

        Row(long dialogId, int date, int topMessageId, boolean pinned) {
            this.dialogId = dialogId;
            this.date = date;
            this.topMessageId = topMessageId;
            this.pinned = pinned;
        }
    }

    private static final class Batch {
        final ArrayList<Long> eligible = new ArrayList<>();
        int held;
    }

    private final SupportChatListLoader loader;
    private final SupportChatOrder order;
    private final SupportChatRemoval removal;
    private volatile boolean stopped;
    private int tillAtLaunch;
    private int cutoff;
    private int folderIndex;
    private int folderRemoved;
    private int removedCount;
    private int heldCount;
    private long startedAt;

    SupportChatCleanup(
        int accountNum,
        SupportChatListLoader loader,
        SupportChatOrder order,
        SupportChatRemoval removal
    ) {
        super(accountNum);
        this.loader = loader;
        this.order = order;
        this.removal = removal;
    }

    void start() {
        tillAtLaunch = loader.getTill();
        startedAt = SystemClock.elapsedRealtime();
        post(this::begin, START_DELAY_MS);
    }

    void stop() {
        stopped = true;
    }

    private void begin() {
        if (stopped) {
            return;
        }
        final int till = loader.getTill();
        if (!SupportChatCleanupRules.runs(tillAtLaunch, till)) {
            log("not running, cutoff " + till + ", at launch " + tillAtLaunch);
            return;
        }
        cutoff = till;
        log("started, cutoff " + cutoff);
        placeBoundary();
    }

    private boolean cutoffChanged() {
        return stopped || loader.getTill() != cutoff;
    }

    private void placeBoundary() {
        if (cutoffChanged() || folderIndex >= FOLDERS.length) {
            finish();
            return;
        }
        final int folderId = FOLDERS[folderIndex];
        AndroidUtilities.runOnUIThread(() -> {
            final int hole = loader.serverHole(folderId);
            post(() -> afterHole(folderId, hole), 0);
        });
    }

    private void afterHole(int folderId, int hole) {
        if (cutoffChanged()) {
            finish();
            return;
        }
        if (SupportChatCleanupRules.isStillFilling(hole, cutoff)) {
            log("folder " + folderId + " still filling, hole " + hole);
            post(this::placeBoundary, STILL_FILLING_RETRY_MS);
            return;
        }
        seekBoundary(folderId, cutoff + 1, Long.MIN_VALUE);
    }

    private void seekBoundary(int folderId, int date, long dialogId) {
        final ArrayList<Row> rows = readRows(folderId, date, dialogId);
        if (rows == null) {
            finish();
            return;
        }
        if (rows.isEmpty()) {
            log("folder " + folderId + " has nothing past the cutoff");
            nextFolder();
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            final SupportChatFacts facts = SupportChatFacts.read(currentAccount);
            for (int i = 0, size = rows.size(); i < size; i++) {
                final Row row = rows.get(i);
                final long[] peer = offsetPeer(row.dialogId);
                if (SupportChatCleanupRules.canAnchor(anchor(facts, row, peer))) {
                    rewind(folderId, row, peer);
                    post(() -> removeBatch(folderId, row.date, row.dialogId), 0);
                    return;
                }
            }
            final Row last = rows.get(rows.size() - 1);
            post(() -> {
                if (rows.size() < BATCH_SIZE) {
                    log("folder " + folderId + " has no boundary past the cutoff");
                    nextFolder();
                } else {
                    seekBoundary(folderId, last.date, last.dialogId);
                }
            }, 0);
        });
    }

    private SupportChatCleanupRules.Anchor anchor(SupportChatFacts facts, Row row, long[] peer) {
        final SupportChatCleanupRules.Anchor anchor = new SupportChatCleanupRules.Anchor();
        anchor.cloud = !DialogObject.isEncryptedDialog(row.dialogId)
            && !DialogObject.isFolderDialogId(row.dialogId);
        anchor.topMessageId = row.topMessageId;
        anchor.pinned = row.pinned;
        anchor.held = order.isHeld(row.dialogId, facts.realDate(row.dialogId, row.date));
        anchor.draft = facts.hasComposerState(row.dialogId);
        anchor.peerKnown = peer != null;
        return anchor;
    }

    private long[] offsetPeer(long dialogId) {
        final MessagesController controller = getMessagesController();
        if (DialogObject.isUserDialog(dialogId)) {
            final TLRPC.User user = controller.getUser(dialogId);
            return user == null ? null : new long[]{dialogId, 0, 0, user.access_hash};
        }
        if (!DialogObject.isChatDialog(dialogId)) {
            return null;
        }
        final TLRPC.Chat chat = controller.getChat(-dialogId);
        if (chat == null) {
            return null;
        }
        if (ChatObject.isChannel(chat)) {
            return new long[]{0, 0, chat.id, chat.access_hash};
        }
        return new long[]{0, chat.id, 0, chat.access_hash};
    }

    private void rewind(int folderId, Row row, long[] peer) {
        log("folder " + folderId + " boundary at " + row.date);
        getUserConfig().setDialogsLoadOffset(
            folderId,
            row.topMessageId,
            row.date,
            peer[0],
            peer[1],
            peer[2],
            peer[3]
        );
        final MessagesController controller = getMessagesController();
        controller.markServerDialogsNotEnded(folderId);
        controller.sortDialogs(null);
        getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
    }

    private void removeBatch(int folderId, int date, long dialogId) {
        if (cutoffChanged()) {
            finish();
            return;
        }
        final ArrayList<Row> rows = readRows(folderId, date, dialogId);
        if (rows == null) {
            finish();
            return;
        }
        if (rows.isEmpty()) {
            nextFolder();
            return;
        }
        final ArrayList<Long> dialogIds = new ArrayList<>(rows.size());
        for (int i = 0, size = rows.size(); i < size; i++) {
            dialogIds.add(rows.get(i).dialogId);
        }
        final HashSet<Long> unsent;
        try {
            unsent = removal.unsentAmong(dialogIds);
        } catch (Exception e) {
            FileLog.e(e);
            finish();
            return;
        }
        AndroidUtilities.runOnUIThread(() -> {
            final Batch batch = eligibleAmong(rows, unsent);
            post(() -> removeEligible(folderId, rows, batch), 0);
        });
    }

    private Batch eligibleAmong(ArrayList<Row> rows, HashSet<Long> unsent) {
        final SupportChatFacts facts = SupportChatFacts.read(currentAccount);
        final Batch batch = new Batch();
        for (int i = 0, size = rows.size(); i < size; i++) {
            final Row row = rows.get(i);
            if (order.isHeld(row.dialogId, facts.realDate(row.dialogId, row.date))) {
                batch.held++;
                continue;
            }
            final SupportChatCleanupRules.Chat chat =
                facts.chat(row.dialogId, row.pinned, unsent.contains(row.dialogId));
            if (SupportChatCleanupRules.removesChat(chat)) {
                batch.eligible.add(row.dialogId);
            }
        }
        return batch;
    }

    private void removeEligible(int folderId, ArrayList<Row> rows, Batch batch) {
        if (cutoffChanged()) {
            finish();
            return;
        }
        heldCount += batch.held;
        if (!batch.eligible.isEmpty()) {
            try {
                removal.remove(batch.eligible);
            } catch (Exception e) {
                FileLog.e(e);
                finish();
                return;
            }
            AndroidUtilities.runOnUIThread(
                () -> getMessagesController().removeDialogsLocally(batch.eligible)
            );
        }
        folderRemoved += batch.eligible.size();
        removedCount += batch.eligible.size();
        if (rows.size() < BATCH_SIZE) {
            nextFolder();
            return;
        }
        final Row last = rows.get(rows.size() - 1);
        post(() -> removeBatch(folderId, last.date, last.dialogId), BATCH_PAUSE_MS);
    }

    private void nextFolder() {
        log("folder " + FOLDERS[folderIndex] + " removed " + folderRemoved + " chats");
        folderIndex++;
        folderRemoved = 0;
        placeBoundary();
    }

    private void finish() {
        final boolean changed = cutoffChanged();
        final long durationMs = SystemClock.elapsedRealtime() - startedAt;
        log("removed " + removedCount + " chats, held " + heldCount + ", in " + durationMs
            + " ms, cutoff changed: " + changed);
        if (removedCount > 0) {
            getMessagesStorage().resetAllUnreadCounters(false);
        }
        final long databaseSize = removal.databaseSize();
        final long freeSpace = removal.freeSpace();
        final boolean vacuums = !changed
            && SupportChatCleanupRules.runsVacuum(removedCount, databaseSize, freeSpace);
        log("vacuum " + vacuums + ", database " + databaseSize + " bytes, free " + freeSpace
            + " bytes");
        if (!vacuums) {
            return;
        }
        final long vacuumStartedAt = SystemClock.elapsedRealtime();
        try {
            removal.vacuum();
        } catch (Exception e) {
            FileLog.e(e);
            return;
        }
        log("vacuum took " + (SystemClock.elapsedRealtime() - vacuumStartedAt) + " ms, "
            + databaseSize + " to " + removal.databaseSize() + " bytes");
    }

    private ArrayList<Row> readRows(int folderId, int date, long dialogId) {
        final ArrayList<Row> rows = new ArrayList<>();
        SQLiteCursor cursor = null;
        try {
            cursor = getMessagesStorage().getDatabase().queryFinalized(
                String.format(Locale.US, SELECT_ROWS, folderId, date, dialogId)
            );
            while (cursor.next()) {
                rows.add(new Row(
                    cursor.longValue(0),
                    cursor.intValue(1),
                    cursor.intValue(2),
                    cursor.intValue(3) != 0
                ));
            }
        } catch (Exception e) {
            FileLog.e(e);
            return null;
        } finally {
            if (cursor != null) {
                cursor.dispose();
            }
        }
        return rows;
    }

    private void post(Runnable runnable, long delayMs) {
        getMessagesStorage().getStorageQueue().postRunnable(runnable, delayMs);
    }

    private void log(String text) {
        FileLog.d("SupportChatCleanup account " + currentAccount + " " + text);
    }
}
