package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportReactionKeepTest {

    private static final Object STORED = new Object();
    private static final Object INCOMING = new Object();

    @Test
    public void missingIncomingKeepsStored() {
        assertSame(STORED, SupportReactionKeep.keep(null, STORED));
    }

    @Test
    public void incomingReactionsWin() {
        assertSame(INCOMING, SupportReactionKeep.keep(INCOMING, STORED));
    }

    @Test
    public void nothingStoredStaysEmpty() {
        assertNull(SupportReactionKeep.keep(null, null));
    }

    @Test
    public void chosenReactionIsWrittenAsMine() {
        assertEquals(1, SupportReactionKeep.countFlags(0, true));
        assertEquals(5, SupportReactionKeep.countFlags(4, true));
    }

    @Test
    public void unchosenReactionDropsTheMineFlag() {
        assertEquals(0, SupportReactionKeep.countFlags(1, false));
        assertEquals(4, SupportReactionKeep.countFlags(5, false));
    }

    @Test
    public void recentReactionsAndTopReactorsAreWrittenWhenPresent() {
        assertEquals(2, SupportReactionKeep.reactionsFlags(0, true, false));
        assertEquals(16, SupportReactionKeep.reactionsFlags(0, false, true));
        assertEquals(18 | 4, SupportReactionKeep.reactionsFlags(4, true, true));
    }

    @Test
    public void emptyListsClearTheirFlagsAndKeepOthers() {
        assertEquals(1 | 4 | 8, SupportReactionKeep.reactionsFlags(1 | 2 | 4 | 8 | 16, false, false));
    }

    @Test
    public void onlyServerMessagesWithoutReactionsLookUpStoredOnes() {
        assertTrue(SupportReactionKeep.needsStored(false, 150));
        assertFalse(SupportReactionKeep.needsStored(true, 150));
        assertFalse(SupportReactionKeep.needsStored(false, 0));
        assertFalse(SupportReactionKeep.needsStored(false, -210_000));
    }
}
