package org.telegram.messenger.supportmode;

public final class SupportOutgoingOnlyRules {

    public static final long SERVICE_NOTIFICATIONS_ID = 777000;

    private SupportOutgoingOnlyRules() {
    }

    public static boolean hides(
        long dialogId,
        long selfId,
        boolean userChat,
        boolean pinned,
        int unreadCount,
        boolean unreadMark,
        int readInboxMaxId
    ) {
        if (!userChat || dialogId == selfId || dialogId == SERVICE_NOTIFICATIONS_ID || pinned) {
            return false;
        }
        return unreadCount == 0 && !unreadMark && readInboxMaxId == 0;
    }
}
