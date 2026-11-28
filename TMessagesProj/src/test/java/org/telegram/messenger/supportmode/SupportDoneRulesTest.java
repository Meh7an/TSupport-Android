package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportDoneRulesTest {

    @Test
    public void showsForAnIdleComposerInAnUnreadPlainChat() {
        assertTrue(SupportDoneRules.shows(true, true, false, false, false, false, false));
    }

    @Test
    public void hidesWhenAnyConditionFails() {
        assertFalse(SupportDoneRules.shows(false, true, false, false, false, false, false));
        assertFalse(SupportDoneRules.shows(true, false, false, false, false, false, false));
        assertFalse(SupportDoneRules.shows(true, true, true, false, false, false, false));
        assertFalse(SupportDoneRules.shows(true, true, false, true, false, false, false));
        assertFalse(SupportDoneRules.shows(true, true, false, false, true, false, false));
        assertFalse(SupportDoneRules.shows(true, true, false, false, false, true, false));
        assertFalse(SupportDoneRules.shows(true, true, false, false, false, false, true));
    }

    @Test
    public void switchesWhenThereIsATarget() {
        assertEquals(SupportDoneRules.Result.SWITCH, SupportDoneRules.result(true, true));
    }

    @Test
    public void reportsNoUnreadChatLeftOnlyWhenSwitching() {
        assertEquals(
            SupportDoneRules.Result.NO_UNREAD_CHAT_LEFT,
            SupportDoneRules.result(true, false)
        );
        assertEquals(SupportDoneRules.Result.STAY, SupportDoneRules.result(false, false));
    }

    @Test
    public void tapLimitAndGuardMatchIos() {
        assertEquals(350, SupportDoneRules.TAP_LIMIT_MS);
        assertEquals(500, SupportDoneRules.SWITCH_GUARD_MS);
    }

    @Test
    public void guardsUntilItsEnd() {
        assertTrue(SupportDoneRules.isGuarded(1_499, 1_500));
        assertFalse(SupportDoneRules.isGuarded(1_500, 1_500));
        assertFalse(SupportDoneRules.isGuarded(5_000, 0));
    }

    @Test
    public void offersSendWithoutSwitchingOnlyForSwitchingTextSends() {
        assertTrue(SupportDoneRules.offersSendWithoutSwitching(true, false));
        assertFalse(SupportDoneRules.offersSendWithoutSwitching(true, true));
        assertFalse(SupportDoneRules.offersSendWithoutSwitching(false, false));
    }
}
