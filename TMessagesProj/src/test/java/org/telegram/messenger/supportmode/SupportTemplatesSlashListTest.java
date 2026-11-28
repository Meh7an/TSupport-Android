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
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportTemplatesSlashListTest {

    private static final SupportTemplatesSlashList.Panel CLOSED =
        SupportTemplatesSlashList.Panel.CLOSED;
    private static final SupportTemplatesSlashList.Panel SEARCH =
        SupportTemplatesSlashList.Panel.SEARCH;
    private static final SupportTemplatesSlashList.Panel SLASH =
        SupportTemplatesSlashList.Panel.SLASH;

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

    private SupportTemplatesSlashList atEnd(String text, SupportTemplatesSlashList.Panel panel) {
        return SupportTemplatesSlashList.evaluate(
            templates, true, text, text.length(), text.length(), panel
        );
    }

    private static SupportTextRange range(int start, int length) {
        return new SupportTextRange(start, length);
    }

    private static void assertAction(
        SupportTemplatesSlashList.Action expected,
        SupportTemplatesSlashList list
    ) {
        assertEquals(expected, list.action);
    }

    @Test
    public void aSlashAloneListsEveryTemplateInEntryOrder() {
        final SupportTemplatesSlashList list = atEnd("/", CLOSED);
        assertAction(SupportTemplatesSlashList.Action.OPEN, list);
        assertEquals(range(0, 1), list.range);
        assertEquals(Arrays.asList("Agent", "Long", "Short"), questions(list.rows));
    }

    @Test
    public void theQueryNarrowsByKeyPrefixAndKeepsContactRows() {
        final SupportTemplatesSlashList pay = atEnd("hello /pa", CLOSED);
        assertAction(SupportTemplatesSlashList.Action.OPEN, pay);
        assertEquals(range(6, 3), pay.range);
        assertEquals(Collections.singletonList("Long"), questions(pay.rows));
        assertEquals(Collections.singletonList("Agent"), questions(atEnd("/ca", CLOSED).rows));
    }

    @Test
    public void urlsAndPathsDoNotTrigger() {
        assertAction(SupportTemplatesSlashList.Action.NONE, atEnd("https://pay", CLOSED));
        assertAction(SupportTemplatesSlashList.Action.NONE, atEnd("a/pay", CLOSED));
        assertAction(SupportTemplatesSlashList.Action.NONE, atEnd("see ~/pay", CLOSED));
        assertAction(SupportTemplatesSlashList.Action.NONE, atEnd("open /etc/pay", CLOSED));
        assertAction(SupportTemplatesSlashList.Action.CLOSE, atEnd("https://pay", SLASH));
    }

    @Test
    public void spacesAndPunctuationOpenAQuery() {
        assertEquals(range(3, 3), atEnd("ok,/pa", CLOSED).range);
        assertEquals(range(4, 3), atEnd("end./pa", CLOSED).range);
        assertEquals(range(2, 3), atEnd("a\n/pa", CLOSED).range);
    }

    @Test
    public void theRangeEndsAtTheCaret() {
        final SupportTemplatesSlashList list = SupportTemplatesSlashList.evaluate(
            templates, true, "/pa then", 3, 3, CLOSED
        );
        assertAction(SupportTemplatesSlashList.Action.OPEN, list);
        assertEquals(range(0, 3), list.range);
    }

    @Test
    public void aSpaceAfterTheQueryOrNoMatchClosesTheList() {
        assertAction(SupportTemplatesSlashList.Action.CLOSE, atEnd("/pa ", SLASH));
        assertAction(SupportTemplatesSlashList.Action.CLOSE, atEnd("/zz", SLASH));
        assertAction(SupportTemplatesSlashList.Action.NONE, atEnd("/zz", CLOSED));
    }

    @Test
    public void anOpenListUpdatesAndASearchPanelIsLeftAlone() {
        final SupportTemplatesSlashList update = atEnd("/pa", SLASH);
        assertAction(SupportTemplatesSlashList.Action.UPDATE, update);
        assertEquals(range(0, 3), update.range);
        assertAction(SupportTemplatesSlashList.Action.NONE, atEnd("/pa", SEARCH));
        assertAction(SupportTemplatesSlashList.Action.NONE, atEnd("/zz", SEARCH));
    }

    @Test
    public void aSelectionOrNoTemplatesShowNoList() {
        assertAction(
            SupportTemplatesSlashList.Action.CLOSE,
            SupportTemplatesSlashList.evaluate(templates, true, "/pa", 1, 3, SLASH)
        );
        assertAction(
            SupportTemplatesSlashList.Action.NONE,
            SupportTemplatesSlashList.evaluate(templates, false, "/pa", 3, 3, CLOSED)
        );
        assertAction(
            SupportTemplatesSlashList.Action.CLOSE,
            SupportTemplatesSlashList.evaluate(templates, false, "/pa", 3, 3, SLASH)
        );
        assertAction(
            SupportTemplatesSlashList.Action.NONE,
            SupportTemplatesSlashList.evaluate(null, true, "/pa", 3, 3, CLOSED)
        );
        assertAction(
            SupportTemplatesSlashList.Action.NONE,
            SupportTemplatesSlashList.evaluate(templates, true, "/pa", -1, -1, CLOSED)
        );
    }

    @Test
    public void theListStopsAtOneHundredRows() {
        final List<String> file = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            file.add("{QUESTION}");
            file.add(String.format("Q%03d", i));
            file.add("{KEYS}");
            file.add("key" + i);
            file.add("{VALUE}");
            file.add("answer " + i);
        }
        final SupportTemplates many = templates("tl_m.txt", parse(String.join("\n", file)));
        final SupportTemplatesSlashList list = SupportTemplatesSlashList.evaluate(
            many, true, "/key", 4, 4, CLOSED
        );
        assertEquals(SupportTemplates.SLASH_LIMIT, list.rows.size());
    }

    @Test
    public void theHighlightMovesOnlyInsideTheRows() {
        assertFalse(SupportTemplatesSlashList.canMove(0, 3, -1));
        assertTrue(SupportTemplatesSlashList.canMove(0, 3, 1));
        assertTrue(SupportTemplatesSlashList.canMove(2, 3, -1));
        assertFalse(SupportTemplatesSlashList.canMove(2, 3, 1));
        assertTrue(SupportTemplatesSlashList.canMove(0, 1, 0));
        assertFalse(SupportTemplatesSlashList.canMove(0, 0, 0));
    }

    @Test
    public void aReturnTypedAtTheEndOfTheQueryIsFound() {
        assertEquals(3, SupportTemplatesSlashList.returnPosition("/pa\n", 3, 0, 1, range(0, 3)));
        assertEquals(
            9,
            SupportTemplatesSlashList.returnPosition("hello /pa\n x", 9, 0, 1, range(6, 3))
        );
        assertEquals(3, SupportTemplatesSlashList.returnPosition("/pa\n", 1, 2, 3, range(0, 3)));
    }

    @Test
    public void otherChangesAreNotAReturn() {
        assertEquals(-1, SupportTemplatesSlashList.returnPosition("/pax", 3, 0, 1, range(0, 3)));
        assertEquals(-1, SupportTemplatesSlashList.returnPosition("/p\na", 2, 0, 1, range(0, 3)));
        assertEquals(
            -1,
            SupportTemplatesSlashList.returnPosition("/pa\n\n", 3, 0, 2, range(0, 3))
        );
        assertEquals(
            -1,
            SupportTemplatesSlashList.returnPosition("x /pa\n", 0, 5, 6, range(2, 3))
        );
        assertEquals(-1, SupportTemplatesSlashList.returnPosition("/pa\n", 3, 0, 1, null));
    }

    @Test
    public void anEmptyListHasNoRange() {
        assertNull(atEnd("/zz", CLOSED).range);
        assertTrue(atEnd("/zz", CLOSED).rows.isEmpty());
    }
}
