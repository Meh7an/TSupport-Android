package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportKeyCombo;
import org.telegram.messenger.supportmode.SupportShortcutAction;
import org.telegram.messenger.supportmode.SupportShortcuts;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.List;

public class SupportShortcutSlotsActivity extends UniversalFragment
    implements NotificationCenter.NotificationCenterDelegate {

    private static final int ID_SLOT_FIRST = 1;

    private final SupportShortcutAction action;

    public SupportShortcutSlotsActivity(SupportShortcutAction action) {
        this.action = action;
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean onFragmentCreate() {
        getNotificationCenter().addObserver(this, NotificationCenter.supportSettingsDidChange);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        getNotificationCenter().removeObserver(this, NotificationCenter.supportSettingsDidChange);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.supportSettingsDidChange && listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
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
        return SupportShortcutTexts.title(action);
    }

    private List<SupportKeyCombo> combos() {
        return SupportShortcuts.combos(action, SupportController.getInstance(currentAccount).shortcutOverrides());
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final List<SupportKeyCombo> combos = combos();
        for (int slot = 0; slot < SupportShortcutAction.MAX_COMBOS; slot++) {
            final String title = getString(slot == 0 ? R.string.SupportShortcutsFirstKey : R.string.SupportShortcutsSecondKey);
            final String value = slot < combos.size()
                ? SupportShortcutTexts.combo(combos.get(slot))
                : getString(R.string.SupportShortcutsNotSet);
            items.add(UItem.asButton(ID_SLOT_FIRST + slot, title, value));
        }
        items.add(UItem.asShadow(getString(R.string.SupportShortcutsSlotsInfo)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final int slot = item.id - ID_SLOT_FIRST;
        if (slot >= 0 && slot < SupportShortcutAction.MAX_COMBOS) {
            SupportShortcutRecorder.show(this, action, slot, slot < combos().size());
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
