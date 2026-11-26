package org.telegram.messenger.supportmode;

public final class SupportPhone {

    private static final String PREFIX = "424";

    private SupportPhone() {
    }

    public static boolean isSupportPhone(String phone) {
        return phone != null && phone.startsWith(PREFIX);
    }
}
