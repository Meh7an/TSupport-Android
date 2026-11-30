package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;
import static org.telegram.ui.Components.Premium.LimitReachedBottomSheet.TYPE_ACCOUNTS;

import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.supportmode.SupportTrimRules;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.IconBackgroundColors;
import org.telegram.ui.Components.Premium.LimitReachedBottomSheet;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.LoginActivity;
import org.telegram.ui.LogoutActivity;
import org.telegram.ui.NewContactBottomSheet;
import org.telegram.ui.SettingsActivity;

import java.util.ArrayList;
import java.util.function.Consumer;

public final class SupportSettingsRows {

    public static final int ID_ADD_CONTACT = 29;
    public static final int ID_ADD_ACCOUNT = 30;
    public static final int ID_LOG_OUT = 31;

    private static final int ID_ACCOUNT = 1;

    private SupportSettingsRows() {
    }

    public static void trim(ArrayList<UItem> items) {
        SupportTrimRules.dropRows(items, SupportSettingsRows::isHiddenRow, SupportSettingsRows::isGap);
        addAccountRow(items);
        replaceAccountRow(items);
        items.add(items.size() - 1, UItem.asShadow(null));
        items.add(items.size() - 1, UItem.asButton(ID_LOG_OUT, R.drawable.msg_leave, getString(R.string.LogOut)).red());
    }

    public static boolean onClick(BaseFragment fragment, UItem item, Consumer<BaseFragment> present) {
        if (item.id == ID_ADD_CONTACT && item.instanceOf(SettingsActivity.SettingCell.Factory.class)) {
            new NewContactBottomSheet(fragment, fragment.getContext()).show();
            return true;
        }
        if (item.viewType != UniversalAdapter.VIEW_TYPE_TEXT) {
            return false;
        }
        if (item.id == ID_ADD_ACCOUNT) {
            openAddAccount(fragment);
            return true;
        }
        if (item.id == ID_LOG_OUT) {
            present.accept(new LogoutActivity());
            return true;
        }
        return false;
    }

    private static boolean isHiddenRow(UItem item) {
        return item.instanceOf(SettingsActivity.SettingCell.Factory.class) && SupportTrimRules.hidesSettingsRow(item.id);
    }

    private static boolean isGap(UItem item) {
        return item.viewType == UniversalAdapter.VIEW_TYPE_SHADOW || item.viewType == UniversalAdapter.VIEW_TYPE_CUSTOM_SHADOW;
    }

    private static void addAccountRow(ArrayList<UItem> items) {
        final UItem addAccount = UItem.asButton(ID_ADD_ACCOUNT, R.drawable.outline_add_account, getString(R.string.AddAccount)).accent();
        int lastAccount = -1;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).instanceOf(SettingsActivity.AccountCell.Factory.class)) {
                lastAccount = i;
            }
        }
        if (lastAccount >= 0) {
            items.add(lastAccount + 1, addAccount);
            return;
        }
        final int account = indexOfAccountRow(items);
        if (account < 0) {
            return;
        }
        items.add(account, UItem.asShadow(null));
        items.add(account, addAccount);
        items.add(account, UItem.asHeader(getString(R.string.SettingsAccounts)));
    }

    private static void replaceAccountRow(ArrayList<UItem> items) {
        final int account = indexOfAccountRow(items);
        if (account < 0) {
            return;
        }
        items.set(account, SettingsActivity.SettingCell.Factory.of(
            ID_ADD_CONTACT, IconBackgroundColors.BLUE.top, IconBackgroundColors.BLUE.bottom, R.drawable.settings_account, getString(R.string.AddContactTitle)
        ));
    }

    private static int indexOfAccountRow(ArrayList<UItem> items) {
        for (int i = 0; i < items.size(); i++) {
            final UItem item = items.get(i);
            if (item.id == ID_ACCOUNT && item.instanceOf(SettingsActivity.SettingCell.Factory.class)) {
                return i;
            }
        }
        return -1;
    }

    private static void openAddAccount(BaseFragment fragment) {
        int freeAccounts = 0;
        Integer availableAccount = null;
        for (int a = UserConfig.MAX_ACCOUNT_COUNT - 1; a >= 0; a--) {
            if (!UserConfig.getInstance(a).isClientActivated()) {
                freeAccounts++;
                if (availableAccount == null) {
                    availableAccount = a;
                }
            }
        }
        if (!UserConfig.hasPremiumOnAccounts()) {
            freeAccounts -= (UserConfig.MAX_ACCOUNT_COUNT - UserConfig.MAX_ACCOUNT_DEFAULT_COUNT);
        }
        if (freeAccounts > 0 && availableAccount != null) {
            fragment.presentFragment(new LoginActivity(availableAccount));
        } else if (!UserConfig.hasPremiumOnAccounts()) {
            fragment.showDialog(new LimitReachedBottomSheet(fragment, fragment.getContext(), TYPE_ACCOUNTS, fragment.getCurrentAccount(), null));
        }
    }
}
