package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;

public class SupportTemplatesNormalizationTest {

    private static final char COMBINING_ACUTE = 0x0301;

    @Test
    public void questionKeepsLowercaseLettersAndDigitsWithAccents() {
        assertEquals(
            "caféёлка42",
            SupportTemplatesText.normalizedQuestion("Café: Ёлка 42?")
        );
    }

    @Test
    public void keyIsTrimmedLoweredAndLosesAccents() {
        assertEquals("cafe creme", SupportTemplatesText.normalizedKey("  Café Crème "));
        assertEquals("елка", SupportTemplatesText.normalizedKey("Ёлка"));
        assertEquals("йод", SupportTemplatesText.normalizedKey("Йод"));
        assertEquals("abc1", SupportTemplatesText.normalizedKey("ＡＢＣ１"));
        assertEquals("e", SupportTemplatesText.normalizedKey("e" + COMBINING_ACUTE));
    }

    @Test
    public void searchWordsSplitOnTDesktopSeparators() {
        assertEquals(
            Arrays.asList("hello", "world", "a", "b", "c", "x", "what?", "#tag"),
            SupportTemplatesText.searchWords("  Hello, world! a_b-c @x what? #tag ")
        );
    }

    @Test
    public void searchWordsDropLeadingPunctuationButKeepHashtags() {
        assertEquals(
            Arrays.asList("como", "estas?", "hola", "oui»", "ja“", "so”", "it’", "#tag"),
            SupportTemplatesText.searchWords(
                "¿Cómo estás? ¡Hola! «oui» „ja“ “so” ‘it’ #tag ¿ ?"
            )
        );
    }
}
