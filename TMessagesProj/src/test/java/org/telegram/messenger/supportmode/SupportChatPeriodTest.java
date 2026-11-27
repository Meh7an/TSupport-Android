package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportChatPeriodTest {

    private static final int NOW = 1_800_000_000;
    private static final int DAY = SupportChatPeriod.DAY;
    private static final int WEEK = SupportChatPeriod.WEEK;
    private static final int ALL = SupportSettings.ALL_CHATS_LOAD_PERIOD;

    @Test
    public void periodsMatchIos() {
        assertArrayEquals(new int[]{86400, 604800, 2592000, 31536000, 0}, SupportChatPeriod.PERIODS);
        assertEquals(WEEK, SupportSettings.DEFAULT_CHAT_LOAD_PERIOD);
    }

    @Test
    public void initialTillIsOnePeriodBeforeNow() {
        assertEquals(NOW - DAY, SupportChatPeriod.initialTill(NOW, DAY));
        assertEquals(NOW - WEEK, SupportChatPeriod.initialTill(NOW, WEEK));
    }

    @Test
    public void initialTillNeverGoesBelowZero() {
        assertEquals(0, SupportChatPeriod.initialTill(1000, DAY));
        assertEquals(0, SupportChatPeriod.initialTill(NOW, Integer.MAX_VALUE));
    }

    @Test
    public void allChatsHoldsNothing() {
        final int till = SupportChatPeriod.initialTill(NOW, ALL);
        assertEquals(0, till);
        assertFalse(SupportChatPeriod.isHeld(1000, till));
        assertFalse(SupportChatPeriod.isHeld(0, till));
        assertTrue(SupportChatPeriod.needsLoad(1000, till));
    }

    @Test
    public void holeAtOrBelowTillIsHeld() {
        final int till = NOW - WEEK;
        assertTrue(SupportChatPeriod.isHeld(till, till));
        assertTrue(SupportChatPeriod.isHeld(till - 1, till));
        assertFalse(SupportChatPeriod.isHeld(till + 1, till));
        assertFalse(SupportChatPeriod.needsLoad(till, till));
        assertTrue(SupportChatPeriod.needsLoad(till + 1, till));
    }

    @Test
    public void missingHoleIsNeverHeldNorLoaded() {
        assertFalse(SupportChatPeriod.isHeld(SupportChatPeriod.NO_HOLE, NOW));
        assertFalse(SupportChatPeriod.needsLoad(SupportChatPeriod.NO_HOLE, NOW));
        assertFalse(SupportChatPeriod.needsLoad(SupportChatPeriod.NO_HOLE, 0));
    }

    @Test
    public void topHoleIsNeverHeld() {
        assertFalse(SupportChatPeriod.isHeld(SupportChatPeriod.TOP_HOLE, NOW - DAY));
        assertTrue(SupportChatPeriod.needsLoad(SupportChatPeriod.TOP_HOLE, NOW - DAY));
    }

    @Test
    public void holeTimestampFromStoredOffset() {
        assertEquals(SupportChatPeriod.NO_HOLE, SupportChatPeriod.holeTimestamp(Integer.MAX_VALUE, 5, false));
        assertEquals(SupportChatPeriod.NO_HOLE, SupportChatPeriod.holeTimestamp(10, NOW, true));
        assertEquals(SupportChatPeriod.TOP_HOLE, SupportChatPeriod.holeTimestamp(0, 0, false));
        assertEquals(SupportChatPeriod.TOP_HOLE, SupportChatPeriod.holeTimestamp(-1, -1, false));
        assertEquals(NOW, SupportChatPeriod.holeTimestamp(10, NOW, false));
    }

    @Test
    public void loadMoreMovesTillOnePeriodBelowTheHole() {
        final int till = NOW - WEEK;
        final int hole = till - 3 * DAY;
        assertEquals(hole - WEEK, SupportChatPeriod.tillAfterLoadMore(till, hole, WEEK));
    }

    @Test
    public void loadMoreNeverRaisesTill() {
        final int till = NOW - 4 * WEEK;
        final int hole = NOW - WEEK;
        assertEquals(till, SupportChatPeriod.tillAfterLoadMore(till, hole, WEEK));
    }

    @Test
    public void loadMoreNeverGoesBelowZero() {
        assertEquals(0, SupportChatPeriod.tillAfterLoadMore(1000, 500, DAY));
    }

    @Test
    public void loadMoreReleasesTheHole() {
        final int till = NOW - DAY;
        final int hole = till - 100;
        assertTrue(SupportChatPeriod.isHeld(hole, till));
        final int extended = SupportChatPeriod.tillAfterLoadMore(till, hole, DAY);
        assertFalse(SupportChatPeriod.isHeld(hole, extended));
        assertTrue(SupportChatPeriod.isHeld(hole - DAY, extended));
    }

    @Test
    public void stateWithoutHolesIsAllLoaded() {
        assertEquals(SupportChatPeriod.State.ALL_LOADED, SupportChatPeriod.state(NOW - WEEK));
        assertEquals(
            SupportChatPeriod.State.ALL_LOADED,
            SupportChatPeriod.state(NOW - WEEK, SupportChatPeriod.NO_HOLE, SupportChatPeriod.NO_HOLE)
        );
    }

    @Test
    public void stateWithAnUnheldHoleIsLoading() {
        final int till = NOW - WEEK;
        assertEquals(SupportChatPeriod.State.LOADING, SupportChatPeriod.state(till, till - 10, till + 10));
        assertEquals(SupportChatPeriod.State.LOADING, SupportChatPeriod.state(till, SupportChatPeriod.TOP_HOLE));
        assertEquals(SupportChatPeriod.State.LOADING, SupportChatPeriod.state(0, 1000));
    }

    @Test
    public void stateWithHeldHolesUsesTheNewest() {
        final int till = NOW - WEEK;
        assertEquals(
            SupportChatPeriod.State.held(till - 10),
            SupportChatPeriod.state(till, till - 500, SupportChatPeriod.NO_HOLE, till - 10)
        );
    }

    @Test
    public void confirmationsFollowIos() {
        assertEquals(SupportChatPeriod.Confirmation.NONE, SupportChatPeriod.confirmation(DAY));
        assertEquals(SupportChatPeriod.Confirmation.NONE, SupportChatPeriod.confirmation(WEEK));
        assertEquals(SupportChatPeriod.Confirmation.MONTH, SupportChatPeriod.confirmation(SupportChatPeriod.MONTH));
        assertEquals(SupportChatPeriod.Confirmation.YEAR, SupportChatPeriod.confirmation(SupportChatPeriod.YEAR));
        assertEquals(SupportChatPeriod.Confirmation.ALL, SupportChatPeriod.confirmation(ALL));
    }
}
