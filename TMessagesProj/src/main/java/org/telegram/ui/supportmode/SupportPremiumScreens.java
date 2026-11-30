package org.telegram.ui.supportmode;

import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportPremiumRules;
import org.telegram.ui.PremiumPreviewFragment;

import java.util.ArrayList;

public final class SupportPremiumScreens {

    private SupportPremiumScreens() {
    }

    public static void trimBusinessFeatures(int account, ArrayList<PremiumPreviewFragment.PremiumFeatureData> features, boolean additional) {
        if (!SupportController.getInstance(account).blocksPremiumOffers()) {
            return;
        }
        features.removeIf(feature -> !SupportPremiumRules.keepsBusinessFeature(feature.type, additional));
    }
}
