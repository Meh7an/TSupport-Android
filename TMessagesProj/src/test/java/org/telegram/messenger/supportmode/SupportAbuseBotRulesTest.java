package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportAbuseBotRulesTest {

    @Test
    public void botWithoutPhotoNamedAbuseBotMatches() {
        assertTrue(SupportAbuseBotRules.isAbuseBot(true, false, "AbuseBot"));
    }

    @Test
    public void usernameIsComparedIgnoringCase() {
        assertTrue(SupportAbuseBotRules.isAbuseBot(true, false, "abusebot"));
        assertTrue(SupportAbuseBotRules.isAbuseBot(true, false, "ABUSEBOT"));
    }

    @Test
    public void userThatIsNotABotDoesNotMatch() {
        assertFalse(SupportAbuseBotRules.isAbuseBot(false, false, "AbuseBot"));
    }

    @Test
    public void botWithOwnPhotoDoesNotMatch() {
        assertFalse(SupportAbuseBotRules.isAbuseBot(true, true, "AbuseBot"));
    }

    @Test
    public void otherOrMissingUsernameDoesNotMatch() {
        assertFalse(SupportAbuseBotRules.isAbuseBot(true, false, "AbuseBot2"));
        assertFalse(SupportAbuseBotRules.isAbuseBot(true, false, "Abuse_Bot"));
        assertFalse(SupportAbuseBotRules.isAbuseBot(true, false, ""));
        assertFalse(SupportAbuseBotRules.isAbuseBot(true, false, null));
    }

    @Test
    public void lookalikeLettersDoNotMatch() {
        final char longS = (char) 0x017F;
        assertFalse(SupportAbuseBotRules.isAbuseBot(true, false, "abu" + longS + "ebot"));
    }

    @Test
    public void lightThemeUsesDarkGradientAndWhiteIcon() {
        assertEquals(0xFF4A4A4C, SupportAbuseBotRules.topColor(false));
        assertEquals(0xFF000000, SupportAbuseBotRules.bottomColor(false));
        assertEquals(0xFFFFFFFF, SupportAbuseBotRules.iconColor(false));
    }

    @Test
    public void darkThemeUsesLightGradientAndBlackIcon() {
        assertEquals(0xFFFFFFFF, SupportAbuseBotRules.topColor(true));
        assertEquals(0xFFC7C7CC, SupportAbuseBotRules.bottomColor(true));
        assertEquals(0xFF000000, SupportAbuseBotRules.iconColor(true));
    }
}
