package org.telegram.messenger.supportmode;

public final class SupportListWidthRules {

    public static final float MIN_WIDTH_DP = 260;
    public static final float MAX_WIDTH_DP = 540;
    public static final float MIN_CHAT_WIDTH_DP = 380;

    private SupportListWidthRules() {
    }

    public static float maxWidth(float availableDp) {
        return Math.min(MAX_WIDTH_DP, availableDp - MIN_CHAT_WIDTH_DP);
    }

    public static boolean isResizable(float availableDp) {
        return maxWidth(availableDp) >= MIN_WIDTH_DP;
    }

    public static float clamp(float widthDp, float availableDp) {
        return (float) Math.floor(Math.min(Math.max(widthDp, MIN_WIDTH_DP), maxWidth(availableDp)));
    }
}
