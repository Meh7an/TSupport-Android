package org.telegram.messenger.supportmode;

public final class SupportSwipeRules {

    private SupportSwipeRules() {
    }

    public static boolean isDownward(SupportSettings.SwitchBehavior behavior) {
        return behavior != SupportSettings.SwitchBehavior.PREVIOUS;
    }

    public static boolean appliesToChat(
        boolean swipeSetting,
        boolean plainChat,
        boolean broadcast,
        boolean forum
    ) {
        return swipeSetting && plainChat && !broadcast && !forum;
    }

    public static boolean allowsWithComposer(
        boolean hasText,
        boolean recording,
        boolean hasMediaDraft
    ) {
        return !hasText && !recording && !hasMediaDraft;
    }
}
