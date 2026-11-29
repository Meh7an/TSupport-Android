package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.formatPluralString;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import android.widget.EditText;

import org.telegram.messenger.FileLog;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.messenger.supportmode.SupportTemplatesListEntry;
import org.telegram.messenger.supportmode.SupportTemplatesListSearch;
import org.telegram.messenger.supportmode.SupportTemplatesManager;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.SimpleActionBarMenuItem;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SupportTemplatesListActivity extends UniversalFragment
    implements NotificationCenter.NotificationCenterDelegate {

    private static final int ID_RESTORE_DEFAULTS = 1;
    private static final int ID_NEW_TEMPLATE = 2;
    private static final int ID_FILE_NAME = 3;
    private static final int ID_FILE_URL = 4;
    private static final int ID_EXPORT = 5;
    private static final int ID_TEMPLATE_FIRST = 1000;
    private static final int REQUEST_EXPORT = 4251;
    private static final String EXPORT_MIME_TYPE = "text/plain";
    private static final String OWN_EXPORT_NAME = "tl_my_templates.txt";

    private String fileName;
    private SimpleActionBarMenuItem exportItem;
    private List<SupportTemplatesListEntry> entries = Collections.emptyList();
    private SupportTemplatesListSearch search = new SupportTemplatesListSearch(entries);
    private final List<SupportTemplatesListEntry> shown = new ArrayList<>();
    private int loadedRevision = -1;
    private boolean isSearchActive;
    private String query = "";

    private SupportTemplatesListActivity(String fileName) {
        this.fileName = fileName;
    }

    public static SupportTemplatesListActivity forFile(String fileName) {
        return new SupportTemplatesListActivity(fileName);
    }

    public static SupportTemplatesListActivity forOwn() {
        return new SupportTemplatesListActivity(null);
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
    public boolean onFragmentCreate() {
        getNotificationCenter().addObserver(this, NotificationCenter.supportTemplatesDidChange);
        return super.onFragmentCreate();
    }

    @Override
    public void onFragmentDestroy() {
        getNotificationCenter().removeObserver(this, NotificationCenter.supportTemplatesDidChange);
        super.onFragmentDestroy();
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.supportTemplatesDidChange && listView != null) {
            listView.adapter.update(true);
        }
    }

    @Override
    protected CharSequence getTitle() {
        return fileName != null ? fileName : getString(R.string.SupportTemplatesMyTemplates);
    }

    @Override
    public View createView(Context context) {
        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        final ActionBarMenuItem searchItem = simpleActionBar.createMenu()
            .addItem(0, R.drawable.outline_header_search)
            .setIsSearchField(true)
            .setActionBarMenuItemSearchListener(new SearchListener());
        searchItem.setSearchFieldHint(getString(R.string.Search));
        exportItem = simpleActionBar.createMenu().addItem(ID_EXPORT, R.drawable.msg_header_share);
        exportItem.setContentDescription(getString(R.string.SupportTemplatesExport));
        exportItem.setShown(canExport(), false);
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == ID_EXPORT) {
                    pickExportFile();
                }
            }
        });
        return fragmentView;
    }

    private void updateList() {
        if (listView != null) {
            listView.adapter.update(true);
        }
    }

    private final class SearchListener extends ActionBarMenuItem.ActionBarMenuItemSearchListener {
        @Override
        public void onSearchExpand() {
            isSearchActive = true;
            updateList();
        }

        @Override
        public void onSearchCollapse() {
            isSearchActive = false;
            query = "";
            updateList();
        }

        @Override
        public void onTextChanged(EditText editText) {
            query = editText.getText().toString();
            updateList();
        }
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        shown.clear();
        final SupportTemplateFiles templates = getTemplateFiles();
        if (templates == null) {
            return;
        }
        final SupportTemplatesManager.State state = templates.state();
        if (state.revision != loadedRevision) {
            loadedRevision = state.revision;
            entries = fileName != null ? templates.listEntries(fileName) : templates.ownEntries();
            search = new SupportTemplatesListSearch(entries);
        }
        if (exportItem != null) {
            exportItem.setShown(canExport() && !isSearchActive, true);
        }
        if (!isSearchActive) {
            if (fileName != null) {
                final int editCount = editCount(state);
                final String url = fileUrl(state);
                items.add(UItem.asButton(
                    ID_FILE_NAME, getString(R.string.SupportTemplatesFileName), fileName
                ));
                items.add(UItem.asButton(
                    ID_FILE_URL,
                    getString(R.string.SupportTemplatesFileUrl),
                    url.isEmpty() ? getString(R.string.SupportTemplatesFileUrlNone) : url
                ));
                items.add(UItem.asButton(
                    ID_RESTORE_DEFAULTS, getString(R.string.SupportTemplatesRestoreDefaults)
                ).red().setEnabled(editCount > 0));
                items.add(UItem.asShadow(
                    SupportTemplatesTexts.listInfo(entries.size(), editCount)
                ));
            } else {
                items.add(UItem.asButton(
                    ID_NEW_TEMPLATE, getString(R.string.SupportTemplatesNewTemplate)
                ).accent());
                items.add(UItem.asShadow(getString(R.string.SupportTemplatesOwnInfo)));
            }
        }
        final boolean hasWords = !SupportTemplatesListSearch.words(query).isEmpty();
        shown.addAll(search.matches(query));
        if (hasWords) {
            items.add(UItem.asHeader(
                formatPluralString("SupportTemplatesSearchResults", shown.size())
            ));
            if (shown.isEmpty()) {
                items.add(UItem.asShadow(getString(R.string.SupportTemplatesSearchEmpty)));
                return;
            }
        } else if (!shown.isEmpty()) {
            items.add(UItem.asHeader(getString(R.string.SupportTemplatesHeader)));
        }
        for (int i = 0; i < shown.size(); i++) {
            final SupportTemplatesListEntry entry = shown.get(i);
            items.add(SupportTemplatesRow.Factory.of(
                ID_TEMPLATE_FIRST + i, entry.title(), entry.detail(), statusLabel(entry.status)
            ));
        }
        if (!shown.isEmpty()) {
            items.add(UItem.asShadow(null));
        }
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_FILE_NAME || item.id == ID_FILE_URL) {
            openFile();
        } else if (item.id == ID_RESTORE_DEFAULTS) {
            confirmRestoreDefaults();
        } else if (item.id == ID_NEW_TEMPLATE) {
            presentFragment(SupportTemplateEditActivity.forOwn(null));
        } else if (item.id >= ID_TEMPLATE_FIRST && item.id - ID_TEMPLATE_FIRST < shown.size()) {
            openTemplate(shown.get(item.id - ID_TEMPLATE_FIRST));
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private SupportTemplateFiles getTemplateFiles() {
        return SupportController.getInstance(currentAccount).getTemplateFiles();
    }

    private SupportTemplatesManager.FileInfo fileInfo(SupportTemplatesManager.State state) {
        for (SupportTemplatesManager.FileInfo file : state.files) {
            if (file.name.equals(fileName)) {
                return file;
            }
        }
        return null;
    }

    private int editCount(SupportTemplatesManager.State state) {
        final SupportTemplatesManager.FileInfo file = fileInfo(state);
        return file != null ? file.editCount : 0;
    }

    private String fileUrl(SupportTemplatesManager.State state) {
        final SupportTemplatesManager.FileInfo file = fileInfo(state);
        return file != null ? file.url : "";
    }

    private boolean canExport() {
        final SupportTemplateFiles templates = getTemplateFiles();
        if (templates == null) {
            return false;
        }
        if (fileName != null) {
            return editCount(templates.state()) > 0;
        }
        return templates.state().ownTemplateCount > 0;
    }

    private void openFile() {
        final SupportTemplateFiles templates = getTemplateFiles();
        if (fileName == null || templates == null) {
            return;
        }
        presentFragment(new SupportTemplateFileActivity(
            fileName, fileUrl(templates.state()), newName -> {
                fileName = newName;
                loadedRevision = -1;
                if (simpleActionBar != null) {
                    simpleActionBar.setTitle(newName);
                }
                updateList();
            }
        ));
    }

    private void pickExportFile() {
        try {
            final Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType(EXPORT_MIME_TYPE);
            intent.putExtra(Intent.EXTRA_TITLE, fileName != null ? fileName : OWN_EXPORT_NAME);
            startActivityForResult(intent, REQUEST_EXPORT);
        } catch (Exception e) {
            FileLog.e(e);
        }
    }

    @Override
    public void onActivityResultFragment(int requestCode, int resultCode, Intent data) {
        if (requestCode != REQUEST_EXPORT || resultCode != Activity.RESULT_OK) {
            return;
        }
        final SupportTemplateFiles templates = getTemplateFiles();
        if (data == null || data.getData() == null || templates == null) {
            return;
        }
        templates.export(fileName, data.getData(), saved -> {
            if (getParentActivity() == null || getFragmentView() == null) {
                return;
            }
            if (saved) {
                BulletinFactory.of(this).createSimpleBulletin(
                    R.raw.done, getString(R.string.SupportTemplatesExportSaved)
                ).show();
            } else {
                BulletinFactory.of(this).createErrorBulletin(
                    getString(R.string.SupportTemplatesFileErrorSave)
                ).show();
            }
        });
    }

    private static String statusLabel(SupportTemplatesListEntry.Status status) {
        switch (status) {
            case EDITED:
                return getString(R.string.SupportTemplatesEdited);
            case REMOVED:
                return getString(R.string.SupportTemplatesDeleted);
            default:
                return null;
        }
    }

    private void openTemplate(SupportTemplatesListEntry entry) {
        if (fileName != null) {
            presentFragment(SupportTemplateEditActivity.forFile(fileName, entry));
            return;
        }
        final SupportTemplateFiles templates = getTemplateFiles();
        if (templates != null && templates.ownTemplate(entry.id) != null) {
            presentFragment(SupportTemplateEditActivity.forOwn(templates.ownTemplate(entry.id)));
        }
    }

    private void confirmRestoreDefaults() {
        if (getParentActivity() == null) {
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity())
            .setTitle(getString(R.string.SupportTemplatesRestoreTitle))
            .setMessage(formatString(R.string.SupportTemplatesRestoreText, fileName))
            .setPositiveButton(
                getString(R.string.SupportTemplatesRestoreAction),
                (dialog, which) -> restoreDefaults()
            )
            .setNegativeButton(getString(R.string.Cancel), null);
        builder.makeRed(AlertDialog.BUTTON_POSITIVE);
        showDialog(builder.create());
    }

    private void restoreDefaults() {
        final SupportTemplateFiles templates = getTemplateFiles();
        if (templates != null) {
            templates.restoreDefaults(fileName);
        }
    }
}
