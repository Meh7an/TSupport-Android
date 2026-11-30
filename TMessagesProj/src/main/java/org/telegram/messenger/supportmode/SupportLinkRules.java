package org.telegram.messenger.supportmode;

public final class SupportLinkRules {

    private SupportLinkRules() {
    }

    public static boolean refusesTgLink(String first, String second) {
        if ("new".equalsIgnoreCase(first)) {
            return !"contact".equalsIgnoreCase(second);
        }
        if ("contacts".equalsIgnoreCase(first)) {
            return !"new".equalsIgnoreCase(second);
        }
        return "calls".equalsIgnoreCase(first) || "post".equalsIgnoreCase(first);
    }
}
