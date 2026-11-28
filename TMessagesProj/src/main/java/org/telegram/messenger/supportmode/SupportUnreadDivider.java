package org.telegram.messenger.supportmode;

public final class SupportUnreadDivider {

    public static final int STOCK = -1;
    public static final int NEVER = Integer.MAX_VALUE;

    private SupportUnreadDivider() {
    }

    public static int boundary(
        boolean hasReadState,
        boolean unread,
        int readInboxMaxId,
        boolean keepsNoReadState,
        int topMessageId
    ) {
        if (!hasReadState) {
            return STOCK;
        }
        if (unread) {
            return readInboxMaxId;
        }
        if (keepsNoReadState) {
            return NEVER;
        }
        return Math.max(readInboxMaxId, topMessageId);
    }

    public static int unreadAfterId(int boundary) {
        if (boundary == STOCK || boundary == NEVER) {
            return 0;
        }
        return boundary + 1;
    }

    public static boolean divides(int boundary, int messageId, int newestIncomingId) {
        return boundary != STOCK
            && boundary != NEVER
            && messageId > boundary
            && newestIncomingId <= boundary;
    }
}
