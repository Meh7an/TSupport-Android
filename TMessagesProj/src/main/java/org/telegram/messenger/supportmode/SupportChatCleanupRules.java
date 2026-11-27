package org.telegram.messenger.supportmode;

final class SupportChatCleanupRules {

    static final int VACUUM_MIN_REMOVED_CHATS = 10_000;

    private static final long NOTIFICATIONS_USER_ID = 777000;
    private static final long SERVICE_USER_ID = 333000;

    static final class Chat {
        boolean oneToOne = true;
        boolean self;
        boolean serviceUser;
        boolean namedByFolder;
        boolean pinned;
        boolean composerState;
        boolean unsent;
        boolean open;
    }

    static final class Anchor {
        boolean cloud = true;
        int topMessageId;
        boolean pinned;
        boolean held;
        boolean draft;
        boolean peerKnown = true;
    }

    private SupportChatCleanupRules() {
    }

    static boolean removesChat(Chat chat) {
        return chat.oneToOne
            && !chat.self
            && !chat.serviceUser
            && !chat.namedByFolder
            && !chat.pinned
            && !chat.composerState
            && !chat.unsent
            && !chat.open;
    }

    static boolean isServiceUser(long userId) {
        return userId == NOTIFICATIONS_USER_ID || userId == SERVICE_USER_ID;
    }

    static boolean runs(int tillAtLaunch, int till) {
        return till == tillAtLaunch && till > 0;
    }

    static boolean isStillFilling(int holeTimestamp, int till) {
        return SupportChatPeriod.needsLoad(holeTimestamp, till);
    }

    static boolean isHeld(long sortDate, long realDate) {
        return realDate > sortDate;
    }

    static boolean canAnchor(Anchor anchor) {
        return anchor.cloud
            && anchor.topMessageId > 1
            && !anchor.pinned
            && !anchor.held
            && !anchor.draft
            && anchor.peerKnown;
    }

    static boolean runsVacuum(int removedChats, long databaseSize, long freeSpace) {
        return removedChats >= VACUUM_MIN_REMOVED_CHATS && freeSpace >= databaseSize * 2;
    }
}
