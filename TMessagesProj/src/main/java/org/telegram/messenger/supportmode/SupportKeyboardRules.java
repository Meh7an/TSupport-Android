package org.telegram.messenger.supportmode;

public final class SupportKeyboardRules {

    private SupportKeyboardRules() {
    }

    public static boolean hidesOnSwitch(boolean hideSetting, boolean hardwareKeyboard) {
        return hideSetting && !hardwareKeyboard;
    }

    public static boolean keepsOnSwitch(boolean hides, boolean keyboardVisible) {
        return !hides && keyboardVisible;
    }

    public static boolean opensOnOpen(
        boolean plainChat,
        boolean kept,
        boolean skipped,
        boolean hides
    ) {
        if (!plainChat) {
            return false;
        }
        return kept || !skipped && !hides;
    }
}
