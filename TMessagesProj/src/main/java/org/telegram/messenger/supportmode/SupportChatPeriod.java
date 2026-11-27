package org.telegram.messenger.supportmode;

public final class SupportChatPeriod {

    public static final int DAY = 24 * 60 * 60;
    public static final int WEEK = 7 * DAY;
    public static final int MONTH = 30 * DAY;
    public static final int YEAR = 365 * DAY;
    public static final int[] PERIODS = {
        DAY,
        WEEK,
        MONTH,
        YEAR,
        SupportSettings.ALL_CHATS_LOAD_PERIOD
    };

    public static final int NO_HOLE = -1;
    public static final int TOP_HOLE = Integer.MAX_VALUE;

    public enum Confirmation {
        NONE,
        MONTH,
        YEAR,
        ALL
    }

    public enum Kind {
        ALL_LOADED,
        LOADING,
        HELD
    }

    private SupportChatPeriod() {
    }

    public static int holeTimestamp(long offsetId, long offsetDate, boolean serverEndReached) {
        if (serverEndReached || offsetId == Integer.MAX_VALUE) {
            return NO_HOLE;
        }
        if (offsetId <= 0 || offsetDate <= 0) {
            return TOP_HOLE;
        }
        return (int) Math.min(offsetDate, TOP_HOLE - 1);
    }

    public static int initialTill(int now, int period) {
        if (period == SupportSettings.ALL_CHATS_LOAD_PERIOD) {
            return 0;
        }
        return (int) Math.max((long) now - period, 0);
    }

    public static boolean isHeld(int holeTimestamp, int till) {
        return holeTimestamp != NO_HOLE && till > 0 && holeTimestamp <= till;
    }

    public static boolean needsLoad(int holeTimestamp, int till) {
        return holeTimestamp != NO_HOLE && !isHeld(holeTimestamp, till);
    }

    public static int tillAfterLoadMore(int till, int holeTimestamp, int period) {
        return (int) Math.max(Math.min(till, (long) holeTimestamp - period), 0);
    }

    public static State state(int till, int... holeTimestamps) {
        int newest = NO_HOLE;
        for (final int hole : holeTimestamps) {
            if (hole == NO_HOLE) {
                continue;
            }
            if (!isHeld(hole, till)) {
                return State.LOADING;
            }
            newest = Math.max(newest, hole);
        }
        return newest == NO_HOLE ? State.ALL_LOADED : State.held(newest);
    }

    public static Confirmation confirmation(int period) {
        if (period == SupportSettings.ALL_CHATS_LOAD_PERIOD) {
            return Confirmation.ALL;
        }
        if (period >= YEAR) {
            return Confirmation.YEAR;
        }
        if (period >= MONTH) {
            return Confirmation.MONTH;
        }
        return Confirmation.NONE;
    }

    public static final class State {

        public static final State ALL_LOADED = new State(Kind.ALL_LOADED, NO_HOLE);
        public static final State LOADING = new State(Kind.LOADING, NO_HOLE);

        public final Kind kind;
        public final int holeTimestamp;

        private State(Kind kind, int holeTimestamp) {
            this.kind = kind;
            this.holeTimestamp = holeTimestamp;
        }

        public static State held(int holeTimestamp) {
            return new State(Kind.HELD, holeTimestamp);
        }

        public boolean isHeld() {
            return kind == Kind.HELD;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof State)) {
                return false;
            }
            final State state = (State) other;
            return kind == state.kind && holeTimestamp == state.holeTimestamp;
        }

        @Override
        public int hashCode() {
            return 31 * kind.hashCode() + holeTimestamp;
        }

        @Override
        public String toString() {
            return "State{kind=" + kind + ", holeTimestamp=" + holeTimestamp + "}";
        }
    }
}
