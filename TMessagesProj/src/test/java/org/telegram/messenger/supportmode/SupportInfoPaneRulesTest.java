package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

public class SupportInfoPaneRulesTest {

    @Before
    public void setUp() {
        SupportInfoPaneRules.reset();
    }

    @Test
    public void paneStartsClosed() {
        assertFalse(SupportInfoPaneRules.isOpen());
    }

    @Test
    public void toggleOpensAndCloses() {
        SupportInfoPaneRules.toggle();
        assertTrue(SupportInfoPaneRules.isOpen());
        SupportInfoPaneRules.toggle();
        assertFalse(SupportInfoPaneRules.isOpen());
    }

    @Test
    public void columnFitsFromPanePlusMinimumChatWidth() {
        assertTrue(SupportInfoPaneRules.fits(700));
        assertTrue(SupportInfoPaneRules.fits(1040));
        assertFalse(SupportInfoPaneRules.fits(699.5f));
        assertFalse(SupportInfoPaneRules.fits(400));
    }

    @Test
    public void wholePeerChatQualifies() {
        assertTrue(SupportInfoPaneRules.isWholePeer(true, false, false, false, false));
    }

    @Test
    public void otherChatKindsDoNotQualify() {
        assertFalse(SupportInfoPaneRules.isWholePeer(false, false, false, false, false));
        assertFalse(SupportInfoPaneRules.isWholePeer(true, true, false, false, false));
        assertFalse(SupportInfoPaneRules.isWholePeer(true, false, true, false, false));
        assertFalse(SupportInfoPaneRules.isWholePeer(true, false, false, true, false));
        assertFalse(SupportInfoPaneRules.isWholePeer(true, false, false, false, true));
    }

    @Test
    public void paneShowsOnlyWhenOpenQualifyingAndFitting() {
        assertFalse(SupportInfoPaneRules.shows(true, true));
        SupportInfoPaneRules.toggle();
        assertTrue(SupportInfoPaneRules.shows(true, true));
        assertFalse(SupportInfoPaneRules.shows(false, true));
        assertFalse(SupportInfoPaneRules.shows(true, false));
    }

    @Test
    public void openStateOutlivesUnavailableChats() {
        SupportInfoPaneRules.toggle();
        assertFalse(SupportInfoPaneRules.shows(true, false));
        assertTrue(SupportInfoPaneRules.shows(true, true));
    }
}
