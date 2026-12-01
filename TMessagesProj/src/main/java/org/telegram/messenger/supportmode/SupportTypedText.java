package org.telegram.messenger.supportmode;

public final class SupportTypedText {

    private static final int HOLDING_MODIFIERS =
        SupportKeyCombo.CONTROL | SupportKeyCombo.ALT | SupportKeyCombo.META;

    private SupportTypedText() {
    }

    public static String of(int unicodeChar, int modifiers, boolean appending) {
        if ((modifiers & HOLDING_MODIFIERS) != 0 || !Character.isValidCodePoint(unicodeChar)) {
            return null;
        }
        switch (Character.getType(unicodeChar)) {
            case Character.CONTROL:
            case Character.PRIVATE_USE:
            case Character.LINE_SEPARATOR:
            case Character.PARAGRAPH_SEPARATOR:
            case Character.SURROGATE:
            case Character.UNASSIGNED:
                return null;
            case Character.FORMAT:
            case Character.SPACE_SEPARATOR:
                if (!appending) {
                    return null;
                }
                break;
            default:
                break;
        }
        return new String(Character.toChars(unicodeChar));
    }
}
