package org.telegram.messenger.supportmode;

import java.util.Collection;

public final class SupportSuggestionRules {

    private static final String[] KEPT_SUGGESTIONS = {
        "VALIDATE_PASSWORD", "SETUP_PASSWORD", "SETUP_LOGIN_EMAIL", "SETUP_LOGIN_EMAIL_NOSKIP"
    };

    private SupportSuggestionRules() {
    }

    public static boolean keeps(String suggestion) {
        for (String kept : KEPT_SUGGESTIONS) {
            if (kept.equals(suggestion)) {
                return true;
            }
        }
        return false;
    }

    public static boolean trim(Collection<String> suggestions) {
        if (suggestions == null) {
            return false;
        }
        return suggestions.removeIf(suggestion -> !keeps(suggestion));
    }
}
