package org.telegram.messenger.supportmode;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class SupportTemplatesText {

    private static final char HASH = '#';
    private static final char NUL = 0x0000;
    private static final char TAB = 0x0009;
    private static final char CARRIAGE_RETURN = 0x000D;
    private static final char NEXT_LINE = 0x0085;
    private static final char NO_BREAK_SPACE = 0x00A0;
    private static final char CYRILLIC_IO = 0x0451;
    private static final char CYRILLIC_IE = 0x0435;
    private static final char ARABIC_HIGH_HAMZA = 0x0674;
    private static final char ARABIC_SHADDA_LIGATURE_FIRST = 0xFC5E;
    private static final char ARABIC_SHADDA_LIGATURE_LAST = 0xFC63;
    private static final String PUNCTUATION_SEPARATORS = " !\"'()+,-.:;<>@[]_{}";

    private SupportTemplatesText() {
    }

    public static boolean isSpaceUnit(char unit) {
        if ((unit >= TAB && unit <= CARRIAGE_RETURN) || unit == ' ' || unit == NEXT_LINE
            || unit == NO_BREAK_SPACE) {
            return true;
        }
        if (unit < 0x100) {
            return false;
        }
        final int type = Character.getType(unit);
        return type == Character.SPACE_SEPARATOR
            || type == Character.LINE_SEPARATOR
            || type == Character.PARAGRAPH_SEPARATOR;
    }

    public static String trimmed(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && isSpaceUnit(text.charAt(start))) {
            start++;
        }
        while (end > start && isSpaceUnit(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    public static String lowercased(String text) {
        final StringBuilder result = new StringBuilder(text.length());
        int index = 0;
        while (index < text.length()) {
            final int point = text.codePointAt(index);
            final int count = Character.charCount(point);
            if (point < 0x80) {
                result.append((char) Character.toLowerCase(point));
            } else {
                result.append(text.substring(index, index + count).toLowerCase(Locale.ROOT));
            }
            index += count;
        }
        return result.toString();
    }

    public static String normalizedQuestion(String question) {
        final StringBuilder result = new StringBuilder(question.length());
        for (int i = 0; i < question.length(); i++) {
            final char unit = question.charAt(i);
            if (isLetterOrNumber(unit)) {
                result.append(lowercasedUnit(unit));
            }
        }
        return result.toString();
    }

    public static String normalizedKey(String key) {
        return removingAccents(lowercased(trimmed(key)));
    }

    public static String removingAccents(String text) {
        final StringBuilder result = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            final char unit = text.charAt(i);
            if (unit < 0x80) {
                result.append(unit);
            } else if (isDroppedUnit(unit)) {
                continue;
            } else if (unit == CYRILLIC_IO) {
                result.append(CYRILLIC_IE);
            } else if (isFoldableUnit(unit)) {
                result.append(folded(unit));
            } else {
                result.append(unit);
            }
        }
        return result.toString();
    }

    public static List<String> searchWords(String text) {
        final String clean = removingAccents(lowercased(trimmed(text)));
        final List<String> result = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= clean.length(); i++) {
            if (i == clean.length() || isWordSeparator(clean.charAt(i))) {
                addWord(result, clean.substring(start, i));
                start = i + 1;
            }
        }
        return result;
    }

    private static void addWord(List<String> words, String part) {
        final String word = trimmed(part);
        int start = 0;
        while (start < word.length() && isLeadingPunctuation(word.charAt(start))) {
            start++;
        }
        if (start < word.length()) {
            words.add(word.substring(start));
        }
    }

    private static boolean isWordSeparator(char unit) {
        return unit == NUL
            || (unit >= TAB && unit <= CARRIAGE_RETURN)
            || PUNCTUATION_SEPARATORS.indexOf(unit) >= 0;
    }

    private static boolean isLetterOrNumber(char unit) {
        switch (Character.getType(unit)) {
            case Character.UPPERCASE_LETTER:
            case Character.LOWERCASE_LETTER:
            case Character.TITLECASE_LETTER:
            case Character.MODIFIER_LETTER:
            case Character.OTHER_LETTER:
            case Character.DECIMAL_DIGIT_NUMBER:
            case Character.LETTER_NUMBER:
            case Character.OTHER_NUMBER:
                return true;
            default:
                return false;
        }
    }

    private static boolean isLeadingPunctuation(char unit) {
        if (unit == HASH) {
            return false;
        }
        switch (Character.getType(unit)) {
            case Character.CONNECTOR_PUNCTUATION:
            case Character.DASH_PUNCTUATION:
            case Character.START_PUNCTUATION:
            case Character.END_PUNCTUATION:
            case Character.INITIAL_QUOTE_PUNCTUATION:
            case Character.FINAL_QUOTE_PUNCTUATION:
            case Character.OTHER_PUNCTUATION:
                return true;
            default:
                return false;
        }
    }

    private static char lowercasedUnit(char unit) {
        final String lowered = String.valueOf(unit).toLowerCase(Locale.ROOT);
        return lowered.length() == 1 ? lowered.charAt(0) : unit;
    }

    private static boolean isDroppedUnit(char unit) {
        return unit == ARABIC_HIGH_HAMZA
            || (unit >= ARABIC_SHADDA_LIGATURE_FIRST && unit <= ARABIC_SHADDA_LIGATURE_LAST)
            || Character.getType(unit) == Character.NON_SPACING_MARK;
    }

    private static boolean isFoldableUnit(char unit) {
        return (unit >= 0x00C0 && unit <= 0x024F)
            || (unit >= 0x1E00 && unit <= 0x1EFF)
            || isWidthUnit(unit);
    }

    private static boolean isWidthUnit(char unit) {
        return unit >= 0xFF00 && unit <= 0xFFEF;
    }

    private static String folded(char unit) {
        final String text = String.valueOf(unit);
        if (isWidthUnit(unit)) {
            final String compatible = Normalizer.normalize(text, Normalizer.Form.NFKD);
            return compatible.length() == 1 ? compatible : text;
        }
        final String decomposed = Normalizer.normalize(text, Normalizer.Form.NFD);
        final StringBuilder result = new StringBuilder(decomposed.length());
        for (int i = 0; i < decomposed.length(); i++) {
            final char part = decomposed.charAt(i);
            if (Character.getType(part) != Character.NON_SPACING_MARK) {
                result.append(part);
            }
        }
        return result.toString();
    }
}
