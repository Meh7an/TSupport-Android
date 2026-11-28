package org.telegram.messenger.supportmode;

import java.util.Random;

public final class SupportClaimStore {

    public static final String KEY_INSTALLATION_TAG = "supportInstallationTag";

    private final SupportSettings.Store store;
    private final Random random;

    public SupportClaimStore(SupportSettings.Store store, Random random) {
        this.store = store;
        this.random = random;
    }

    public synchronized long installationTag() {
        final Long stored = readTag();
        if (stored != null) {
            return stored;
        }
        long value = random.nextLong();
        while (SupportClaimText.ownTag(value) == 0) {
            value = random.nextLong();
        }
        store.putString(KEY_INSTALLATION_TAG, Long.toString(value));
        return value;
    }

    private Long readTag() {
        try {
            final String text = store.getString(KEY_INSTALLATION_TAG, null);
            if (text == null) {
                return null;
            }
            final long value = Long.parseLong(text);
            return SupportClaimText.ownTag(value) == 0 ? null : value;
        } catch (ClassCastException | NumberFormatException e) {
            return null;
        }
    }
}
