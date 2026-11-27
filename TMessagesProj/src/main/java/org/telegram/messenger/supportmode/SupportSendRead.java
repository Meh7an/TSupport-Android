package org.telegram.messenger.supportmode;

public final class SupportSendRead {

    private SupportSendRead() {
    }

    public static Target select(
        long dialogId,
        boolean deferred,
        boolean unjoinedChannel,
        boolean threaded,
        long threadId
    ) {
        if (dialogId == 0 || deferred || unjoinedChannel) {
            return null;
        }
        return new Target(dialogId, threaded ? threadId : 0);
    }

    public static boolean hasReadableNewest(
        int newestMessageId,
        int newestDate,
        boolean encrypted
    ) {
        return encrypted ? newestDate > 0 : newestMessageId > 0;
    }

    public static final class Target {

        public final long dialogId;
        public final long threadId;

        public Target(long dialogId, long threadId) {
            this.dialogId = dialogId;
            this.threadId = threadId;
        }

        public boolean isThread() {
            return threadId != 0;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof Target)) {
                return false;
            }
            final Target target = (Target) other;
            return dialogId == target.dialogId && threadId == target.threadId;
        }

        @Override
        public int hashCode() {
            return 31 * Long.hashCode(dialogId) + Long.hashCode(threadId);
        }

        @Override
        public String toString() {
            return "Target{dialogId=" + dialogId + ", threadId=" + threadId + "}";
        }
    }
}
