package org.telegram.messenger.supportmode;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.UserConfig;
import org.telegram.tgnet.ConnectionsManager;

final class SupportChatListLoader {

    private static final int PAGE_SIZE = 100;
    private static final int[] SERVER_FOLDERS = {0, 1};

    private final int account;
    private final SupportSettings settings;
    private int period;
    private int till;

    SupportChatListLoader(int account, SupportSettings settings) {
        this.account = account;
        this.settings = settings;
        restart();
    }

    boolean holds(int folderId) {
        return SupportChatPeriod.isHeld(serverHole(folderId), getTill());
    }

    void continueLoading() {
        final MessagesController controller = MessagesController.getInstance(account);
        final int currentTill = getTill();
        for (final int folderId : SERVER_FOLDERS) {
            if (controller.isLoadingDialogs(folderId)) {
                continue;
            }
            if (!SupportChatPeriod.needsLoad(serverHole(folderId), currentTill)) {
                continue;
            }
            final boolean fromCache = !controller.isDialogsEndReached(folderId);
            controller.loadDialogs(folderId, -1, PAGE_SIZE, fromCache);
        }
    }

    void setPeriod(int value) {
        settings.setChatLoadPeriod(value);
        restart();
        afterTillChange();
    }

    void loadMore(int holeTimestamp) {
        synchronized (this) {
            till = SupportChatPeriod.tillAfterLoadMore(till, holeTimestamp, period);
        }
        afterTillChange();
    }

    SupportChatPeriod.State storedState() {
        final int[] holes = new int[SERVER_FOLDERS.length];
        for (int i = 0; i < SERVER_FOLDERS.length; i++) {
            holes[i] = serverHole(SERVER_FOLDERS[i]);
        }
        return SupportChatPeriod.state(getTill(), holes);
    }

    SupportChatPeriod.State listState(int... folderIds) {
        final MessagesController controller = MessagesController.getInstance(account);
        final int[] holes = new int[folderIds.length];
        for (int i = 0; i < folderIds.length; i++) {
            final int folderId = folderIds[i];
            final boolean cacheRead = controller.isDialogsEndReached(folderId);
            holes[i] = cacheRead ? serverHole(folderId) : SupportChatPeriod.TOP_HOLE;
        }
        return SupportChatPeriod.state(getTill(), holes);
    }

    private synchronized int getTill() {
        return till;
    }

    private void restart() {
        final int now = ConnectionsManager.getInstance(account).getCurrentTime();
        final int value = settings.getChatLoadPeriod();
        synchronized (this) {
            period = value;
            till = SupportChatPeriod.initialTill(now, value);
        }
    }

    private void afterTillChange() {
        continueLoading();
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.dialogsNeedReload);
    }

    private int serverHole(int folderId) {
        if (folderId != 0 && folderId != 1) {
            return SupportChatPeriod.NO_HOLE;
        }
        final long[] offsets = UserConfig.getInstance(account).getDialogLoadOffsets(folderId);
        return SupportChatPeriod.holeTimestamp(
            offsets[UserConfig.i_dialogsLoadOffsetId],
            offsets[UserConfig.i_dialogsLoadOffsetDate],
            MessagesController.getInstance(account).isServerDialogsEndReached(folderId)
        );
    }
}
