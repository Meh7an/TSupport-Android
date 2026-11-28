package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportKeyboardRulesTest {

    @Test
    public void settingHidesOnlyWithoutHardwareKeyboard() {
        assertTrue(SupportKeyboardRules.hidesOnSwitch(true, false));
        assertFalse(SupportKeyboardRules.hidesOnSwitch(true, true));
        assertFalse(SupportKeyboardRules.hidesOnSwitch(false, false));
        assertFalse(SupportKeyboardRules.hidesOnSwitch(false, true));
    }

    @Test
    public void keyboardIsKeptOnlyWhenNotHiddenAndUp() {
        assertTrue(SupportKeyboardRules.keepsOnSwitch(false, true));
        assertFalse(SupportKeyboardRules.keepsOnSwitch(false, false));
        assertFalse(SupportKeyboardRules.keepsOnSwitch(true, true));
    }

    @Test
    public void openFocusesWhenSettingIsOffOrHardwareKeyboard() {
        assertTrue(SupportKeyboardRules.opensOnOpen(true, false, false, false));
        assertFalse(SupportKeyboardRules.opensOnOpen(true, false, false, true));
    }

    @Test
    public void skipFromASwitchStopsTheFocus() {
        assertFalse(SupportKeyboardRules.opensOnOpen(true, false, true, false));
    }

    @Test
    public void keptKeyboardWinsOverSkipAndSetting() {
        assertTrue(SupportKeyboardRules.opensOnOpen(true, true, true, true));
    }

    @Test
    public void otherChatScreensNeverFocus() {
        assertFalse(SupportKeyboardRules.opensOnOpen(false, true, false, false));
        assertFalse(SupportKeyboardRules.opensOnOpen(false, false, false, false));
    }
}
