package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportSettings;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class SupportSettingsActivity extends UniversalFragment {

    public static final int ID_SEND_SILENTLY = 1;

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

    private SupportSettings getSettings() {
        return SupportController.getInstance(currentAccount).getSettings();
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final SupportSettings settings = getSettings();
        if (settings == null) {
            return;
        }
        items.add(UItem.asCheck(ID_SEND_SILENTLY, getString(R.string.SupportSettingsSendSilently)).setChecked(settings.isSendAllSilently()));
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final SupportSettings settings = getSettings();
        if (settings == null || item.id != ID_SEND_SILENTLY) {
            return;
        }
        settings.setSendAllSilently(!settings.isSendAllSilently());
        listView.adapter.update(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }
}
