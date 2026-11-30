package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportLinkRulesTest {

    @Test
    public void newGroupChannelAndComposeLinksAreRefused() {
        assertTrue(SupportLinkRules.refusesTgLink("new", "group"));
        assertTrue(SupportLinkRules.refusesTgLink("new", "channel"));
        assertTrue(SupportLinkRules.refusesTgLink("new", null));
        assertTrue(SupportLinkRules.refusesTgLink("NEW", "Group"));
    }

    @Test
    public void newContactLinkStays() {
        assertFalse(SupportLinkRules.refusesTgLink("new", "contact"));
        assertFalse(SupportLinkRules.refusesTgLink("New", "CONTACT"));
    }

    @Test
    public void contactsLinksAreRefusedExceptNewContact() {
        assertTrue(SupportLinkRules.refusesTgLink("contacts", null));
        assertTrue(SupportLinkRules.refusesTgLink("contacts", "search"));
        assertTrue(SupportLinkRules.refusesTgLink("contacts", "sort"));
        assertTrue(SupportLinkRules.refusesTgLink("contacts", "invite"));
        assertFalse(SupportLinkRules.refusesTgLink("contacts", "new"));
        assertFalse(SupportLinkRules.refusesTgLink("Contacts", "NEW"));
    }

    @Test
    public void callsLinksAreRefused() {
        assertTrue(SupportLinkRules.refusesTgLink("calls", null));
        assertTrue(SupportLinkRules.refusesTgLink("calls", "start-call"));
        assertTrue(SupportLinkRules.refusesTgLink("Calls", "START-CALL"));
        assertFalse(SupportLinkRules.refusesTgLink("call", null));
    }

    @Test
    public void storyPostingLinksAreRefused() {
        assertTrue(SupportLinkRules.refusesTgLink("post", null));
        assertTrue(SupportLinkRules.refusesTgLink("post", "video"));
        assertTrue(SupportLinkRules.refusesTgLink("Post", "LIVE"));
        assertFalse(SupportLinkRules.refusesTgLink("posts", null));
    }

    @Test
    public void starsGiftAndColorSettingsLinksAreRefused() {
        assertTrue(SupportLinkRules.refusesSettingsLink("stars", null));
        assertTrue(SupportLinkRules.refusesSettingsLink("stars", "top-up"));
        assertTrue(SupportLinkRules.refusesSettingsLink("Stars", "EARN"));
        assertTrue(SupportLinkRules.refusesSettingsLink("send-gift", null));
        assertTrue(SupportLinkRules.refusesSettingsLink("send-gift", "self"));
        assertTrue(SupportLinkRules.refusesSettingsLink("appearance", "your-color"));
        assertTrue(SupportLinkRules.refusesSettingsLink("Appearance", "COLOR"));
    }

    @Test
    public void otherSettingsLinksStay() {
        assertFalse(SupportLinkRules.refusesSettingsLink("premium", null));
        assertFalse(SupportLinkRules.refusesSettingsLink("business", "do-not-hide-ads"));
        assertFalse(SupportLinkRules.refusesSettingsLink("appearance", null));
        assertFalse(SupportLinkRules.refusesSettingsLink("appearance", "themes"));
        assertFalse(SupportLinkRules.refusesSettingsLink("my-profile", null));
        assertFalse(SupportLinkRules.refusesSettingsLink(null, null));
    }

    @Test
    public void otherLinksStay() {
        assertFalse(SupportLinkRules.refusesTgLink("settings", null));
        assertFalse(SupportLinkRules.refusesTgLink("resolve", null));
        assertFalse(SupportLinkRules.refusesTgLink("addcontact", null));
        assertFalse(SupportLinkRules.refusesTgLink(null, null));
    }
}
