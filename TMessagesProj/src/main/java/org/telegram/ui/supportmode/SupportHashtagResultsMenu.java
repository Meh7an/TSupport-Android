package org.telegram.ui.supportmode;

import android.view.View;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ItemOptions;

public final class SupportHashtagResultsMenu {

    private SupportHashtagResultsMenu() {
    }

    public static boolean applies(int account, int chatMode, int searchType) {
        return chatMode == ChatActivity.MODE_SEARCH
            && searchType == ChatActivity.SEARCH_MY_MESSAGES
            && SupportController.getInstance(account).isActive();
    }

    public static boolean show(ChatActivity chat, View view, Object item) {
        if (!(item instanceof MessageObject)) {
            return false;
        }
        final SupportController support = SupportController.getInstance(chat.getCurrentAccount());
        final boolean all = support.showsAllSearchResults();
        final String text = LocaleController.getString(
            all ? R.string.SupportSearchOnePerChat : R.string.SupportSearchAllMessages
        );
        ItemOptions.makeOptions(chat, view)
            .add(text, () -> {
                support.setAllSearchResults(!all);
                FileLog.d("SupportHashtagResultsMenu account " + chat.getCurrentAccount()
                    + " all results " + !all);
                chat.reloadSupportHashtagSearch();
            })
            .show();
        return true;
    }
}
