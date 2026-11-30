package org.telegram.ui.supportmode;

import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportTrimRules;
import org.telegram.ui.ProfileActivity;

public final class SupportSettingsSearch {

    private SupportSettingsSearch() {
    }

    public static ProfileActivity.SearchAdapter.SearchResult[] trim(int account, ProfileActivity.SearchAdapter.SearchResult[] results) {
        if (!SupportController.getInstance(account).isActive()) {
            return results;
        }
        for (int i = 0; i < results.length; i++) {
            if (results[i] != null && SupportTrimRules.hidesSearchResult(results[i].guid)) {
                results[i] = null;
            }
        }
        return results;
    }
}
