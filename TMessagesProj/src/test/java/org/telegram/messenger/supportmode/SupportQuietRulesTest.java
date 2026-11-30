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
    public void profilePhotosHideOnlyOnSupportWithTheSwitchOn() {
        assertTrue(SupportQuietRules.hidesProfilePhotos(true, true));
        assertFalse(SupportQuietRules.hidesProfilePhotos(true, false));
        assertFalse(SupportQuietRules.hidesProfilePhotos(false, true));
        assertFalse(SupportQuietRules.hidesProfilePhotos(false, false));
    }

    @Test
    public void profilePhotosShownByDefault() {
        assertFalse(SupportQuietRules.hidesProfilePhotos(true, SupportSettings.DEFAULT_HIDE_PROFILE_PHOTOS));
    }

    @Test
    public void abuseBotAvatarIgnoresHiddenPhotos() {
        assertTrue(SupportQuietRules.hidesProfilePhotos(true, true));
        assertTrue(SupportAbuseBotRules.isAbuseBot(true, false, "AbuseBot"));
        assertFalse(SupportAbuseBotRules.isAbuseBot(true, true, "AbuseBot"));
    }

    @Test
    public void quietByDefaultOnSupport() {
        assertFalse(SupportQuietRules.allows(true, true, SupportSettings.DEFAULT_AUTOMATIC_MEDIA_DOWNLOAD));
        assertFalse(SupportQuietRules.allows(true, true, SupportSettings.DEFAULT_IN_APP_NOTIFICATIONS));
    }
}
