package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportKeyCombo;
import org.telegram.messenger.supportmode.SupportShortcutAction;
import org.telegram.messenger.supportmode.SupportShortcuts;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SupportShortcutsActivity extends UniversalFragment
    implements NotificationCenter.NotificationCenterDelegate {

    private static final int ID_RESET = 1;
    private static final int ID_FIXED_DONE = 2;
    private static final int ID_FIXED_PREVIEW = 3;
    private static final int ID_FIXED_TEMPLATES = 4;
    private static final int ID_ACTION_FIRST = 100;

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
        return getString(R.string.SupportShortcutsTitle);
    }

    private SupportController getSupport() {
        return SupportController.getInstance(currentAccount);
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final List<SupportShortcuts.KeyOverride> overrides = getSupport().shortcutOverrides();
        final SupportShortcutAction[] actions = SupportShortcutAction.values();
        for (int i = 0; i < actions.length; i++) {
            items.add(UItem.asButton(
                ID_ACTION_FIRST + i,
                SupportShortcutTexts.title(actions[i]),
                SupportShortcutTexts.combos(SupportShortcuts.combos(actions[i], overrides))
            ));
        }
        items.add(UItem.asShadow(null));

        final boolean sendByEnter = MessagesController.getGlobalMainSettings().getBoolean("send_by_enter", false);
        final SupportKeyCombo done = new SupportKeyCombo(
            SupportKeyCombo.RETURN,
            sendByEnter ? 0 : SupportKeyCombo.CONTROL
        );
        items.add(UItem.asHeader(getString(R.string.SupportShortcutsFixedHeader)));
        items.add(UItem.asButton(ID_FIXED_DONE, getString(R.string.SupportShortcutsDoneNext),
            SupportShortcutTexts.combo(done)));
        items.add(UItem.asButton(ID_FIXED_PREVIEW, getString(R.string.SupportShortcutsOpenFromPreview),
            SupportShortcutTexts.combo(new SupportKeyCombo(SupportKeyCombo.RETURN, 0))));
        items.add(UItem.asButton(ID_FIXED_TEMPLATES, getString(R.string.SupportShortcutsOpenTemplates),
            SupportShortcutTexts.combo(new SupportKeyCombo(SupportKeyCombo.TAB, 0))));
        items.add(UItem.asShadow(getString(R.string.SupportShortcutsFixedInfo)));

        items.add(UItem.asButton(ID_RESET, getString(R.string.SupportShortcutsResetToDefaults))
            .red()
            .setEnabled(!overrides.isEmpty()));
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final SupportShortcutAction[] actions = SupportShortcutAction.values();
        if (item.id >= ID_ACTION_FIRST && item.id - ID_ACTION_FIRST < actions.length) {
            presentFragment(new SupportShortcutSlotsActivity(actions[item.id - ID_ACTION_FIRST]));
        } else if (item.id == ID_RESET && !getSupport().shortcutOverrides().isEmpty()) {
            confirmReset();
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void confirmReset() {
        if (getParentActivity() == null) {
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity(), getResourceProvider());
        builder.setMessage(getString(R.string.SupportShortcutsResetText));
        builder.setNegativeButton(getString(R.string.Cancel), null);
        builder.setPositiveButton(getString(R.string.SupportShortcutsResetAction), (dialog, which) ->
            getSupport().setShortcutOverrides(Collections.emptyList())
        );
        final AlertDialog dialog = builder.create();
        showDialog(dialog);
        dialog.makeRed(DialogInterface.BUTTON_POSITIVE);
    }
}
