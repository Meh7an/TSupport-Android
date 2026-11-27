package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import org.junit.Test;

public class SupportReadStateTest {

    @Test
    public void raisesInboxMaxToNewestMessage() {
        assertEquals(500, SupportReadState.nothingUnread(500, 120).readInboxMaxId);
    }

    @Test
    public void neverLowersInboxMax() {
        assertEquals(900, SupportReadState.nothingUnread(500, 900).readInboxMaxId);
    }

    @Test
    public void keepsInboxMaxWhenNewestIsPendingOrMissing() {
        assertEquals(120, SupportReadState.nothingUnread(-210_000, 120).readInboxMaxId);
        assertEquals(120, SupportReadState.nothingUnread(0, 120).readInboxMaxId);
    }

    @Test
    public void leavesNothingUnread() {
        final SupportReadState state = SupportReadState.nothingUnread(500, 120);
        assertEquals(0, state.unreadCount);
        assertFalse(state.unreadMark);
    }
}
