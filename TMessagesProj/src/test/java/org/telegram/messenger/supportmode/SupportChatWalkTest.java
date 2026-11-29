package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.messenger.supportmode.SupportChatWalk.Row;
import org.telegram.messenger.supportmode.SupportChatWalk.Targets;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SupportChatWalkTest {

    private static final long NONE = SupportChatWalk.NO_TARGET;
    private static final long NO_HOLE = SupportChatWalk.NO_HOLE;
    private static final long HOLE = 300;

    private static Row row(long id, long date) {
        return new Row(id, false, date, NO_HOLE, false);
    }

    private static Row pinned(long id, long date) {
        return new Row(id, true, date, NO_HOLE, false);
    }

    private static Row holed(long id, long date) {
        return new Row(id, false, date, HOLE, false);
    }

    private static Row named(long id, long date) {
        return new Row(id, false, date, HOLE, true);
    }

    private static List<Row> rows(Row... rows) {
        return Arrays.asList(rows);
    }

    private static Targets unread(long... ids) {
        final Set<Long> set = new HashSet<>();
        for (final long id : ids) {
            set.add(id);
        }
        return set::contains;
    }

    private static long next(List<Row> rows, long current, Targets targets) {
        return SupportChatWalk.listTarget(rows, current, true, targets);
    }

    private static long previous(List<Row> rows, long current, Targets targets) {
        return SupportChatWalk.listTarget(rows, current, false, targets);
    }

    private static long down(List<Row> rows, Row current, Targets targets) {
        return SupportChatWalk.folderTarget(rows, current, true, targets);
    }

    private static long up(List<Row> rows, Row current, Targets targets) {
        return SupportChatWalk.folderTarget(rows, current, false, targets);
    }

    @Test
    public void nextIsTheFirstUnreadRowBelow() {
        final List<Row> list = rows(row(1, 500), row(2, 400), row(3, 300), row(4, 200));
        assertEquals(4, next(list, 2, unread(1, 4)));
    }

    @Test
    public void previousIsTheFirstUnreadRowAbove() {
        final List<Row> list = rows(row(1, 500), row(2, 400), row(3, 300), row(4, 200));
        assertEquals(2, previous(list, 4, unread(1, 2)));
    }

    @Test
    public void noUnreadChatLeftGivesNothing() {
        final List<Row> list = rows(row(1, 500), row(2, 400), row(3, 300));
        assertEquals(NONE, next(list, 2, unread(1)));
        assertEquals(NONE, previous(list, 2, unread(3)));
    }

    @Test
    public void lastRowHasNoNextAndFirstRowHasNoPrevious() {
        final List<Row> list = rows(row(1, 500), row(2, 400));
        assertEquals(NONE, next(list, 2, unread(1, 2)));
        assertEquals(NONE, previous(list, 1, unread(1, 2)));
    }

    @Test
    public void pinnedRowsComeBeforeTheRest() {
        final List<Row> list = rows(pinned(1, 100), row(2, 500), row(3, 400));
        assertEquals(3, next(list, 1, unread(3)));
        assertEquals(1, previous(list, 3, unread(1)));
    }

    @Test
    public void theWalkStopsAtTheHole() {
        final List<Row> list = rows(holed(1, 500), holed(2, 400), holed(3, 200));
        assertEquals(NONE, next(list, 1, unread(3)));
        assertEquals(2, next(list, 1, unread(2, 3)));
    }

    @Test
    public void aPinnedRowIsNeverBelowTheHole() {
        final Row oldPinned = new Row(1, true, 100, HOLE, false);
        final List<Row> list = rows(oldPinned, holed(2, 500), holed(3, 400));
        assertEquals(3, next(list, 1, unread(3)));
        assertEquals(1, previous(list, 2, unread(1)));
    }

    @Test
    public void aChatBelowTheHoleHasNoNeighbours() {
        final List<Row> list = rows(holed(1, 500), holed(3, 200), holed(4, 100));
        assertEquals(NONE, next(list, 3, unread(1, 4)));
        assertEquals(NONE, previous(list, 3, unread(1, 4)));
    }

    @Test
    public void aChatNotInTheListHasNoNeighbours() {
        final List<Row> list = rows(row(1, 500), row(2, 400));
        assertEquals(NONE, next(list, 9, unread(1, 2)));
        assertEquals(NONE, previous(list, 9, unread(1, 2)));
    }

    @Test
    public void forumsAndReadChatsAreSkipped() {
        final long forum = 2;
        final long read = 3;
        final Targets targets =
            id -> SupportChatWalk.isTarget(id, 1, id != read, true, id == forum);
        final List<Row> list = rows(row(1, 500), row(forum, 400), row(read, 300), row(4, 200));
        assertEquals(4, next(list, 1, targets));
        assertEquals(NONE, previous(list, 4, targets));
    }

    @Test
    public void aTargetIsAnotherUnreadKnownChatThatIsNotAForum() {
        assertTrue(SupportChatWalk.isTarget(1, 2, true, true, false));
        assertFalse(SupportChatWalk.isTarget(1, 2, false, true, false));
        assertFalse(SupportChatWalk.isTarget(1, 1, true, true, false));
        assertFalse(SupportChatWalk.isTarget(1, 2, true, false, false));
        assertFalse(SupportChatWalk.isTarget(1, 2, true, true, true));
    }

    @Test
    public void folderSkipsChatsItDoesNotList() {
        final List<Row> list = rows(row(1, 500), row(3, 300));
        assertEquals(3, down(list, row(1, 500), unread(2, 3)));
    }

    @Test
    public void folderTreatsMainListPinsAsOrdinaryRows() {
        final List<Row> list = rows(row(1, 500), row(3, 400), row(2, 300), row(4, 200));
        assertEquals(2, down(list, row(3, 400), unread(2, 4)));
        assertEquals(2, up(list, row(4, 200), unread(2, 1)));
    }

    @Test
    public void folderPinnedChatsComeFirstInTheirOwnOrder() {
        final List<Row> list = rows(pinned(3, 300), pinned(1, 500), row(2, 400), row(4, 200));
        assertEquals(1, down(list, pinned(3, 300), unread(1, 2)));
        assertEquals(2, down(list, pinned(1, 500), unread(2, 4)));
        assertEquals(1, up(list, row(2, 400), unread(3, 1)));
        assertEquals(NONE, up(list, pinned(3, 300), unread(2)));
    }

    @Test
    public void folderMergesMainListAndArchiveByDate() {
        final List<Row> list = rows(row(1, 500), row(3, 400), row(2, 300), row(4, 200));
        assertEquals(3, down(list, row(1, 500), unread(2, 3, 4)));
        assertEquals(2, up(list, row(4, 200), unread(1, 2, 3)));
    }

    @Test
    public void folderKeepsOnlyNamedChatsBelowTheHole() {
        final List<Row> withNamed = rows(holed(1, 500), holed(2, 200), named(3, 100));
        assertEquals(3, down(withNamed, holed(1, 500), unread(2, 3)));
        final List<Row> without = rows(holed(1, 500), holed(2, 200), holed(3, 100));
        assertEquals(NONE, down(without, holed(1, 500), unread(2, 3)));
    }

    @Test
    public void folderChatBelowTheHoleHasNoNeighboursUnlessNamed() {
        final List<Row> list = rows(holed(1, 500), holed(2, 200));
        assertEquals(NONE, up(list, holed(2, 200), unread(1)));
        assertEquals(1, up(list, named(2, 200), unread(1)));
    }

    @Test
    public void folderWithoutARowForTheCurrentChatGivesNothing() {
        assertEquals(NONE, down(rows(row(1, 500)), null, unread(1)));
    }

    @Test
    public void folderPlacesACurrentChatItNoLongerListsByDate() {
        final List<Row> list = rows(pinned(5, 100), row(1, 500), row(3, 300));
        assertEquals(3, down(list, row(2, 400), unread(1, 3)));
        assertEquals(1, up(list, row(2, 400), unread(1, 3)));
        assertEquals(5, up(list, row(2, 600), unread(5, 3)));
    }

    @Test
    public void aHiddenCurrentChatWalksFromItsPlaceInTheMainList() {
        final List<Row> list = rows(pinned(5, 100), holed(1, 500), holed(3, 350), holed(4, 200));
        assertEquals(3, down(list, holed(2, 400), unread(1, 3, 4)));
        assertEquals(1, up(list, holed(2, 400), unread(1, 3, 4)));
        assertEquals(NONE, down(list, holed(2, 400), unread(4)));
        assertEquals(NONE, up(list, holed(6, 250), unread(1, 4)));
    }

    @Test
    public void aChatTheOutgoingOnlyRuleHidesIsNeverATarget() {
        final int unreadCount = 0;
        final boolean unreadMark = false;
        assertTrue(SupportOutgoingOnlyRules.hides(7, 1, true, false, unreadCount, unreadMark, 0));
        assertFalse(SupportChatWalk.isTarget(7, 2, unreadCount > 0 || unreadMark, true, false));
    }

    @Test
    public void searchResultsWalkInOrderAndSkipWhatIsNotATarget() {
        final long[] results = {1, 2, 3, 4};
        assertEquals(4, SupportChatWalk.searchTarget(results, 2, true, unread(1, 4)));
        assertEquals(1, SupportChatWalk.searchTarget(results, 3, false, unread(1, 4)));
    }

    @Test
    public void searchResultsEndAtTheirEdgesAndAChatOutsideThemDoesNotSwitch() {
        final long[] results = {1, 2};
        assertEquals(NONE, SupportChatWalk.searchTarget(results, 2, true, unread(1, 2)));
        assertEquals(NONE, SupportChatWalk.searchTarget(results, 1, false, unread(1, 2)));
        assertEquals(NONE, SupportChatWalk.searchTarget(results, 9, true, unread(1, 2)));
    }
}
