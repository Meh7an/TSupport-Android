package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SupportTypedTextTest {

    private static final int ARABIC_SHEEN = 0x0634;
    private static final int ZERO_WIDTH_NON_JOINER = 0x200C;
    private static final int COMBINING_ACCENT_FLAG = 0x80000000;

    private static String text(int codePoint) {
        return new String(Character.toChars(codePoint));
    }

    @Test
    public void typedCharactersCount() {
        assertEquals("a", SupportTypedText.of('a', 0, false));
        assertEquals("A", SupportTypedText.of('A', SupportKeyCombo.SHIFT, false));
        assertEquals("7", SupportTypedText.of('7', 0, false));
        assertEquals("@", SupportTypedText.of('@', SupportKeyCombo.SHIFT, false));
        assertEquals(text(ARABIC_SHEEN), SupportTypedText.of(ARABIC_SHEEN, 0, false));
    }

    @Test
    public void shortcutModifiersAndControlKeysDoNotType() {
        assertNull(SupportTypedText.of('k', SupportKeyCombo.META, false));
        assertNull(SupportTypedText.of('x', SupportKeyCombo.CONTROL | SupportKeyCombo.SHIFT, true));
        assertNull(SupportTypedText.of('j', SupportKeyCombo.ALT, true));
        assertNull(SupportTypedText.of(0, 0, true));
        assertNull(SupportTypedText.of(COMBINING_ACCENT_FLAG | '`', 0, true));
        for (int value : new int[] {0x08, 0x09, 0x0A, 0x0D, 0x1B, 0x7F, 0xF700, 0xF704, 0x2028, 0x2029}) {
            assertNull(Integer.toHexString(value), SupportTypedText.of(value, 0, true));
        }
    }

    @Test
    public void spacesAndFormatCharactersOnlyContinueText() {
        assertNull(SupportTypedText.of(' ', 0, false));
        assertNull(SupportTypedText.of(ZERO_WIDTH_NON_JOINER, SupportKeyCombo.SHIFT, false));
        assertEquals(" ", SupportTypedText.of(' ', 0, true));
        assertEquals(
            text(ZERO_WIDTH_NON_JOINER),
            SupportTypedText.of(ZERO_WIDTH_NON_JOINER, SupportKeyCombo.SHIFT, true)
        );
    }
}
