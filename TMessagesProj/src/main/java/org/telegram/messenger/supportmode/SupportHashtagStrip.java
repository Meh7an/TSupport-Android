package org.telegram.messenger.supportmode;

import java.util.ArrayList;

public final class SupportHashtagStrip {

    public static final int NONE = -1;

    private static final char HASH = '#';
    private static final char LINE_FEED = '\n';
    private static final char TAB = 0x0009;
    private static final char CARRIAGE_RETURN = 0x000D;
    private static final int LOWERCASE_BIT = 0x20;

    public interface Ranges<E> {
        int start(E entity);

        int end(E entity);

        E shortened(E entity, int end);
    }

    public static final class Stripped<E> {
        public final CharSequence text;
        public final ArrayList<E> entities;

        Stripped(CharSequence text, ArrayList<E> entities) {
            this.text = text;
            this.entities = entities;
        }
    }

    private SupportHashtagStrip() {
    }

    public static int stripLength(CharSequence text) {
        int start = text.length();
        while (start > 0 && isTagTailUnit(text.charAt(start - 1))) {
            start--;
        }
        for (int index = start; index < text.length(); index++) {
            if (isTsfTag(text, index)) {
                return index > 0 && text.charAt(index - 1) == LINE_FEED ? index - 1 : index;
            }
        }
        return NONE;
    }

    public static <E> Stripped<E> strip(
        CharSequence text,
        ArrayList<E> entities,
        Ranges<E> ranges
    ) {
        final int length = stripLength(text);
        if (length == NONE) {
            return new Stripped<>(text, entities);
        }
        if (length == 0) {
            return new Stripped<>("", new ArrayList<>());
        }
        final ArrayList<E> kept = new ArrayList<>();
        if (entities != null) {
            for (E entity : entities) {
                if (ranges.start(entity) >= length) {
                    continue;
                }
                if (ranges.end(entity) > length) {
                    final E shortened = ranges.shortened(entity, length);
                    if (shortened != null) {
                        kept.add(shortened);
                    }
                } else {
                    kept.add(entity);
                }
            }
        }
        return new Stripped<>(text.subSequence(0, length), kept);
    }

    private static boolean isTagTailUnit(char unit) {
        return (unit >= TAB && unit <= CARRIAGE_RETURN)
            || unit == ' '
            || unit == HASH
            || unit == '-'
            || unit == '_'
            || (unit >= '0' && unit <= '9')
            || (unit >= 'A' && unit <= 'Z')
            || (unit >= 'a' && unit <= 'z');
    }

    private static boolean isTsfTag(CharSequence text, int index) {
        if (index + 4 > text.length() || text.charAt(index) != HASH) {
            return false;
        }
        return (text.charAt(index + 1) | LOWERCASE_BIT) == 't'
            && (text.charAt(index + 2) | LOWERCASE_BIT) == 's'
            && (text.charAt(index + 3) | LOWERCASE_BIT) == 'f';
    }
}
