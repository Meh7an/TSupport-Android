package org.telegram.messenger.supportmode;

import java.util.List;

public final class SupportKeyLabel {

    private static final String SEPARATOR = "+";
    private static final String LIST_SEPARATOR = ", ";
    private static final String UP_ARROW = new String(Character.toChars(0x2191));
    private static final String DOWN_ARROW = new String(Character.toChars(0x2193));
    private static final String LEFT_ARROW = new String(Character.toChars(0x2190));
    private static final String RIGHT_ARROW = new String(Character.toChars(0x2192));

    private SupportKeyLabel() {
    }

    public static String of(SupportKeyCombo combo, String escape, String space) {
        final StringBuilder out = new StringBuilder();
        appendModifier(out, combo, SupportKeyCombo.CONTROL, "Ctrl");
        appendModifier(out, combo, SupportKeyCombo.ALT, "Alt");
        appendModifier(out, combo, SupportKeyCombo.SHIFT, "Shift");
        appendModifier(out, combo, SupportKeyCombo.META, "Meta");
        return out.append(keyName(combo.key, escape, space)).toString();
    }

    public static String of(List<SupportKeyCombo> combos, String escape, String space) {
        final StringBuilder out = new StringBuilder();
        for (SupportKeyCombo combo : combos) {
            if (out.length() > 0) {
                out.append(LIST_SEPARATOR);
            }
            out.append(of(combo, escape, space));
        }
        return out.toString();
    }

    private static void appendModifier(StringBuilder out, SupportKeyCombo combo, int modifier, String name) {
        if ((combo.modifiers & modifier) != 0) {
            out.append(name).append(SEPARATOR);
        }
    }

    private static String keyName(String key, String escape, String space) {
        switch (key) {
            case SupportKeyCombo.RETURN:
                return "Enter";
            case SupportKeyCombo.TAB:
                return "Tab";
            case SupportKeyCombo.ESCAPE:
                return escape;
            case SupportKeyCombo.SPACE:
                return space;
            case SupportKeyCombo.UP:
                return UP_ARROW;
            case SupportKeyCombo.DOWN:
                return DOWN_ARROW;
            case SupportKeyCombo.LEFT:
                return LEFT_ARROW;
            case SupportKeyCombo.RIGHT:
                return RIGHT_ARROW;
            default:
                return key;
        }
    }
}
