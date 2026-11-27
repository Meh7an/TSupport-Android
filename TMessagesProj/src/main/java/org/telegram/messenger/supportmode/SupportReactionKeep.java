package org.telegram.messenger.supportmode;

public final class SupportReactionKeep {

    static final int FLAG_CHOSEN = 1;
    static final int FLAG_RECENT_REACTIONS = 2;
    static final int FLAG_TOP_REACTORS = 16;

    private SupportReactionKeep() {
    }

    public static <T> T keep(T incoming, T stored) {
        return incoming != null ? incoming : stored;
    }

    public static boolean needsStored(boolean hasIncoming, int messageId) {
        return !hasIncoming && messageId > 0;
    }

    public static int countFlags(int flags, boolean chosen) {
        return withFlag(flags, FLAG_CHOSEN, chosen);
    }

    public static int reactionsFlags(int flags, boolean hasRecentReactions, boolean hasTopReactors) {
        final int withRecent = withFlag(flags, FLAG_RECENT_REACTIONS, hasRecentReactions);
        return withFlag(withRecent, FLAG_TOP_REACTORS, hasTopReactors);
    }

    private static int withFlag(int flags, int flag, boolean set) {
        return set ? flags | flag : flags & ~flag;
    }
}
