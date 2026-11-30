package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportLinkRules;
import org.telegram.ui.Components.BulletinFactory;

public final class SupportLinks {

    private SupportLinks() {
    }

    public static boolean refusesTgLink(int account, String first, String second) {
        return SupportController.getInstance(account).isActive() && SupportLinkRules.refusesTgLink(first, second);
    }

    public static boolean refusesSettingsLink(int account, String first, String second) {
        return SupportController.getInstance(account).blocksPremiumOffers() && SupportLinkRules.refusesSettingsLink(first, second);
    }

    public static boolean refusesWalletLink(int account) {
        if (!SupportController.getInstance(account).isActive()) {
            return false;
        }
        BulletinFactory.global().createSimpleBulletin(R.raw.info, getString(R.string.SupportWalletUnavailable)).show();
        return true;
    }
}
