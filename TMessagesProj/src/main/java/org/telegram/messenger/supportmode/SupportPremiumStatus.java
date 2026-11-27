package org.telegram.messenger.supportmode;

import java.util.regex.Pattern;

public final class SupportPremiumStatus {

    public static final String KEY_PREMIUM_FROM_STATUS = "supportPremiumFromStatus";

    private static final Pattern EXPIRY_DATE =
        Pattern.compile("\\b\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}\\b");

    private final SupportSettings.Store store;
    private volatile boolean fromStatus;

    public SupportPremiumStatus(SupportSettings.Store store) {
        this.store = store;
        fromStatus = store.getBoolean(KEY_PREMIUM_FROM_STATUS, false);
    }

    public static boolean hasExpiryDate(String status) {
        return status != null && EXPIRY_DATE.matcher(status).find();
    }

    public boolean isPremium(boolean serverPremium) {
        return serverPremium || fromStatus;
    }

    public boolean isFromStatus() {
        return fromStatus;
    }

    public synchronized boolean update(String status) {
        final boolean value = hasExpiryDate(status);
        if (value == fromStatus) {
            return false;
        }
        fromStatus = value;
        store.putBoolean(KEY_PREMIUM_FROM_STATUS, value);
        return true;
    }
}
