package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportUnreadDividerTest {

    @Test
    public void unreadChatUsesTheReadInboxMax() {
        assertEquals(40, SupportUnreadDivider.boundary(true, true, 40, false, 90));
    }

    @Test
    public void readChatUsesTheNewestOfReadMaxAndTopMessage() {
        assertEquals(90, SupportUnreadDivider.boundary(true, false, 40, false, 90));
        assertEquals(95, SupportUnreadDivider.boundary(true, false, 95, false, 90));
    }

    @Test
    public void readChatWithoutAStoredMessageUsesTheReadMax() {
        assertEquals(40, SupportUnreadDivider.boundary(true, false, 40, false, 0));
    }

    @Test
    public void chatKeepingNoReadStateNeverDivides() {
        final int boundary = SupportUnreadDivider.boundary(true, false, 40, true, 90);
        assertEquals(SupportUnreadDivider.NEVER, boundary);
        assertFalse(SupportUnreadDivider.divides(boundary, 1_000, 0));
    }

    @Test
    public void unreadWinsOverKeepingNoReadState() {
        assertEquals(40, SupportUnreadDivider.boundary(true, true, 40, true, 90));
    }

    @Test
    public void noReadStateFallsBackToStock() {
        final int boundary = SupportUnreadDivider.boundary(false, true, 40, false, 90);
        assertEquals(SupportUnreadDivider.STOCK, boundary);
        assertFalse(SupportUnreadDivider.divides(boundary, 1_000, 0));
    }

    @Test
    public void openingMarksMessagesAfterTheBoundaryAsUnread() {
        assertEquals(41, SupportUnreadDivider.unreadAfterId(40));
        assertEquals(0, SupportUnreadDivider.unreadAfterId(SupportUnreadDivider.STOCK));
        assertEquals(0, SupportUnreadDivider.unreadAfterId(SupportUnreadDivider.NEVER));
    }

    @Test
    public void dividesTheFirstIncomingMessageAfterTheBoundary() {
        assertTrue(SupportUnreadDivider.divides(90, 91, 0));
        assertTrue(SupportUnreadDivider.divides(90, 91, 85));
    }

    @Test
    public void doesNotDivideAtOrBelowTheBoundary() {
        assertFalse(SupportUnreadDivider.divides(90, 90, 0));
        assertFalse(SupportUnreadDivider.divides(90, 12, 0));
    }

    @Test
    public void doesNotDivideWhenAnEarlierIncomingMessageIsPastTheBoundary() {
        assertFalse(SupportUnreadDivider.divides(90, 93, 91));
    }
}
