package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.lines;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.parse;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.questions;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.templates;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SupportTemplatesInputTest {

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
        "long answer",
        "{QUESTION}",
        "Agent",
        "{KEYS}",
        "card",
        "{VALUE}",
        "contact:+100 Sample Name",
        "Hello"
    )));

    private final SupportTemplates contactsOnly = templates("tl_c.txt", parse(lines(
        "{QUESTION}",
        "Agent",
        "{KEYS}",
        "card",
        "{VALUE}",
        "contact:+100 Sample Name"
    )));

    private static String text(int... points) {
        return new String(points, 0, points.length);
    }

    private static SupportTemplates.Expansion expansion(int start, int length, String value) {
        return new SupportTemplates.Expansion(new SupportTextRange(start, length), value);
    }

    @Test
    public void usableTemplatesCountContactTemplates() {
        assertTrue(SupportTemplatesInput.hasUsableTemplates(templates));
        assertTrue(SupportTemplatesInput.hasUsableTemplates(contactsOnly));
        assertFalse(SupportTemplatesInput.hasUsableTemplates(
            new SupportTemplates(Collections.emptyMap())
        ));
        assertFalse(SupportTemplatesInput.hasUsableTemplates(null));
    }

    @Test
    public void availableOnlyInAPlainChatWithTemplatesAndNoRichDraft() {
        assertTrue(SupportTemplatesInput.isAvailable(true, true, false));
        assertFalse(SupportTemplatesInput.isAvailable(false, true, false));
        assertFalse(SupportTemplatesInput.isAvailable(true, false, false));
        assertFalse(SupportTemplatesInput.isAvailable(true, true, true));
    }

    @Test
    public void buttonHidesWhileTheEmojiPanelIsOpen() {
        assertTrue(SupportTemplatesInput.showsButton(true, false));
        assertFalse(SupportTemplatesInput.showsButton(true, true));
        assertFalse(SupportTemplatesInput.showsButton(false, false));
    }

    @Test
    public void tabOpensWithAutocompleteAndExpandsWithout() {
        assertEquals(SupportTemplatesInput.Action.OPEN, SupportTemplatesInput.tabAction(true, true));
        assertEquals(
            SupportTemplatesInput.Action.EXPAND,
            SupportTemplatesInput.tabAction(true, false)
        );
        assertEquals(SupportTemplatesInput.Action.NONE, SupportTemplatesInput.tabAction(false, true));
        assertEquals(
            SupportTemplatesInput.Action.NONE,
            SupportTemplatesInput.tabAction(false, false)
        );
    }

    @Test
    public void buttonClosesAnOpenPanelFirst() {
        assertEquals(
            SupportTemplatesInput.Action.CLOSE,
            SupportTemplatesInput.buttonAction(true, true)
        );
        assertEquals(
            SupportTemplatesInput.Action.CLOSE,
            SupportTemplatesInput.buttonAction(true, false)
        );
        assertEquals(
            SupportTemplatesInput.Action.OPEN,
            SupportTemplatesInput.buttonAction(false, true)
        );
        assertEquals(
            SupportTemplatesInput.Action.EXPAND_OR_OPEN,
            SupportTemplatesInput.buttonAction(false, false)
        );
    }

    @Test
    public void panelRowsKeepContactTemplatesWithinTheCap() {
        assertEquals(Collections.singletonList("Agent"), questions(templates.query("card")));
        final List<String> file = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            file.add("{QUESTION}");
            file.add("Card " + i);
            file.add("{KEYS}");
            file.add("card" + i);
            file.add("{VALUE}");
            file.add("contact:+10" + i + " Sample Name");
        }
        final SupportTemplates contacts = templates("tl_cc.txt", parse(String.join("\n", file)));
        final List<SupportTemplatesQuestion> rows = contacts.query("card");
        assertEquals(SupportTemplates.QUERY_LIMIT, rows.size());
        for (SupportTemplatesQuestion row : rows) {
            assertTrue(SupportTemplateContact.isContact(row.value));
        }
    }

    @Test
    public void expansionTakesTheSelectionInEitherDirection() {
        assertEquals(
            expansion(2, 3, "long answer"),
            SupportTemplatesInput.expansion(templates, "a pay b", 2, 5)
        );
        assertEquals(
            expansion(2, 3, "long answer"),
            SupportTemplatesInput.expansion(templates, "a pay b", 5, 2)
        );
        assertEquals(
            expansion(7, 3, "long answer"),
            SupportTemplatesInput.expansion(templates, "please pay", 10, 10)
        );
    }

    @Test
    public void expansionWithoutACaretOrTemplatesMatchesNothing() {
        assertNull(SupportTemplatesInput.expansion(templates, "pay", -1, -1));
        assertNull(SupportTemplatesInput.expansion(templates, "pay", 9, 9));
        assertNull(SupportTemplatesInput.expansion(null, "pay", 3, 3));
        assertNull(SupportTemplatesInput.expansion(templates, "", 0, 0));
    }

    @Test
    public void aRangeOutsideTheTextIsRefused() {
        assertFalse(SupportTemplatesInput.fits(expansion(-1, 3, "long answer"), "pay"));
        assertFalse(SupportTemplatesInput.fits(expansion(1, 3, "long answer"), "pay"));
        assertFalse(SupportTemplatesInput.fits(null, "pay"));
        assertTrue(SupportTemplatesInput.fits(expansion(0, 3, "long answer"), "pay"));
    }

    @Test
    public void aKeyThatNormalisesDifferentlyStaysInsideTheText() {
        final String dottedCapital = text(0x0130);
        final SupportTemplates dotted = templates("tl_i.txt", parse(lines(
            "{QUESTION}",
            "Dotted",
            "{KEYS}",
            dottedCapital,
            "{VALUE}",
            "dotted answer"
        )));
        final String typed = "x" + dottedCapital;
        final SupportTemplates.Expansion found =
            SupportTemplatesInput.expansion(dotted, typed, 2, 2);
        assertTrue(SupportTemplatesInput.fits(found, typed));
        assertEquals(1, found.range.start);
    }

    @Test
    public void aContactKeyExpandsLikeAnyOtherKey() {
        assertEquals(
            expansion(3, 4, "contact:+100 Sample Name\nHello"),
            SupportTemplatesInput.expansion(templates, "my card", 7, 7)
        );
    }

    @Test
    public void rightToLeftFollowsTheFirstStrongLetter() {
        final String persian = text(0x0633, 0x0644, 0x0627, 0x0645);
        assertTrue(SupportTemplatesInput.isRightToLeft(persian));
        assertTrue(SupportTemplatesInput.isRightToLeft("12 " + text(0x05E9, 0x05DC)));
        assertTrue(SupportTemplatesInput.isRightToLeft("- " + text(0xFB50)));
        assertFalse(SupportTemplatesInput.isRightToLeft("hello " + persian));
        assertFalse(SupportTemplatesInput.isRightToLeft("123 !"));
        assertFalse(SupportTemplatesInput.isRightToLeft(""));
    }
}
