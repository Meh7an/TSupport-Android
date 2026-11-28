package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.lines;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.parse;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.templates;

import org.junit.Test;

public class SupportTemplatesExpansionTest {

    private static final int NOT_FOUND = -1;

    private final SupportTemplates templates = templates("tl_k.txt", parse(lines(
        "{QUESTION}",
        "Short",
        "{KEYS}",
        "ay",
        "{VALUE}",
        "short answer",
        "{QUESTION}",
        "Long",
        "{KEYS}",
        "pay",
        "{VALUE}",
        "long answer"
    )));

    private static SupportTextRange range(int start, int length) {
        return new SupportTextRange(start, length);
    }

    private static SupportTemplates.Expansion expansion(int start, int length, String value) {
        return new SupportTemplates.Expansion(range(start, length), value);
    }

    private static SupportTemplateContact contact(String value) {
        return SupportTemplateContact.parse(value);
    }

    @Test
    public void caretReplacesTheLongestKeyEndingThere() {
        assertEquals(
            expansion(7, 3, "long answer"),
            templates.expansion("please PAY", range(10, 0))
        );
        assertEquals(
            expansion(0, 3, "long answer"),
            templates.expansion("pay later", range(3, 0))
        );
        assertEquals(expansion(2, 2, "short answer"), templates.expansion("okay", range(4, 0)));
    }

    @Test
    public void caretOutsideAKeyMatchesNothing() {
        assertNull(templates.expansion("pay ", range(4, 0)));
        assertNull(templates.expansion("pay", range(2, 0)));
        assertNull(templates.expansion("", range(0, 0)));
    }

    @Test
    public void selectionReplacesItselfWhenItIsAKey() {
        assertEquals(expansion(2, 3, "long answer"), templates.expansion("a pay b", range(2, 3)));
        assertEquals(expansion(1, 3, "short answer"), templates.expansion("a ay b", range(1, 3)));
        assertNull(templates.expansion("a  pay  b", range(2, 5)));
        assertNull(templates.expansion("a pa b", range(2, 2)));
    }

    @Test
    public void positionsAreUtf16AndOutOfRangeIsNoMatch() {
        assertEquals(expansion(2, 3, "long answer"), templates.expansion("😀pay", range(5, 0)));
        assertNull(templates.expansion("pay", range(9, 0)));
        assertNull(templates.expansion("pay", range(NOT_FOUND, 0)));
    }

    @Test
    public void contactValue() {
        assertTrue(SupportTemplateContact.isContact("contact:+100 Sample Name\nHello"));
        assertFalse(SupportTemplateContact.isContact("Contact: the agent"));
        assertFalse(SupportTemplateContact.isContact("see contact:"));
    }

    @Test
    public void contactWithFirstNameOnlyAndNoComment() {
        final SupportTemplateContact result = contact("contact:+100 Sample");
        assertEquals("+100", result.phone);
        assertEquals("Sample", result.firstName);
        assertEquals("", result.lastName);
        assertEquals("", result.comment);
    }

    @Test
    public void contactLastNameJoinsTheRestWithSingleSpaces() {
        final SupportTemplateContact result = contact("contact:+100  Sample   Name  Two ");
        assertEquals("+100", result.phone);
        assertEquals("Sample", result.firstName);
        assertEquals("Name Two", result.lastName);
    }

    @Test
    public void contactCommentIsEverythingAfterTheFirstLineUntrimmed() {
        final SupportTemplateContact result =
            contact("contact:+100 Sample Name\nFirst line\n\n Second ");
        assertEquals("Name", result.lastName);
        assertEquals("First line\n\n Second ", result.comment);
    }

    @Test
    public void malformedContactIsNil() {
        assertNull(contact("contact:"));
        assertNull(contact("contact:+100"));
        assertNull(contact("contact:+100 \nSample Name"));
        assertNull(contact("contact:\n+100 Sample"));
        assertNull(contact("Contact:+100 Sample"));
        assertNull(contact("plain answer"));
    }

    @Test
    public void contactSplitsOnSpacesOnly() {
        assertNull(contact("contact:+100\tSample"));
    }

    @Test
    public void contactKeepsNonAsciiNamesAndComment() {
        final SupportTemplateContact result = contact("contact:+100 نمونه 😀\nسلام");
        assertEquals("نمونه", result.firstName);
        assertEquals("😀", result.lastName);
        assertEquals("سلام", result.comment);
    }

    @Test
    public void textToSendInsertsAtTheCaretAndReplacesASelection() {
        final SupportTemplateContact result = contact("contact:+100 Sample\nanswer");
        assertEquals("answer", result.textToSend("", range(0, 0), null));
        assertEquals("hi answer there", result.textToSend("hi  there", range(3, 0), null));
        assertEquals("hi answer", result.textToSend("hi bad", range(3, 3), null));
    }

    @Test
    public void textToSendReplacesAKeyAndUsesUtf16Positions() {
        final SupportTemplateContact result = contact("contact:+100 Sample\nanswer");
        assertEquals("😀 answer", result.textToSend("😀 pay", range(6, 0), range(3, 3)));
    }

    @Test
    public void textToSendWithoutACommentIsWhatTheComposerKeeps() {
        final SupportTemplateContact result = contact("contact:+100 Sample");
        assertEquals("", result.textToSend("pay", range(3, 0), range(0, 3)));
        assertEquals("kept", result.textToSend("kept", range(4, 0), null));
    }

    @Test
    public void textToSendIgnoresAnOutOfRangeSelection() {
        final SupportTemplateContact result = contact("contact:+100 Sample\nanswer");
        assertEquals("kept", result.textToSend("kept", range(NOT_FOUND, 0), null));
        assertEquals("kept", result.textToSend("kept", range(9, 0), null));
    }
}
