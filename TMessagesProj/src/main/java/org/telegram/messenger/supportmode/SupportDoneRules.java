package org.telegram.messenger.supportmode;

public final class SupportDoneRules {

    public static final long TAP_LIMIT_MS = 350;
    public static final long SWITCH_GUARD_MS = 500;

    public enum Result {
        SWITCH,
        NO_UNREAD_CHAT_LEFT,
        STAY
    }

    private SupportDoneRules() {
    }

    public static boolean shows(
        boolean unread,
        boolean plainChat,
        boolean hasText,
        boolean recording,
        boolean hasMediaDraft,
        boolean forwarding,
        boolean editing
    ) {
        return unread
            && plainChat
            && !hasText
            && !recording
            && !hasMediaDraft
            && !forwarding
            && !editing;
    }

    public static Result result(boolean switches, boolean hasTarget) {
        if (hasTarget) {
            return Result.SWITCH;
        }
        return switches ? Result.NO_UNREAD_CHAT_LEFT : Result.STAY;
    }

    public static boolean isGuarded(long now, long guardedUntil) {
        return now < guardedUntil;
    }

    public static boolean offersSendWithoutSwitching(boolean switches, boolean hasMediaPreview) {
        return switches && !hasMediaPreview;
    }
}
