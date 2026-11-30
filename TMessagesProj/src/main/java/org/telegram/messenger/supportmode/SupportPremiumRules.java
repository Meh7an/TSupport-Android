package org.telegram.messenger.supportmode;

public final class SupportPremiumRules {

    private static final int FEATURE_BUSINESS_QUICK_REPLIES = 31;
    private static final int FEATURE_FOLDER_TAGS = 35;
    private static final int FEATURE_BUSINESS_CHAT_LINKS = 37;

    private SupportPremiumRules() {
    }

    public static boolean showsPremiumBadges(boolean support, boolean premiumFeaturesBlocked) {
        return support || !premiumFeaturesBlocked;
    }

    public static boolean keepsBusinessFeature(int type, boolean additional) {
        if (additional) {
            return type == FEATURE_FOLDER_TAGS;
        }
        return type == FEATURE_BUSINESS_QUICK_REPLIES || type == FEATURE_BUSINESS_CHAT_LINKS;
    }
}
