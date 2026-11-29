package org.telegram.messenger.supportmode;

import java.util.Locale;

public final class SupportAbuseBotRules {

    public static final String USERNAME = "AbuseBot";

    private static final int LIGHT_TOP = 0xFF4A4A4C;
    private static final int LIGHT_BOTTOM = 0xFF000000;
    private static final int LIGHT_ICON = 0xFFFFFFFF;
    private static final int DARK_TOP = 0xFFFFFFFF;
    private static final int DARK_BOTTOM = 0xFFC7C7CC;
    private static final int DARK_ICON = 0xFF000000;

    private SupportAbuseBotRules() {
    }

    public static boolean isAbuseBot(boolean bot, boolean hasPhoto, String username) {
        return bot && !hasPhoto && username != null
            && username.toLowerCase(Locale.ROOT).equals(USERNAME.toLowerCase(Locale.ROOT));
    }

    public static int topColor(boolean dark) {
        return dark ? DARK_TOP : LIGHT_TOP;
    }

    public static int bottomColor(boolean dark) {
        return dark ? DARK_BOTTOM : LIGHT_BOTTOM;
    }

    public static int iconColor(boolean dark) {
        return dark ? DARK_ICON : LIGHT_ICON;
    }
}
