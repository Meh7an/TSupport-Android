package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportSwipeRulesTest {

    @Test
    public void onlySwitchToPreviousWalksUpward() {
        assertFalse(SupportSwipeRules.isDownward(SupportSettings.SwitchBehavior.PREVIOUS));
        assertTrue(SupportSwipeRules.isDownward(SupportSettings.SwitchBehavior.NEXT));
        assertTrue(SupportSwipeRules.isDownward(SupportSettings.SwitchBehavior.NONE));
    }

    @Test
    public void appliesToPlainNonBroadcastNonForumChatsWithTheSetting() {
        assertTrue(SupportSwipeRules.appliesToChat(true, true, false, false));
        assertFalse(SupportSwipeRules.appliesToChat(false, true, false, false));
        assertFalse(SupportSwipeRules.appliesToChat(true, false, false, false));
        assertFalse(SupportSwipeRules.appliesToChat(true, true, true, false));
        assertFalse(SupportSwipeRules.appliesToChat(true, true, false, true));
    }

    @Test
    public void composerBlocksWithTextRecordingOrMediaDraft() {
        assertTrue(SupportSwipeRules.allowsWithComposer(false, false, false));
        assertFalse(SupportSwipeRules.allowsWithComposer(true, false, false));
        assertFalse(SupportSwipeRules.allowsWithComposer(false, true, false));
        assertFalse(SupportSwipeRules.allowsWithComposer(false, false, true));
    }

    @Test
    public void defaultsMatchTheReference() {
        assertTrue(SupportSettings.DEFAULT_HIDE_KEYBOARD_ON_SWITCH);
        assertFalse(SupportSettings.DEFAULT_SWIPE_TO_NEXT_CHAT);
    }
}
