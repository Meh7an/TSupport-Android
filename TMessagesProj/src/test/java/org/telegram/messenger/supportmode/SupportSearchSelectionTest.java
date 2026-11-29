package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.messenger.supportmode.SupportSearchSelection.Row;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SupportSearchSelectionTest {

    private static final Row CHAT_1 = new Row(1, 0, 0);
    private static final Row MESSAGE_1A = new Row(1, 10, 1);
    private static final Row MESSAGE_1B = new Row(1, 11, 2);
    private static final Row MESSAGE_2 = new Row(2, 20, 3);
    private static final Row CHAT_3 = new Row(3, 0, 4);

    private static final List<Row> ROWS = Arrays.asList(
        CHAT_1, MESSAGE_1A, MESSAGE_1B, MESSAGE_2, CHAT_3
    );

    private static List<Integer> positions(List<Row> rows) {
        final ArrayList<Integer> result = new ArrayList<>();
        for (Row row : rows) {
            result.add(row.position);
        }
        return result;
    }

    @Test
    public void walksEveryRowWithAllResults() {
        assertEquals(
            Arrays.asList(0, 1, 2, 3, 4),
            positions(SupportSearchSelection.walkRows(ROWS, false))
        );
    }

    @Test
    public void skipsLaterRowsOfAChatWithOneRowPerChat() {
        assertEquals(
            Arrays.asList(0, 3, 4),
            positions(SupportSearchSelection.walkRows(ROWS, true))
        );
    }

    @Test
    public void stepsFromTheExactRow() {
        final Row selected = new Row(1, 11, 99);
        assertSame(MESSAGE_2, SupportSearchSelection.step(ROWS, selected, true));
        assertSame(MESSAGE_1A, SupportSearchSelection.step(ROWS, selected, false));
    }

    @Test
    public void stepsFromTheFirstRowOfTheChatWithoutAnExactMatch() {
        final Row selected = new Row(1, 12, 99);
        assertSame(MESSAGE_1A, SupportSearchSelection.step(ROWS, selected, true));
        assertNull(SupportSearchSelection.step(ROWS, selected, false));
    }

    @Test
    public void startsAtAnEndWithoutASelection() {
        assertSame(CHAT_1, SupportSearchSelection.step(ROWS, null, true));
        assertSame(CHAT_3, SupportSearchSelection.step(ROWS, null, false));
    }

    @Test
    public void startsAtAnEndWhenTheSelectedChatIsNotListed() {
        final Row selected = new Row(9, 0, 99);
        assertSame(CHAT_1, SupportSearchSelection.step(ROWS, selected, true));
        assertSame(CHAT_3, SupportSearchSelection.step(ROWS, selected, false));
    }

    @Test
    public void stopsAtEitherEnd() {
        assertNull(SupportSearchSelection.step(ROWS, CHAT_3, true));
        assertNull(SupportSearchSelection.step(ROWS, CHAT_1, false));
        assertNull(SupportSearchSelection.step(new ArrayList<>(), null, true));
    }

    @Test
    public void keepsTheSelectionWhileItsChatIsOpen() {
        final Row selected = new Row(1, 11, 99);
        assertSame(selected, SupportSearchSelection.follow(ROWS, selected, 1));
    }

    @Test
    public void followsAnotherOpenChatToItsFirstRow() {
        assertSame(MESSAGE_2, SupportSearchSelection.follow(ROWS, CHAT_1, 2));
        assertNull(SupportSearchSelection.follow(ROWS, CHAT_1, 9));
    }

    @Test
    public void dropsTheSelectionWhenNoChatIsOpen() {
        assertNull(SupportSearchSelection.follow(ROWS, CHAT_1, 0));
    }

    @Test
    public void scrollsToTheSelectedRowOfTheChat() {
        final Row selected = new Row(1, 11, 99);
        assertSame(MESSAGE_1B, SupportSearchSelection.scrollRow(ROWS, selected, 1));
    }

    @Test
    public void scrollsToTheFirstRowOfAnotherChat() {
        assertSame(CHAT_1, SupportSearchSelection.scrollRow(ROWS, MESSAGE_2, 1));
        assertSame(CHAT_1, SupportSearchSelection.scrollRow(ROWS, new Row(1, 12, 99), 1));
        assertNull(SupportSearchSelection.scrollRow(ROWS, null, 9));
    }

    @Test
    public void highlightsOnlyTheExactRowWithAllResults() {
        final Row selected = new Row(1, 11, 99);
        assertTrue(SupportSearchSelection.highlighted(1, 11, 1, selected, false));
        assertFalse(SupportSearchSelection.highlighted(1, 10, 1, selected, false));
        assertFalse(SupportSearchSelection.highlighted(1, 0, 1, selected, false));
    }

    @Test
    public void highlightsOnlyChatRowsForASelectedChatRow() {
        final Row selected = new Row(1, 0, 99);
        assertTrue(SupportSearchSelection.highlighted(1, 0, 1, selected, false));
        assertFalse(SupportSearchSelection.highlighted(1, 10, 1, selected, false));
    }

    @Test
    public void highlightsEveryRowOfTheOpenChatWithOneRowPerChat() {
        final Row selected = new Row(1, 11, 99);
        assertTrue(SupportSearchSelection.highlighted(1, 10, 1, selected, true));
        assertTrue(SupportSearchSelection.highlighted(1, 0, 1, selected, true));
    }

    @Test
    public void highlightsEveryRowOfTheOpenChatWithoutASelection() {
        assertTrue(SupportSearchSelection.highlighted(1, 10, 1, null, false));
        assertTrue(SupportSearchSelection.highlighted(1, 0, 1, null, false));
    }

    @Test
    public void neverHighlightsAnotherChatOrWithNothingOpen() {
        assertFalse(SupportSearchSelection.highlighted(2, 20, 1, null, false));
        assertFalse(SupportSearchSelection.highlighted(1, 0, 0, null, true));
    }

    @Test
    public void leavesAFullyVisibleRowInPlace() {
        assertEquals(0, SupportSearchSelection.scrollBy(100, 200, 0, 1000, 16));
    }

    @Test
    public void revealsARowCutAtTheTopWithTheMargin() {
        assertEquals(-46, SupportSearchSelection.scrollBy(-30, 70, 0, 1000, 16));
        assertEquals(-6, SupportSearchSelection.scrollBy(10, 110, 0, 1000, 16));
    }

    @Test
    public void revealsARowCutAtTheBottomWithTheMargin() {
        assertEquals(66, SupportSearchSelection.scrollBy(950, 1050, 0, 1000, 16));
    }

    @Test
    public void keepsTheTopOfARowTallerThanTheList() {
        assertEquals(84, SupportSearchSelection.scrollBy(100, 1200, 0, 1000, 16));
    }
}
