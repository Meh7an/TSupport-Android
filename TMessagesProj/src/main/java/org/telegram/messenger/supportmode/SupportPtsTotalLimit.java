package org.telegram.messenger.supportmode;

public final class SupportPtsTotalLimit {

    public static final int NO_LIMIT = 0;
    public static final int DEFAULT_LIMIT = 10000;
    public static final int SUPPORT_LIMIT = 1000;

    private SupportPtsTotalLimit() {
    }

    public static int configured(Double value) {
        if (value == null || value.isNaN() || value.isInfinite()) {
            return DEFAULT_LIMIT;
        }
        if (value < 1.0) {
            return NO_LIMIT;
        }
        if (value >= Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        return (int) value.doubleValue();
    }

    public static int forSupport(int configured) {
        if (configured == NO_LIMIT) {
            return NO_LIMIT;
        }
        return Math.min(configured, SUPPORT_LIMIT);
    }
}
