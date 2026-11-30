package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportQuietRulesTest {

    @Test
    public void supportSwitchOffTurnsStoredSettingOff() {
        assertFalse(SupportQuietRules.allows(true, true, false));
        assertFalse(SupportQuietRules.allows(false, true, false));
    }

    @Test
    public void supportSwitchOnKeepsStoredSetting() {
        assertTrue(SupportQuietRules.allows(true, true, true));
        assertFalse(SupportQuietRules.allows(false, true, true));
    }

    @Test
    public void ordinaryAccountsKeepStoredSetting() {
        assertTrue(SupportQuietRules.allows(true, false, false));
        assertFalse(SupportQuietRules.allows(false, false, false));
        assertTrue(SupportQuietRules.allows(true, false, true));
    }

    @Test
    public void quietByDefaultOnSupport() {
        assertFalse(SupportQuietRules.allows(true, true, SupportSettings.DEFAULT_AUTOMATIC_MEDIA_DOWNLOAD));
        assertFalse(SupportQuietRules.allows(true, true, SupportSettings.DEFAULT_IN_APP_NOTIFICATIONS));
    }
}
