package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportChatCleanupRulesTest {

    private static final long GIGABYTE = 1024L * 1024 * 1024;
    private static final int TILL = 1_700_000_000;

    private final SupportChatCleanupRules.Chat chat = new SupportChatCleanupRules.Chat();
    private final SupportChatCleanupRules.Anchor anchor = new SupportChatCleanupRules.Anchor();

    public SupportChatCleanupRulesTest() {
        anchor.topMessageId = 100;
    }

    @Test
    public void aPlainOneToOneChatIsRemoved() {
        assertTrue(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void groupsChannelsAndSecretChatsStay() {
        chat.oneToOne = false;
        assertFalse(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void savedMessagesStay() {
        chat.self = true;
        assertFalse(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void serviceUsersStay() {
        chat.serviceUser = true;
        assertFalse(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void serviceUserIdsAreTheTwoServiceAccounts() {
        assertTrue(SupportChatCleanupRules.isServiceUser(777000));
        assertTrue(SupportChatCleanupRules.isServiceUser(333000));
        assertFalse(SupportChatCleanupRules.isServiceUser(777001));
    }

    @Test
    public void aChatNamedByAFolderStays() {
        chat.namedByFolder = true;
        assertFalse(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void aPinnedChatStays() {
        chat.pinned = true;
        assertFalse(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void storedComposerStateStays() {
        chat.composerState = true;
        assertFalse(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void unsentMessagesStay() {
        chat.unsent = true;
        assertFalse(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void aChatOpenOnScreenStays() {
        chat.open = true;
        assertFalse(SupportChatCleanupRules.removesChat(chat));
    }

    @Test
    public void runsOnlyWithAnUnchangedPositiveCutoff() {
        assertTrue(SupportChatCleanupRules.runs(TILL, TILL));
        assertFalse(SupportChatCleanupRules.runs(TILL, TILL - 1));
        assertFalse(SupportChatCleanupRules.runs(0, 0));
    }

    @Test
    public void aListWithAHoleNewerThanTheCutoffIsStillFilling() {
        assertTrue(SupportChatCleanupRules.isStillFilling(TILL + 1, TILL));
        assertTrue(SupportChatCleanupRules.isStillFilling(SupportChatPeriod.TOP_HOLE, TILL));
        assertFalse(SupportChatCleanupRules.isStillFilling(TILL, TILL));
        assertFalse(SupportChatCleanupRules.isStillFilling(SupportChatPeriod.NO_HOLE, TILL));
    }

    @Test
    public void aRowWithNewerMessagesIsHeld() {
        assertTrue(SupportChatCleanupRules.isHeld(100, 200));
        assertFalse(SupportChatCleanupRules.isHeld(100, 100));
        assertFalse(SupportChatCleanupRules.isHeld(200, 100));
    }

    @Test
    public void aPlainCloudRowAnchorsTheBoundary() {
        assertTrue(SupportChatCleanupRules.canAnchor(anchor));
    }

    @Test
    public void aRowWithoutACloudMessageAfterTheFirstCannotAnchor() {
        anchor.topMessageId = 1;
        assertFalse(SupportChatCleanupRules.canAnchor(anchor));
        anchor.topMessageId = -5;
        assertFalse(SupportChatCleanupRules.canAnchor(anchor));
    }

    @Test
    public void aSecretChatCannotAnchor() {
        anchor.cloud = false;
        assertFalse(SupportChatCleanupRules.canAnchor(anchor));
    }

    @Test
    public void aPinnedHeldOrDraftRowCannotAnchor() {
        anchor.pinned = true;
        assertFalse(SupportChatCleanupRules.canAnchor(anchor));
        anchor.pinned = false;
        anchor.held = true;
        assertFalse(SupportChatCleanupRules.canAnchor(anchor));
        anchor.held = false;
        anchor.draft = true;
        assertFalse(SupportChatCleanupRules.canAnchor(anchor));
    }

    @Test
    public void aRowWithAnUnknownPeerCannotAnchor() {
        anchor.peerKnown = false;
        assertFalse(SupportChatCleanupRules.canAnchor(anchor));
    }

    @Test
    public void vacuumNeedsManyRemovedChatsAndFreeSpace() {
        assertTrue(SupportChatCleanupRules.runsVacuum(10_000, GIGABYTE, 2 * GIGABYTE));
        assertFalse(SupportChatCleanupRules.runsVacuum(9_999, GIGABYTE, 2 * GIGABYTE));
        assertFalse(SupportChatCleanupRules.runsVacuum(10_000, GIGABYTE, 2 * GIGABYTE - 1));
    }
}
