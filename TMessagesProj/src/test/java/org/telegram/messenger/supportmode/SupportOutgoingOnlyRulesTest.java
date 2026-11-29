package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportOutgoingOnlyRulesTest {

    private static final long SELF = 424000;
    private static final long USER = 1000;

    @Test
    public void hidesUserChatWithNothingIncoming() {
        assertTrue(SupportOutgoingOnlyRules.hides(USER, SELF, true, false, 0, false, 0));
    }

    @Test
    public void showsChatWithUnreadMessages() {
        assertFalse(SupportOutgoingOnlyRules.hides(USER, SELF, true, false, 3, false, 0));
    }

    @Test
    public void showsChatMarkedUnread() {
        assertFalse(SupportOutgoingOnlyRules.hides(USER, SELF, true, false, 0, true, 0));
    }

    @Test
    public void showsChatWithReadIncomingMessages() {
        assertFalse(SupportOutgoingOnlyRules.hides(USER, SELF, true, false, 0, false, 42));
    }

    @Test
    public void showsPinnedChat() {
        assertFalse(SupportOutgoingOnlyRules.hides(USER, SELF, true, true, 0, false, 0));
    }

    @Test
    public void showsSavedMessages() {
        assertFalse(SupportOutgoingOnlyRules.hides(SELF, SELF, true, false, 0, false, 0));
    }

    @Test
    public void showsServiceNotifications() {
        assertFalse(SupportOutgoingOnlyRules.hides(
            SupportOutgoingOnlyRules.SERVICE_NOTIFICATIONS_ID, SELF, true, false, 0, false, 0
        ));
    }

    @Test
    public void showsGroupsChannelsAndSecretChats() {
        assertFalse(SupportOutgoingOnlyRules.hides(-USER, SELF, false, false, 0, false, 0));
    }

    @Test
    public void defaultIsOff() {
        assertFalse(SupportSettings.DEFAULT_HIDE_CHATS_WITHOUT_INCOMING_MESSAGES);
    }
}
