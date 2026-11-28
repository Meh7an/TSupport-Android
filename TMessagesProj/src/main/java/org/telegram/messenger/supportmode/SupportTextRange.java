package org.telegram.messenger.supportmode;

public final class SupportTextRange {

    public final int start;
    public final int length;

    public SupportTextRange(int start, int length) {
        this.start = start;
        this.length = length;
    }

    public int end() {
        return start + length;
    }

    public boolean fitsIn(CharSequence text) {
        return start >= 0 && length >= 0 && (long) start + length <= text.length();
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportTextRange)) {
            return false;
        }
        final SupportTextRange range = (SupportTextRange) other;
        return start == range.start && length == range.length;
    }

    @Override
    public int hashCode() {
        return 31 * start + length;
    }

    @Override
    public String toString() {
        return "SupportTextRange(" + start + ", " + length + ")";
    }
}
