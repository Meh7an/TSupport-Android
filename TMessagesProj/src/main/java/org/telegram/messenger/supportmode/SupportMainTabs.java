package org.telegram.messenger.supportmode;

public final class SupportMainTabs {

    public static final int TAB_CHATS = 0;
    public static final int TAB_NEWS = 1;
    public static final int TAB_CONTACTS = 2;
    public static final int TAB_SETTINGS = 3;
    public static final int TAB_CALLS = 4;
    public static final int TAB_PROFILE = 5;

    public static final int NO_POSITION = -1;

    private static final int STOCK_PAGE_COUNT = 4;
    private static final int STOCK_CHATS = 0;
    private static final int STOCK_CALLS_OR_SETTINGS = 2;

    private static final int[] SUPPORT_STOCK_POSITIONS = {STOCK_CHATS, STOCK_CALLS_OR_SETTINGS};

    private SupportMainTabs() {
    }

    public static int pageCount(boolean support) {
        return support ? SUPPORT_STOCK_POSITIONS.length : STOCK_PAGE_COUNT;
    }

    public static int stockPosition(boolean support, int position) {
        if (!support) {
            return position;
        }
        if (position < 0 || position >= SUPPORT_STOCK_POSITIONS.length) {
            return NO_POSITION;
        }
        return SUPPORT_STOCK_POSITIONS[position];
    }

    public static int pagerPosition(boolean support, int stockPosition) {
        if (!support) {
            return stockPosition;
        }
        for (int position = 0; position < SUPPORT_STOCK_POSITIONS.length; position++) {
            if (SUPPORT_STOCK_POSITIONS[position] == stockPosition) {
                return position;
            }
        }
        return NO_POSITION;
    }

    public static boolean showsCallsPage(boolean support, boolean showCallsTab) {
        return showCallsTab && !support;
    }

    public static boolean showsTab(boolean support, boolean showNewsTab, boolean showCallsTab, int tab) {
        switch (tab) {
            case TAB_CHATS:
                return true;
            case TAB_NEWS:
                return showNewsTab && !support;
            case TAB_SETTINGS:
                return !showsCallsPage(support, showCallsTab);
            case TAB_CALLS:
                return showsCallsPage(support, showCallsTab);
            case TAB_CONTACTS:
                return !showNewsTab && !support;
            case TAB_PROFILE:
                return !support;
            default:
                return false;
        }
    }
}
