package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class SupportHeldOrderTest {

    private static final long NEW_CHAT = 1;
    private static final long MIDDLE_CHAT = 2;
    private static final long OLD_CHAT = 3;
    private static final long FRESH_CHAT = 4;
    private static final long NO_HOLE = SupportHeldOrder.NO_HOLE;
    private static final long TOP_HOLE = SupportChatPeriod.TOP_HOLE;

    private static final class Row {
        final long id;
        long date;
        boolean pinned;
        int pinnedNum;
        int folderId;

        Row(long id, long date) {
            this.id = id;
            this.date = date;
        }
    }

    private final SupportHeldOrder order = new SupportHeldOrder();
    private final List<Row> rows = new ArrayList<>();
    private long mainHole = NO_HOLE;
    private long archiveHole = NO_HOLE;

    public SupportHeldOrderTest() {
        rows.add(new Row(NEW_CHAT, 3000));
        rows.add(new Row(MIDDLE_CHAT, 2000));
        rows.add(new Row(OLD_CHAT, 1000));
    }

    @Test
    public void withoutHoldingANewMessageMovesTheRow() {
        receive(OLD_CHAT, 4000);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
    }

    @Test
    public void whileHoldingANewMessageKeepsTheRow() {
        startHolding();
        receive(OLD_CHAT, 4000);
        assertList(0, NEW_CHAT, MIDDLE_CHAT, OLD_CHAT);
        assertEquals(1000, order.sortDate(OLD_CHAT, 4000));
    }

    @Test
    public void aNewRowTakesItsRealPosition() {
        startHolding();
        receive(OLD_CHAT, 4000);
        rows.add(new Row(FRESH_CHAT, 2500));
        assertList(0, NEW_CHAT, FRESH_CHAT, MIDDLE_CHAT, OLD_CHAT);
        receive(FRESH_CHAT, 5000);
        assertList(0, NEW_CHAT, FRESH_CHAT, MIDDLE_CHAT, OLD_CHAT);
    }

    @Test
    public void pinningAndUnpinningAHeldRowResortsIt() {
        startHolding();
        receive(OLD_CHAT, 4000);
        pin(MIDDLE_CHAT, true);
        assertList(0, MIDDLE_CHAT, NEW_CHAT, OLD_CHAT);
        pin(OLD_CHAT, true);
        pin(MIDDLE_CHAT, false);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
        pin(OLD_CHAT, false);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
        assertEquals(4000, order.sortDate(OLD_CHAT, 4000));
    }

    @Test
    public void aPinnedRowKeepsItsDate() {
        pin(OLD_CHAT, true);
        startHolding();
        receive(OLD_CHAT, 4000);
        assertEquals(1000, order.sortDate(OLD_CHAT, 4000));
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
    }

    @Test
    public void archivingAHeldRowResortsIt() {
        rows.add(new Row(FRESH_CHAT, 3500));
        find(FRESH_CHAT).folderId = 1;
        startHolding();
        receive(OLD_CHAT, 4000);
        find(OLD_CHAT).folderId = 1;
        assertList(0, NEW_CHAT, MIDDLE_CHAT);
        assertList(1, OLD_CHAT, FRESH_CHAT);
        assertEquals(4000, order.sortDate(OLD_CHAT, 4000));
        find(OLD_CHAT).folderId = 0;
        receive(MIDDLE_CHAT, 5000);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
    }

    @Test
    public void turningHoldingOffResortsEveryRow() {
        startHolding();
        receive(OLD_CHAT, 4000);
        receive(MIDDLE_CHAT, 5000);
        assertList(0, NEW_CHAT, MIDDLE_CHAT, OLD_CHAT);
        order.setHolding(false);
        assertList(0, MIDDLE_CHAT, OLD_CHAT, NEW_CHAT);
        startHolding();
        receive(NEW_CHAT, 6000);
        assertList(0, MIDDLE_CHAT, OLD_CHAT, NEW_CHAT);
    }

    @Test
    public void aRowBelowTheHoleRisesOnceAndThenHolds() {
        mainHole = 1500;
        startHolding();
        receive(OLD_CHAT, 4000);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
        receive(OLD_CHAT, 5000);
        receive(MIDDLE_CHAT, 6000);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
        assertEquals(4000, order.sortDate(OLD_CHAT, 5000));
    }

    @Test
    public void aHoleChangeIsSeenWhileHolding() {
        startHolding();
        receive(NEW_CHAT, 4000);
        assertEquals(3000, order.sortDate(NEW_CHAT, 4000));
        mainHole = 1500;
        receive(OLD_CHAT, 5000);
        assertEquals(5000, order.sortDate(OLD_CHAT, 5000));
        mainHole = 3500;
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
        assertEquals(4000, order.sortDate(NEW_CHAT, 4000));
    }

    @Test
    public void eachFolderUsesItsOwnHole() {
        rows.add(new Row(FRESH_CHAT, 1200));
        find(FRESH_CHAT).folderId = 1;
        mainHole = 1500;
        archiveHole = NO_HOLE;
        startHolding();
        receive(FRESH_CHAT, 4000);
        assertEquals(1200, order.sortDate(FRESH_CHAT, 4000));
    }

    @Test
    public void nothingIsHeldWhileTheServerListIsNotLoaded() {
        mainHole = TOP_HOLE;
        startHolding();
        receive(OLD_CHAT, 4000);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
    }

    @Test
    public void deletingAHeldRowsNewestMessageKeepsTheRow() {
        startHolding();
        receive(OLD_CHAT, 4000);
        receive(OLD_CHAT, 1000);
        assertList(0, NEW_CHAT, MIDDLE_CHAT, OLD_CHAT);
        receive(NEW_CHAT, 500);
        assertList(0, NEW_CHAT, MIDDLE_CHAT, OLD_CHAT);
    }

    @Test
    public void aRemovedRowComesBackAtItsRealPosition() {
        startHolding();
        receive(OLD_CHAT, 4000);
        final Row removed = find(OLD_CHAT);
        rows.remove(removed);
        assertList(0, NEW_CHAT, MIDDLE_CHAT);
        rows.add(removed);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
    }

    @Test
    public void absentRowsKeepTheirHoldWhileAResetReloads() {
        startHolding();
        receive(OLD_CHAT, 4000);
        order.setKeepsAbsentRows(true);
        final Row removed = find(OLD_CHAT);
        rows.remove(removed);
        assertList(0, NEW_CHAT, MIDDLE_CHAT);
        rows.add(removed);
        assertList(0, NEW_CHAT, MIDDLE_CHAT, OLD_CHAT);
        order.setKeepsAbsentRows(false);
        rows.remove(removed);
        assertList(0, NEW_CHAT, MIDDLE_CHAT);
        rows.add(removed);
        assertList(0, OLD_CHAT, NEW_CHAT, MIDDLE_CHAT);
    }

    private void startHolding() {
        order.setHolding(true);
        sort();
    }

    private void receive(long dialogId, long date) {
        find(dialogId).date = date;
        sort();
    }

    private void pin(long dialogId, boolean pinned) {
        final Row row = find(dialogId);
        row.pinned = pinned;
        row.pinnedNum = pinned ? nextPinnedNum() : 0;
        sort();
    }

    private int nextPinnedNum() {
        int max = 0;
        for (final Row row : rows) {
            max = Math.max(max, row.pinnedNum);
        }
        return max + 1;
    }

    private Row find(long dialogId) {
        for (final Row row : rows) {
            if (row.id == dialogId) {
                return row;
            }
        }
        throw new IllegalArgumentException("no row " + dialogId);
    }

    private void sort() {
        order.beginPass();
        for (final Row row : rows) {
            final long hole = row.folderId == 1 ? archiveHole : mainHole;
            order.track(row.id, row.pinned, row.folderId, row.date, hole);
        }
        order.endPass();
        rows.sort(Comparator
            .comparing((Row row) -> !row.pinned)
            .thenComparing(row -> -row.pinnedNum)
            .thenComparing(row -> -order.sortDate(row.id, row.date)));
    }

    private void assertList(int folderId, long... expected) {
        sort();
        final List<Long> actual = new ArrayList<>();
        for (final Row row : rows) {
            if (row.folderId == folderId) {
                actual.add(row.id);
            }
        }
        final long[] ids = new long[actual.size()];
        for (int i = 0; i < ids.length; i++) {
            ids[i] = actual.get(i);
        }
        assertArrayEquals(expected, ids);
    }
}
