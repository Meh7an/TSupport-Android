package org.telegram.messenger.supportmode;

public final class SupportDraftRules {

    public static final long MAIN_THREAD = 0;

    public enum Source {
        UPDATE,
        CHAT_LIST,
        RESET
    }

    public enum Received {
        STORE,
        ROUTE,
        DROP
    }

    private SupportDraftRules() {
    }

    public static boolean keepsLocal(boolean support, long threadId) {
        return support && threadId == MAIN_THREAD;
    }

    public static Received received(boolean support, long threadId, Source source) {
        if (!keepsLocal(support, threadId)) {
            return Received.STORE;
        }
        return source == Source.RESET ? Received.DROP : Received.ROUTE;
    }
}
