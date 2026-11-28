package org.telegram.messenger.supportmode;

public final class SupportFocusSkip {

    public static final long VALID_MS = 2000;

    private boolean stored;
    private long dialogId;
    private long until;

    public void skip(long dialogId, long now) {
        this.stored = true;
        this.dialogId = dialogId;
        this.until = now + VALID_MS;
    }

    public boolean take(long dialogId, long now) {
        if (!stored || this.dialogId != dialogId) {
            return false;
        }
        stored = false;
        return now < until;
    }

    public void clear() {
        stored = false;
    }
}
