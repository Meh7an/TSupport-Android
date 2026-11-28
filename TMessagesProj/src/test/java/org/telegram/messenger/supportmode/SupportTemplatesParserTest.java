package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.lines;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.parse;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SupportTemplatesParserTest {

    @Test
    public void parsesBlocksWithUrlKeysAndMultilineValue() {
        final SupportTemplatesFile file = parse(lines(
            "{URL}",
            "https://example.com/tl_main.txt",
            "",
            "{QUESTION}",
            "How do I reset my password?",
            "{KEYS}",
            "reset",
            "  Pass Word",
            "{VALUE}",
            "",
            "Open Settings.",
            "",
            "Tap Reset.\r",
            "",
            "{QUESTION}",
            "Second one",
            "{VALUE}",
            "Answer"
        ));
        assertEquals("https://example.com/tl_main.txt", file.url);
        assertEquals(2, file.questions.size());
        final SupportTemplatesQuestion first = file.questions.get("howdoiresetmypassword");
        assertEquals("How do I reset my password?", first.question);
        assertEquals(Arrays.asList("reset", "Pass Word"), first.originalKeys);
        assertEquals(Arrays.asList("reset", "pass word"), first.normalizedKeys);
        assertEquals("Open Settings.\n\nTap Reset.", first.value);
        assertEquals("Answer", file.questions.get("secondone").value);
    }

    @Test
    public void ignoresLowercaseAndInlineTokensAndTextBeforeFirstToken() {
        final SupportTemplatesFile file = parse(lines(
            "preamble line",
            "{QUESTION}",
            "Q",
            "{VALUE}",
            "{value}",
            "text {VALUE}"
        ));
        assertEquals("{value}\ntext {VALUE}", file.questions.get("q").value);
    }

    @Test
    public void valueLinesKeepTrailingSpacesOnly() {
        final SupportTemplatesFile file = parse(
            "{QUESTION}\nQ\n{KEYS}\n h \n{VALUE}\n  Hola. \r\n\tsecond line  \n   \nthird \r\n"
                + "{QUESTION}\nR\n{VALUE}\nend \n"
        );
        assertEquals("Hola. \nsecond line  \n\nthird ", file.questions.get("q").value);
        assertEquals(Collections.singletonList("h"), file.questions.get("q").originalKeys);
        assertEquals("end ", file.questions.get("r").value);
    }

    @Test
    public void secondValueIsLost() {
        final SupportTemplatesFile file = parse("{QUESTION}\nQ\n{VALUE}\nfirst\n{VALUE}\nsecond\n");
        assertEquals(1, file.questions.size());
        assertEquals("first", file.questions.get("q").value);
    }

    @Test
    public void secondKeysSectionIsIgnored() {
        final SupportTemplatesFile file = parse("{QUESTION}\nQ\n{KEYS}\na\n{KEYS}\nb\n{VALUE}\nv");
        assertEquals(Collections.singletonList("a"), file.questions.get("q").originalKeys);
    }

    @Test
    public void secondKeysSectionIsAcceptedAfterAnEmptyFirst() {
        final SupportTemplatesFile file = parse("{QUESTION}\nQ\n{KEYS}\n\n{KEYS}\nb\n{VALUE}\nv");
        assertEquals(Collections.singletonList("b"), file.questions.get("q").originalKeys);
    }

    @Test
    public void blockWithoutValueMergesIntoTheNext() {
        final SupportTemplatesFile file =
            parse("{QUESTION}\nq1\n{KEYS}\nk\n{QUESTION}\nq2\n{VALUE}\nv");
        assertEquals(1, file.questions.size());
        assertEquals(Collections.singletonList("k"), file.questions.get("q1").originalKeys);
        assertEquals("v", file.questions.get("q1").value);
    }

    @Test
    public void questionWithoutValueAtTheEndIsKept() {
        final SupportTemplatesFile file = parse("{QUESTION}\nOnly a question");
        assertEquals("", file.questions.get("onlyaquestion").value);
    }

    @Test
    public void questionWithoutLettersOrDigitsIsDropped() {
        final SupportTemplatesFile file = parse("{QUESTION}\n?!\n{VALUE}\nv");
        assertTrue(file.questions.isEmpty());
        assertTrue(file.isEmpty());
    }

    @Test
    public void firstDuplicateQuestionWins() {
        final SupportTemplatesFile file =
            parse("{QUESTION}\nSame?\n{VALUE}\none\n{QUESTION}\nsame\n{VALUE}\ntwo");
        assertEquals("one", file.questions.get("same").value);
    }

    @Test
    public void unknownTokenEndsTheValueAndIgnoresWhatFollows() {
        final SupportTemplatesFile file =
            parse("{QUESTION}\nQ\n{VALUE}\nv\n{OTHER}\nignored\n{QUESTION}\nR\n{VALUE}\nw");
        assertEquals("v", file.questions.get("q").value);
        assertEquals("w", file.questions.get("r").value);
    }

    @Test
    public void firstUrlWinsForTheWholeFile() {
        final SupportTemplatesFile file = parse("{URL}\n\nfirst\nsecond\n{URL}\nthird");
        assertEquals("first", file.url);
    }

    @Test
    public void fileNames() {
        assertTrue(SupportTemplatesFile.isFileName("tl_main.txt"));
        assertTrue(SupportTemplatesFile.isFileName("TL_Main.TXT"));
        assertFalse(SupportTemplatesFile.isFileName("main.txt"));
        assertFalse(SupportTemplatesFile.isFileName("tl_main.txt.old"));
    }
}
