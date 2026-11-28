package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportChatPeriod;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportSettings;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class SupportSettingsActivity extends UniversalFragment
    implements NotificationCenter.NotificationCenterDelegate {

    public static final int ID_SEND_SILENTLY = 1;
    public static final int ID_CHATS_PERIOD = 2;
    public static final int ID_LOAD_MORE = 3;
    public static final int ID_FIX_CHATS_ORDER = 4;
    public static final int ID_SWITCHING = 6;
    public static final int ID_HIDE_KEYBOARD = 7;
    public static final int ID_SWIPE_NEXT = 8;
    private static final int ID_PERIOD_FIRST = 100;
    private static final int ID_SWITCH_FIRST = 200;
    private static final SupportSettings.SwitchBehavior[] SWITCH_BEHAVIORS = {
        SupportSettings.SwitchBehavior.NONE,
        SupportSettings.SwitchBehavior.NEXT,
        SupportSettings.SwitchBehavior.PREVIOUS
    };

    private int highlightItemId;

    public SupportSettingsActivity highlight(int itemId) {
        highlightItemId = itemId;
        return this;
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        getNotificationCenter().addObserver(this, NotificationCenter.dialogsNeedReload);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        getNotificationCenter().removeObserver(this, NotificationCenter.dialogsNeedReload);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.dialogsNeedReload && listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        if (highlightItemId != 0) {
            final int itemId = highlightItemId;
            highlightItemId = 0;
            listView.highlightRow(() -> listView.findPositionByItemId(itemId));
        }
        return fragmentView;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.SupportSettingsTitle);
    }

    private SupportController getSupport() {
        return SupportController.getInstance(currentAccount);
    }

    private SupportSettings getSettings() {
        return getSupport().getSettings();
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final SupportSettings settings = getSettings();
        if (settings == null) {
            return;
        }
        items.add(UItem.asHeader(ID_SWITCHING, getString(R.string.SupportSwitchingHeader)));
        final SupportSettings.SwitchBehavior behavior = settings.getSwitchBehavior();
        for (int i = 0; i < SWITCH_BEHAVIORS.length; i++) {
            items.add(UItem.asRadio(ID_SWITCH_FIRST + i, switchTitle(SWITCH_BEHAVIORS[i])).setChecked(SWITCH_BEHAVIORS[i] == behavior));
        }
        items.add(UItem.asShadow(null));

        items.add(UItem.asCheck(ID_SEND_SILENTLY, getString(R.string.SupportSettingsSendSilently)).setChecked(settings.isSendAllSilently()));
        items.add(UItem.asCheck(ID_HIDE_KEYBOARD, getString(R.string.SupportHideKeyboardTitle)).setChecked(settings.isHideKeyboardOnSwitch()));
        items.add(UItem.asShadow(getString(R.string.SupportHideKeyboardInfo)));

        items.add(UItem.asCheck(ID_SWIPE_NEXT, getString(R.string.SupportSwipeNextTitle)).setChecked(settings.isSwipeToNextChat()));
        items.add(UItem.asShadow(getString(R.string.SupportSwipeNextInfo)));

        items.add(UItem.asCheck(ID_FIX_CHATS_ORDER, getString(R.string.SupportFixOrderTitle)).setChecked(settings.isFixChatsOrder()));
        items.add(UItem.asShadow(getString(R.string.SupportFixOrderInfo)));

        items.add(UItem.asHeader(ID_CHATS_PERIOD, getString(R.string.SupportChatLoadingHeader)));
        final int selected = settings.getChatLoadPeriod();
        for (int i = 0; i < SupportChatPeriod.PERIODS.length; i++) {
            final int period = SupportChatPeriod.PERIODS[i];
            items.add(UItem.asRadio(ID_PERIOD_FIRST + i, periodTitle(period)).setChecked(period == selected));
        }
        items.add(UItem.asShadow(getString(R.string.SupportChatLoadingInfo)));

        final SupportChatPeriod.State state = getSupport().storedChatsState();
        if (state.kind == SupportChatPeriod.Kind.LOADING) {
            items.add(UItem.asButton(ID_LOAD_MORE, getString(R.string.SupportChatLoadingLoading)).setEnabled(false));
            items.add(UItem.asShadow(null));
        } else if (state.isHeld()) {
            final String date = LocaleController.getInstance().getChatFullDate().format(state.holeTimestamp * 1000L);
            items.add(UItem.asButton(ID_LOAD_MORE, getString(R.string.SupportChatLoadingLoadMore)).accent());
            items.add(UItem.asShadow(formatString(R.string.SupportChatLoadingLoadedBackTo, date)));
        }
    }

    private static String switchTitle(SupportSettings.SwitchBehavior behavior) {
        switch (behavior) {
            case NEXT:
                return getString(R.string.SupportSwitchingNext);
            case PREVIOUS:
                return getString(R.string.SupportSwitchingPrevious);
            default:
                return getString(R.string.SupportSwitchingJustSend);
        }
    }

    private static String periodTitle(int period) {
        switch (period) {
            case SupportChatPeriod.DAY:
                return formatPluralString("Days", 1);
            case SupportChatPeriod.WEEK:
                return formatPluralString("Weeks", 1);
            case SupportChatPeriod.MONTH:
                return formatPluralString("Months", 1);
            case SupportChatPeriod.YEAR:
                return formatPluralString("Years", 1);
            default:
                return getString(R.string.SupportChatLoadingAll);
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final SupportSettings settings = getSettings();
        if (settings == null) {
            return;
        }
        if (item.id == ID_SEND_SILENTLY) {
            settings.setSendAllSilently(!settings.isSendAllSilently());
            listView.adapter.update(true);
        } else if (item.id == ID_HIDE_KEYBOARD) {
            settings.setHideKeyboardOnSwitch(!settings.isHideKeyboardOnSwitch());
            listView.adapter.update(true);
        } else if (item.id == ID_SWIPE_NEXT) {
            settings.setSwipeToNextChat(!settings.isSwipeToNextChat());
            listView.adapter.update(true);
        } else if (item.id == ID_FIX_CHATS_ORDER) {
            getSupport().setFixChatsOrder(!settings.isFixChatsOrder());
            listView.adapter.update(true);
        } else if (item.id == ID_LOAD_MORE) {
            final SupportChatPeriod.State state = getSupport().storedChatsState();
            if (state.isHeld()) {
                getSupport().loadMoreChats(state.holeTimestamp);
            }
        } else if (item.id >= ID_SWITCH_FIRST && item.id < ID_SWITCH_FIRST + SWITCH_BEHAVIORS.length) {
            settings.setSwitchBehavior(SWITCH_BEHAVIORS[item.id - ID_SWITCH_FIRST]);
            listView.adapter.update(true);
        } else if (item.id >= ID_PERIOD_FIRST && item.id < ID_PERIOD_FIRST + SupportChatPeriod.PERIODS.length) {
            selectPeriod(settings, SupportChatPeriod.PERIODS[item.id - ID_PERIOD_FIRST]);
        }
    }

    private void selectPeriod(SupportSettings settings, int period) {
        if (period == settings.getChatLoadPeriod()) {
            return;
        }
        final int title;
        final int text;
        final int action;
        switch (SupportChatPeriod.confirmation(period)) {
            case ALL:
                title = R.string.SupportChatLoadingAllTitle;
                text = R.string.SupportChatLoadingAllText;
                action = R.string.SupportChatLoadingAllAction;
                break;
            case YEAR:
                title = R.string.SupportChatLoadingYearTitle;
                text = R.string.SupportChatLoadingYearText;
                action = R.string.SupportChatLoadingLoadAction;
                break;
            case MONTH:
                title = R.string.SupportChatLoadingMonthTitle;
                text = R.string.SupportChatLoadingMonthText;
                action = R.string.SupportChatLoadingLoadAction;
                break;
            default:
                applyPeriod(period);
                return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(getContext())
            .setTitle(getString(title))
            .setMessage(getString(text))
            .setPositiveButton(getString(action), (dialog, which) -> applyPeriod(period))
            .setNegativeButton(getString(R.string.Cancel), null);
        if (period == SupportSettings.ALL_CHATS_LOAD_PERIOD) {
            builder.makeRed(AlertDialog.BUTTON_POSITIVE);
        }
        builder.show();
    }

    private void applyPeriod(int period) {
        getSupport().setChatLoadPeriod(period);
        listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
