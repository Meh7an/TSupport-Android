package org.telegram.messenger.supportmode;

public final class SupportQuietRules {

    private SupportQuietRules() {
    }

    public static boolean allows(boolean stored, boolean support, boolean supportSwitch) {
        return stored && (!support || supportSwitch);
    }
}
