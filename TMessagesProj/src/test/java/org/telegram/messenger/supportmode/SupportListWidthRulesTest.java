package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportListWidthRulesTest {

    @Test
    public void maximumLeavesRoomForTheChat() {
        assertEquals(340, SupportListWidthRules.maxWidth(720), 0);
        assertEquals(420, SupportListWidthRules.maxWidth(800), 0);
    }

    @Test
    public void maximumIsCappedOnWideWindows() {
        assertEquals(540, SupportListWidthRules.maxWidth(1600), 0);
        assertEquals(540, SupportListWidthRules.maxWidth(920), 0);
    }

    @Test
    public void resizableOnlyWhenMaximumReachesMinimum() {
        assertTrue(SupportListWidthRules.isResizable(640));
        assertTrue(SupportListWidthRules.isResizable(720));
        assertFalse(SupportListWidthRules.isResizable(639.5f));
        assertFalse(SupportListWidthRules.isResizable(600));
    }

    @Test
    public void clampRaisesNarrowWidthsToMinimum() {
        assertEquals(260, SupportListWidthRules.clamp(100, 1600), 0);
        assertEquals(260, SupportListWidthRules.clamp(259.9f, 720), 0);
    }

    @Test
    public void clampLowersWideWidthsToMaximum() {
        assertEquals(340, SupportListWidthRules.clamp(500, 720), 0);
        assertEquals(540, SupportListWidthRules.clamp(560, 1600), 0);
    }

    @Test
    public void clampKeepsWidthsInsideLimitsRoundedDown() {
        assertEquals(300, SupportListWidthRules.clamp(300, 720), 0);
        assertEquals(412, SupportListWidthRules.clamp(412.8f, 1600), 0);
    }

    @Test
    public void widthSavedInLandscapeComesOutNarrowerInPortrait() {
        final float saved = SupportListWidthRules.clamp(480, 1600);
        assertEquals(480, saved, 0);
        assertEquals(340, SupportListWidthRules.clamp(saved, 720), 0);
    }
}
