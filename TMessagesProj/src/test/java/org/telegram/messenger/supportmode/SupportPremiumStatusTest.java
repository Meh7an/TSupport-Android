package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportPremiumStatusTest {

    private static final String ACTIVE_STATUS = "Your Premium Subscription is active. \n"
        + "Extension date is 02.12.2026.\nManage in Premium Bot.";
    private static final String TERMS_STATUS =
        "By subscribing to Telegram Premium you agree to the Terms of Service.";

    @Test
    public void dateInStatusCounts() {
        assertTrue(SupportPremiumStatus.hasExpiryDate(ACTIVE_STATUS));
        assertTrue(SupportPremiumStatus.hasExpiryDate("Until 2/12/26"));
    }

    @Test
    public void statusWithoutDateDoesNotCount() {
        assertFalse(SupportPremiumStatus.hasExpiryDate(""));
        assertFalse(SupportPremiumStatus.hasExpiryDate(TERMS_STATUS));
        assertFalse(SupportPremiumStatus.hasExpiryDate("Your Premium Subscription is active."));
        assertFalse(SupportPremiumStatus.hasExpiryDate(null));
    }

    @Test
    public void beforeAnyStatusFollowsTheServer() {
        final SupportPremiumStatus status = new SupportPremiumStatus(new MapStore());

        assertFalse(status.isPremium(false));
        assertTrue(status.isPremium(true));
    }

    @Test
    public void dateMakesPremiumWithoutServerFlag() {
        final SupportPremiumStatus status = new SupportPremiumStatus(new MapStore());

        assertTrue(status.update(ACTIVE_STATUS));
        assertTrue(status.isFromStatus());
        assertTrue(status.isPremium(false));
    }

    @Test
    public void losingTheDateRemovesPremiumWithoutServerFlag() {
        final SupportPremiumStatus status = new SupportPremiumStatus(new MapStore());
        status.update(ACTIVE_STATUS);

        assertTrue(status.update(TERMS_STATUS));
        assertFalse(status.isPremium(false));
    }

    @Test
    public void refreshWithoutDateKeepsServerFlag() {
        final SupportPremiumStatus status = new SupportPremiumStatus(new MapStore());
        status.update(ACTIVE_STATUS);

        status.update(TERMS_STATUS);

        assertTrue(status.isPremium(true));
    }

    @Test
    public void sameStatusReportsNoChange() {
        final SupportPremiumStatus status = new SupportPremiumStatus(new MapStore());

        assertFalse(status.update(TERMS_STATUS));
        assertTrue(status.update(ACTIVE_STATUS));
        assertFalse(status.update("Until 2/12/26"));
    }

    @Test
    public void derivedValueIsRememberedAcrossLaunches() {
        final MapStore store = new MapStore();
        new SupportPremiumStatus(store).update(ACTIVE_STATUS);

        assertEquals(true, store.values.get(SupportPremiumStatus.KEY_PREMIUM_FROM_STATUS));
        assertTrue(new SupportPremiumStatus(store).isPremium(false));
    }
}
