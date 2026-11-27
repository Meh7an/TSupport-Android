package org.telegram.messenger.supportmode;

public final class SupportReadState {

    public final int readInboxMaxId;
    public final int unreadCount;
    public final boolean unreadMark;

    private SupportReadState(int readInboxMaxId, int unreadCount, boolean unreadMark) {
        this.readInboxMaxId = readInboxMaxId;
        this.unreadCount = unreadCount;
        this.unreadMark = unreadMark;
    }

    public static SupportReadState nothingUnread(int newestMessageId, int readInboxMaxId) {
        return new SupportReadState(Math.max(newestMessageId, readInboxMaxId), 0, false);
    }
}
