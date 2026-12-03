package org.telegram.messenger.supportmode;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.UserConfig;

public final class SupportListWidth {

    private static final String KEY = "supportChatListColumnWidth";
    private static final float UNSET = -1;

    private static volatile float widthDp = UNSET;
    private static volatile boolean loaded;

    private SupportListWidth() {
    }

    public static int leftSize(int fullWidth, int insetLeft, int insetRight, int standard) {
        final float availableDp = availableDp(fullWidth, insetLeft, insetRight);
        if (!applies(availableDp)) {
            return standard;
        }
        final float savedDp = savedDp();
        final float wantedDp = savedDp != UNSET ? savedDp : (standard - insetLeft) / AndroidUtilities.density;
        return insetLeft + AndroidUtilities.dp(SupportListWidthRules.clamp(wantedDp, availableDp));
    }

    public static boolean isResizable(int fullWidth, int insetLeft, int insetRight) {
        return applies(availableDp(fullWidth, insetLeft, insetRight));
    }

    public static void drag(int leftWidth, int fullWidth, int insetLeft, int insetRight) {
        final float draggedDp = (leftWidth - insetLeft) / AndroidUtilities.density;
        widthDp = SupportListWidthRules.clamp(draggedDp, availableDp(fullWidth, insetLeft, insetRight));
        loaded = true;
    }

    public static void save() {
        final float savedDp = widthDp;
        if (savedDp != UNSET) {
            MessagesController.getGlobalMainSettings().edit().putFloat(KEY, savedDp).apply();
        }
    }

    private static boolean applies(float availableDp) {
        return SupportController.getInstance(UserConfig.selectedAccount).isActive()
            && SupportListWidthRules.isResizable(availableDp);
    }

    private static float availableDp(int fullWidth, int insetLeft, int insetRight) {
        return (fullWidth - insetLeft - insetRight) / AndroidUtilities.density;
    }

    private static float savedDp() {
        if (!loaded) {
            widthDp = MessagesController.getGlobalMainSettings().getFloat(KEY, UNSET);
            loaded = true;
        }
        return widthDp;
    }
}
