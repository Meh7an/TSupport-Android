package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.View;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.messenger.supportmode.SupportTemplateRepo;
import org.telegram.messenger.supportmode.SupportTemplateRepoChoice;
import org.telegram.messenger.supportmode.SupportTemplatesManager;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.SimpleActionBarDoneButton;
import org.telegram.ui.Cells.CheckBoxCell;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SupportTemplateRepoPickerActivity extends UniversalFragment
    implements NotificationCenter.NotificationCenterDelegate {

    private static final int ID_IMPORT = 1;
    private static final int ID_ENTRY_FIRST = 1000;

    private final SupportTemplateRepo repo;
    private final List<SupportTemplateRepo.Entry> entries;
    private final boolean preselect;
    private final Set<String> selected = new HashSet<>();
    private boolean isImporting;
    private boolean isDestroyed;

    private SimpleActionBarDoneButton importButton;

    public SupportTemplateRepoPickerActivity(SupportTemplateRepo repo, boolean preselect) {
        this.repo = repo;
        this.entries = repo.entries();
        this.preselect = preselect;
    }

    @Override
    protected boolean useSimpleActionBar() {
        return true;
    }

    @Override
    public boolean isSupportEdgeToEdge() {
        return true;
    }

    @Override
    protected RecyclerListView getListViewForSimpleGlass() {
        return listView;
    }

    @Override
    protected CharSequence getTitle() {
        return getString(R.string.SupportTemplatesRepoPickTitle);
    }

    @Override
    public boolean onFragmentCreate() {
        getNotificationCenter().addObserver(this, NotificationCenter.supportTemplatesDidChange);
        final SupportTemplateFiles templates = templates();
        if (preselect && templates != null) {
            final String url = SupportTemplateRepoChoice.preselectedUrl(
                repo, appLanguage(), templates.state().files
            );
            if (url != null) {
                selected.add(url);
            }
        }
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        isDestroyed = true;
        getNotificationCenter().removeObserver(this, NotificationCenter.supportTemplatesDidChange);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.supportTemplatesDidChange && listView != null) {
            listView.adapter.update(true);
            updateImport(true);
        }
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == ID_IMPORT) {
                    importSelected();
                }
            }
        });
        importButton = simpleActionBar.createDoneButton(
            ID_IMPORT, getString(R.string.SupportTemplatesRepoImport)
        );
        updateImport(false);
        return fragmentView;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        final SupportTemplateFiles templates = templates();
        final List<SupportTemplatesManager.FileInfo> files = templates != null
            ? templates.state().files
            : new ArrayList<>();
        dropUnavailable(files);
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesRepoLanguages)));
        addEntries(items, repo.languages, files);
        if (!repo.extras.isEmpty()) {
            items.add(UItem.asHeader(getString(R.string.SupportTemplatesRepoExtras)));
            addEntries(items, repo.extras, files);
        }
        items.add(UItem.asShadow(getString(R.string.SupportTemplatesRepoPickInfo)));
    }

    private void addEntries(
        ArrayList<UItem> items,
        List<SupportTemplateRepo.Entry> group,
        List<SupportTemplatesManager.FileInfo> files
    ) {
        for (SupportTemplateRepo.Entry entry : group) {
            final SupportTemplateRepoChoice.Status status =
                SupportTemplateRepoChoice.status(entry, files);
            final boolean enabled = status == SupportTemplateRepoChoice.Status.AVAILABLE
                && !isImporting;
            final String value = value(entry, status);
            final int id = ID_ENTRY_FIRST + entries.indexOf(entry);
            items.add(UItem.asRoundCheckbox(id, entry.nativeName)
                .setChecked(status == SupportTemplateRepoChoice.Status.IMPORTED
                    || selected.contains(entry.url))
                .setEnabled(enabled)
                .onBind(view -> {
                    final CheckBoxCell cell = (CheckBoxCell) view;
                    cell.getValueTextView().setText(value);
                    cell.setEnabled(enabled);
                }));
        }
    }

    private static String value(
        SupportTemplateRepo.Entry entry,
        SupportTemplateRepoChoice.Status status
    ) {
        switch (status) {
            case IMPORTED:
                return getString(R.string.SupportTemplatesRepoImported);
            case NAME_IN_USE:
                return getString(R.string.SupportTemplatesRepoNameInUse);
            default:
                return entry.name.equals(entry.nativeName) ? "" : entry.name;
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        final int index = item.id - ID_ENTRY_FIRST;
        if (isImporting || !item.enabled || index < 0 || index >= entries.size()) {
            return;
        }
        final String url = entries.get(index).url;
        if (!selected.remove(url)) {
            selected.add(url);
        }
        listView.adapter.update(true);
        updateImport(true);
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private SupportTemplateFiles templates() {
        return SupportController.getInstance(currentAccount).getTemplateFiles();
    }

    private void dropUnavailable(List<SupportTemplatesManager.FileInfo> files) {
        for (SupportTemplateRepo.Entry entry : entries) {
            if (SupportTemplateRepoChoice.status(entry, files)
                != SupportTemplateRepoChoice.Status.AVAILABLE) {
                selected.remove(entry.url);
            }
        }
    }

    private void updateImport(boolean animated) {
        if (importButton != null) {
            importButton.setActive(!selected.isEmpty() && !isImporting, animated);
        }
    }

    private void importSelected() {
        final SupportTemplateFiles templates = templates();
        if (isImporting || templates == null || selected.isEmpty()) {
            return;
        }
        final List<SupportTemplateRepo.Entry> chosen = new ArrayList<>();
        for (SupportTemplateRepo.Entry entry : entries) {
            if (selected.contains(entry.url)) {
                chosen.add(entry);
            }
        }
        setImporting(true);
        templates.importFromRepo(chosen, (failures, result) -> {
            if (isDestroyed) {
                return;
            }
            selected.clear();
            setImporting(false);
            SupportTemplatesTexts.showRepoResult(this, failures, result);
        });
    }

    private void setImporting(boolean importing) {
        isImporting = importing;
        importButton.setLoading(importing, true);
        updateImport(true);
        listView.adapter.update(true);
    }

    private static String appLanguage() {
        final LocaleController.LocaleInfo info =
            LocaleController.getInstance().getCurrentLocaleInfo();
        if (info == null) {
            return "";
        }
        final String base = info.getBaseLangCode();
        return base.isEmpty() ? info.getLangCode() : base;
    }
}
