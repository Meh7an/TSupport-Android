package org.telegram.messenger.supportmode;

public final class SupportTemplatesSlashQuery {

    private static final char SLASH = '/';

    public final SupportTextRange range;
    public final String query;

    public SupportTemplatesSlashQuery(SupportTextRange range, String query) {
        this.range = range;
        this.query = query;
    }

    public static SupportTemplatesSlashQuery find(String text, int caret) {
        if (caret < 0 || caret > text.length()) {
            return null;
        }
        for (int index = caret - 1; index >= 0; index--) {
            final char unit = text.charAt(index);
            if (SupportTemplatesText.isSpaceUnit(unit)) {
                return null;
            }
            if (unit != SLASH) {
                continue;
            }
            if (index > 0 && !opensQuery(text.charAt(index - 1))) {
                return null;
            }
            return new SupportTemplatesSlashQuery(
                new SupportTextRange(index, caret - index),
                text.substring(index + 1, caret)
            );
        }
        return null;
    }

    private static boolean opensQuery(char previous) {
        return SupportTemplatesText.isSpaceUnit(previous) || previous == '.' || previous == ',';
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportTemplatesSlashQuery)) {
            return false;
        }
        final SupportTemplatesSlashQuery slash = (SupportTemplatesSlashQuery) other;
        return range.equals(slash.range) && query.equals(slash.query);
    }

    @Override
    public int hashCode() {
        return 31 * range.hashCode() + query.hashCode();
    }

    @Override
    public String toString() {
        return "SupportTemplatesSlashQuery(" + range + ", " + query + ")";
    }
}
