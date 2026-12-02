package org.telegram.messenger.supportmode;

public final class SupportInfoPaneRules {

    public static final int PANE_WIDTH_DP = 320;
    public static final int MIN_CHAT_WIDTH_DP = 380;

    private static boolean open;

    private SupportInfoPaneRules() {
    }

    public static boolean isOpen() {
        return open;
    }

    public static void toggle() {
        open = !open;
    }

    static void reset() {
        open = false;
    }

    public static boolean fits(float columnWidthDp) {
        return columnWidthDp >= PANE_WIDTH_DP + MIN_CHAT_WIDTH_DP;
    }

    public static boolean isWholePeer(boolean defaultMode, boolean thread, boolean secret, boolean self, boolean sideList) {
        return defaultMode && !thread && !secret && !self && !sideList;
    }

    public static boolean shows(boolean wholePeer, boolean fits) {
        return open && wholePeer && fits;
    }
}
