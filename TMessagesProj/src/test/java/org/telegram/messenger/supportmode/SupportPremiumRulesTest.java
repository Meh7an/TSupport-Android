package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.ui.PremiumPreviewFragment;

public class SupportPremiumRulesTest {

    @Test
    public void supportAccountsShowBadgesWhateverTheConfigSays() {
        assertTrue(SupportPremiumRules.showsPremiumBadges(true, true));
        assertTrue(SupportPremiumRules.showsPremiumBadges(true, false));
    }

    @Test
    public void ordinaryAccountsFollowTheConfig() {
        assertTrue(SupportPremiumRules.showsPremiumBadges(false, false));
        assertFalse(SupportPremiumRules.showsPremiumBadges(false, true));
    }

    @Test
    public void businessFeaturesKeepOnlyQuickRepliesAndChatLinks() {
        assertTrue(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_QUICK_REPLIES, false));
        assertTrue(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_CHAT_LINKS, false));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_LOCATION, false));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_OPENING_HOURS, false));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_GREETING_MESSAGES, false));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_AWAY_MESSAGES, false));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_CHATBOTS, false));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_INTRO, false));
    }

    @Test
    public void moreBusinessFeaturesKeepOnlyFolderTags() {
        assertTrue(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_FOLDER_TAGS, true));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_EMOJI_STATUS, true));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_STORIES, true));
    }

    @Test
    public void listsDoNotShareKeptFeatures() {
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_FOLDER_TAGS, false));
        assertFalse(SupportPremiumRules.keepsBusinessFeature(PremiumPreviewFragment.PREMIUM_FEATURE_BUSINESS_QUICK_REPLIES, true));
    }
}
