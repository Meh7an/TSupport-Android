package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportSendReadTest {

    private static final long CHAT = -1001234567890L;
    private static final long USER = 777000L;

    @Test
    public void deferredSendReadsNothing() {
        assertNull(SupportSendRead.select(USER, true, false, false, 0));
        assertNull(SupportSendRead.select(CHAT, true, false, true, 5));
    }

    @Test
    public void unjoinedChannelReadsNothing() {
        assertNull(SupportSendRead.select(CHAT, false, true, false, 0));
        assertNull(SupportSendRead.select(CHAT, false, true, true, 5));
    }

    @Test
    public void missingDialogReadsNothing() {
        assertNull(SupportSendRead.select(0, false, false, false, 0));
    }

    @Test
    public void ordinaryChatReadsWholeChatEvenWithThreadId() {
        final SupportSendRead.Target target = SupportSendRead.select(CHAT, false, false, false, 42);
        assertEquals(new SupportSendRead.Target(CHAT, 0), target);
        assertFalse(target.isThread());
    }

    @Test
    public void privateChatReadsWholeChat() {
        assertEquals(
            new SupportSendRead.Target(USER, 0),
            SupportSendRead.select(USER, false, false, false, 0)
        );
    }

    @Test
    public void threadedChatReadsTheMessageThread() {
        final SupportSendRead.Target target = SupportSendRead.select(CHAT, false, false, true, 42);
        assertEquals(new SupportSendRead.Target(CHAT, 42), target);
        assertTrue(target.isThread());
    }

    @Test
    public void threadedChatWithoutThreadReadsWholeChat() {
        final SupportSendRead.Target target = SupportSendRead.select(CHAT, false, false, true, 0);
        assertEquals(new SupportSendRead.Target(CHAT, 0), target);
        assertFalse(target.isThread());
    }

    @Test
    public void newestServerMessageIsReadable() {
        assertTrue(SupportSendRead.hasReadableNewest(150, 0, false));
    }

    @Test
    public void pendingOrMissingNewestIsNotReadable() {
        assertFalse(SupportSendRead.hasReadableNewest(0, 1_700_000_000, false));
        assertFalse(SupportSendRead.hasReadableNewest(-210_000, 1_700_000_000, false));
    }

    @Test
    public void secretChatIsReadableByDate() {
        assertTrue(SupportSendRead.hasReadableNewest(-5, 1_700_000_000, true));
        assertFalse(SupportSendRead.hasReadableNewest(150, 0, true));
    }
}
