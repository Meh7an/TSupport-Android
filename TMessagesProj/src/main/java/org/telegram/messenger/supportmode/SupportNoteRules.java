package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SupportNoteRules {

    public static final int MAX_LENGTH = 16 * 1024;

    public enum Decision {
        CLOSE,
        CONFIRM_DELETE,
        TOO_LONG,
        SAVE
    }

    public interface Ranges<E> {
        int start(E entity);

        int end(E entity);

        String type(E entity);

        E withRange(E entity, int start, int end);
    }

    public static final class Trimmed<E> {
        public final String text;
        public final List<E> entities;

        Trimmed(String text, List<E> entities) {
            this.text = text;
            this.entities = entities;
        }
    }

    private SupportNoteRules() {
    }

    public static boolean isWhitespace(char unit) {
        if (unit >= 0x09 && unit <= 0x0D || unit == 0x85) {
            return true;
        }
        final int type = Character.getType(unit);
        return type == Character.SPACE_SEPARATOR
            || type == Character.LINE_SEPARATOR
            || type == Character.PARAGRAPH_SEPARATOR;
    }

    public static <E> Trimmed<E> trim(String text, List<E> entities, Ranges<E> ranges) {
        int start = 0;
        while (start < text.length() && isWhitespace(text.charAt(start))) {
            start++;
        }
        int end = text.length();
        while (end > start && isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        final List<E> kept = new ArrayList<>();
        for (E entity : entities) {
            final int lower = Math.max(ranges.start(entity), start) - start;
            final int upper = Math.min(ranges.end(entity), end) - start;
            if (lower < upper) {
                kept.add(ranges.withRange(entity, lower, upper));
            }
        }
        return new Trimmed<>(text.substring(start, end), kept);
    }

    public static <E> void sort(List<E> entities, Ranges<E> ranges) {
        Collections.sort(entities, (lhs, rhs) -> {
            final int start = Integer.compare(ranges.start(lhs), ranges.start(rhs));
            if (start != 0) {
                return start;
            }
            final int end = Integer.compare(ranges.end(lhs), ranges.end(rhs));
            if (end != 0) {
                return end;
            }
            return ranges.type(lhs).compareTo(ranges.type(rhs));
        });
    }

    public static Decision decide(boolean unchanged, String text) {
        if (unchanged) {
            return Decision.CLOSE;
        }
        if (text.isEmpty()) {
            return Decision.CONFIRM_DELETE;
        }
        if (text.length() > MAX_LENGTH) {
            return Decision.TOO_LONG;
        }
        return Decision.SAVE;
    }

    public static boolean showsTitleWarning(
        boolean hasNote,
        boolean cloudUser,
        boolean self,
        boolean scheduled
    ) {
        return hasNote && cloudUser && !self && !scheduled;
    }
}
