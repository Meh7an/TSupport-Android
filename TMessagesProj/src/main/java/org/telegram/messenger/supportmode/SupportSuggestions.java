package org.telegram.messenger.supportmode;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;

public final class SupportSuggestions {

    private SupportSuggestions() {
    }

    public static boolean trim(int account) {
        if (!SupportController.getInstance(account).isActive()) {
            return false;
        }
        final MessagesController controller = MessagesController.getInstance(account);
        boolean changed = SupportSuggestionRules.trim(controller.pendingSuggestions);
        if (controller.customPendingSuggestion != null) {
            controller.customPendingSuggestion = null;
            changed = true;
        }
        return changed;
    }

    public static void trimStored(int account) {
        if (!trim(account)) {
            return;
        }
        final MessagesController controller = MessagesController.getInstance(account);
        controller.getMainSettings().edit().putStringSet("pendingSuggestions", controller.pendingSuggestions).apply();
        NotificationCenter.getInstance(account).postNotificationName(NotificationCenter.newSuggestionsAvailable);
    }
}
