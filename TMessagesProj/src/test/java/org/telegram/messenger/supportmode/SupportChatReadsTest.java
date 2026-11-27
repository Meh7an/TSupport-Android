package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportChatReadsTest {

    @Test
    public void unrestrictedChatReadsOnViewAsBefore() {
        final SupportChatReads reads = SupportChatReads.UNRESTRICTED;
        assertTrue(reads.allowsViewRead());
        assertTrue(reads.allowsConsume(42));
        assertTrue(reads.allowsConsume(0));
        assertFalse(reads.opensAtEnd());
    }

    @Test
    public void supportChatNeverReadsOnView() {
        final SupportChatReads reads = SupportChatReads.forSupportChat(true, false);
        assertFalse(reads.allowsViewRead());
        assertFalse(reads.allowsConsume(42));
    }

    @Test
    public void supportChatOpensAtEndInDefaultMode() {
        assertTrue(SupportChatReads.forSupportChat(true, false).opensAtEnd());
    }

    @Test
    public void savedMessagesAndOtherModesKeepTheirPosition() {
        assertFalse(SupportChatReads.forSupportChat(true, true).opensAtEnd());
        assertFalse(SupportChatReads.forSupportChat(false, false).opensAtEnd());
        assertFalse(SupportChatReads.forSupportChat(false, false).allowsViewRead());
    }

    @Test
    public void jumpedMessageMayBeConsumed() {
        final SupportChatReads reads = SupportChatReads.forSupportChat(true, false);
        reads.markJumped(42);
        assertTrue(reads.allowsConsume(42));
        assertFalse(reads.allowsConsume(43));
        assertFalse(reads.allowsViewRead());
    }

    @Test
    public void laterJumpReplacesEarlierOne() {
        final SupportChatReads reads = SupportChatReads.forSupportChat(true, false);
        reads.markJumped(42);
        reads.markJumped(50);
        assertFalse(reads.allowsConsume(42));
        assertTrue(reads.allowsConsume(50));
    }

    @Test
    public void missingMessageIdIsNeverConsumed() {
        final SupportChatReads reads = SupportChatReads.forSupportChat(true, false);
        reads.markJumped(0);
        assertFalse(reads.allowsConsume(0));
    }

    @Test
    public void jumpsDoNotChangeUnrestrictedChats() {
        final SupportChatReads reads = SupportChatReads.UNRESTRICTED;
        reads.markJumped(42);
        assertTrue(reads.allowsConsume(43));
    }
}
