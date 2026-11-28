package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SupportTemplateContactChoiceTest {

    private static final String CONTACT = "contact:+100 Sample Name Two\nThanks";

    private static SupportTextRange range(int start, int length) {
        return new SupportTextRange(start, length);
    }

    @Test
    public void aMalformedTemplateIsReportedBeforeEditing() {
        final SupportTemplateContactChoice choice = SupportTemplateContactChoice.of(
            "contact:+100", true, "", range(0, 0), null
        );
        assertEquals(SupportTemplateContactChoice.Result.MALFORMED, choice.result);
        assertNull(choice.contact);
        assertEquals(
            SupportTemplateContactChoice.Result.MALFORMED,
            SupportTemplateContactChoice.of("contact:\n+100 Sample", false, "", range(0, 0), null)
                .result
        );
    }

    @Test
    public void editingAMessageBlocksAValidTemplate() {
        assertEquals(
            SupportTemplateContactChoice.Result.EDITING,
            SupportTemplateContactChoice.of(CONTACT, true, "", range(0, 0), null).result
        );
    }

    @Test
    public void theSheetGetsTheContactAndTheSlashReplacedText() {
        final SupportTemplateContactChoice choice = SupportTemplateContactChoice.of(
            CONTACT, false, "Hi /card", range(8, 0), range(3, 5)
        );
        assertEquals(SupportTemplateContactChoice.Result.CONFIRM, choice.result);
        assertEquals("Hi Thanks", choice.text);
        assertEquals("+100", choice.contact.phone);
        assertEquals("Sample", choice.contact.firstName);
        assertEquals("Name Two", choice.contact.lastName);
        assertEquals("Thanks", choice.contact.comment);
    }

    @Test
    public void withoutARangeTheCommentGoesAtTheSelection() {
        assertEquals(
            "a Thanks b",
            SupportTemplateContactChoice.of(CONTACT, false, "a  b", range(2, 0), null).text
        );
        assertEquals(
            "a Thanks",
            SupportTemplateContactChoice.of(CONTACT, false, "a xyz", range(2, 3), null).text
        );
    }

    @Test
    public void noCommentAndNoOtherTextLeavesNoTextBubble() {
        assertEquals(
            "",
            SupportTemplateContactChoice.of(
                "contact:+100 Sample", false, "/card", range(5, 0), range(0, 5)
            ).text
        );
    }

    @Test
    public void theSelectionRangeTakesEitherDirection() {
        assertEquals(range(2, 3), SupportTemplateContactChoice.selection(5, 2));
        assertEquals(range(4, 0), SupportTemplateContactChoice.selection(4, 4));
        assertEquals(
            "kept",
            SupportTemplateContactChoice.of(
                CONTACT, false, " kept ", SupportTemplateContactChoice.selection(-1, -1), null
            ).text
        );
    }

    @Test
    public void paidMessagesCountTheTextPartsAndTheContact() {
        assertEquals(1, SupportTemplateContactChoice.paidMessageCount(0, 4096));
        assertEquals(2, SupportTemplateContactChoice.paidMessageCount(1, 4096));
        assertEquals(2, SupportTemplateContactChoice.paidMessageCount(4096, 4096));
        assertEquals(3, SupportTemplateContactChoice.paidMessageCount(4097, 4096));
    }
}
