package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputType;
import android.view.View;

import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.messenger.supportmode.SupportTemplateRepoChoice;
import org.telegram.messenger.supportmode.SupportTemplateRepoImport;
import org.telegram.messenger.supportmode.SupportTemplateRepos;
import org.telegram.messenger.supportmode.SupportTemplatesManager;
import org.telegram.messenger.supportmode.SupportTemplatesText;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.Cells.EditTextCell;
import org.telegram.ui.Cells.TextDetailCell;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.List;

public class SupportTemplateReposActivity extends UniversalFragment
    implements NotificationCenter.NotificationCenterDelegate {

    private static final int ID_OPEN = 1;
    private static final int ID_REPO_FIRST = 1000;
    private static final String URL_PLACEHOLDER = "https://";

    private final List<String> repoUrls = new ArrayList<>();
    private String url = "";
    private boolean isOpening;
    private boolean isDestroyed;

    private EditTextCell urlCell;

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
        return getString(R.string.SupportTemplatesRepos);
    }

    @Override
    public boolean onFragmentCreate() {
        getNotificationCenter().addObserver(this, NotificationCenter.supportTemplatesDidChange);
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
        }
    }

    @Override
    public View createView(Context context) {
        urlCell = new EditTextCell(
            context, URL_PLACEHOLDER, false, false, -1, getResourceProvider()
        ) {
            @Override
            protected void onTextChanged(CharSequence newText) {
                super.onTextChanged(newText);
                url = newText.toString();
            }
        };
        urlCell.editText.setInputType(
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI
        );
        urlCell.setText(url);
        SupportTemplateEditActivity.focusOnTap(urlCell);

        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        return fragmentView;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        repoUrls.clear();
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesRepoAddHeader)));
        items.add(UItem.asCustom(urlCell));
        items.add(UItem.asButton(ID_OPEN, getString(R.string.SupportTemplatesRepoOpen)).accent());
        items.add(UItem.asShadow(getString(R.string.SupportTemplatesRepoAddInfo)));
        final SupportTemplateFiles templates = templates();
        if (templates == null) {
            return;
        }
        final List<SupportTemplateRepos.Saved> repos = templates.repos();
        if (repos.isEmpty()) {
            return;
        }
        final List<SupportTemplatesManager.FileInfo> files = templates.state().files;
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesRepoSavedHeader)));
        for (SupportTemplateRepos.Saved repo : repos) {
            items.add(TextDetailCell.Factory.of(
                ID_REPO_FIRST + repoUrls.size(), title(repo.url), info(repo, files)
            ));
            repoUrls.add(repo.url);
        }
        items.add(UItem.asShadow(getString(R.string.SupportTemplatesRepoSavedInfo)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_OPEN) {
            open(url, true);
        } else if (repoIndex(item) >= 0) {
            open(repoUrls.get(repoIndex(item)), false);
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        final int index = repoIndex(item);
        if (index < 0) {
            return false;
        }
        final String repoUrl = repoUrls.get(index);
        final AlertDialog.Builder builder = new AlertDialog.Builder(getContext())
            .setMessage(formatString(R.string.SupportTemplatesRepoRemoveText, title(repoUrl)))
            .setPositiveButton(
                getString(R.string.SupportTemplatesRemoveFileAction),
                (dialog, which) -> {
                    final SupportTemplateFiles templates = templates();
                    if (templates != null) {
                        templates.removeRepo(repoUrl);
                    }
                }
            )
            .setNegativeButton(getString(R.string.Cancel), null);
        builder.makeRed(AlertDialog.BUTTON_POSITIVE);
        builder.show();
        return true;
    }

    private int repoIndex(UItem item) {
        final int index = item.id - ID_REPO_FIRST;
        return index >= 0 && index < repoUrls.size() ? index : -1;
    }

    private SupportTemplateFiles templates() {
        return SupportController.getInstance(currentAccount).getTemplateFiles();
    }

    private void open(String target, boolean fromField) {
        final SupportTemplateFiles templates = templates();
        final String trimmed = SupportTemplatesText.trimmed(target);
        if (isOpening || templates == null || trimmed.isEmpty() || getParentActivity() == null) {
            return;
        }
        final boolean isNew = !templates.hasRepo(trimmed);
        isOpening = true;
        final AlertDialog progress =
            new AlertDialog(getParentActivity(), AlertDialog.ALERT_TYPE_SPINNER);
        progress.setCanCancel(false);
        progress.show();
        templates.openRepo(trimmed, opened -> {
            isOpening = false;
            progress.dismiss();
            if (isDestroyed || getParentActivity() == null) {
                return;
            }
            if (opened.repo == null) {
                showError(opened);
                return;
            }
            if (fromField) {
                url = "";
                urlCell.setText("");
            }
            presentFragment(new SupportTemplateRepoPickerActivity(opened.repo, isNew));
        });
    }

    private void showError(SupportTemplateRepoImport.Opened opened) {
        showDialog(new AlertDialog.Builder(getParentActivity())
            .setTitle(getString(R.string.SupportTemplatesRepoErrorTitle))
            .setMessage(SupportTemplatesTexts.repoErrorText(opened))
            .setPositiveButton(getString(R.string.OK), null)
            .create());
    }

    static String title(String repoUrl) {
        try {
            final URI uri = new URI(repoUrl);
            final String host = uri.getHost();
            final String path = uri.getPath();
            if (host != null) {
                return path == null ? host : host + path;
            }
        } catch (URISyntaxException ignored) {
        }
        return repoUrl;
    }

    private static String info(
        SupportTemplateRepos.Saved repo,
        List<SupportTemplatesManager.FileInfo> files
    ) {
        final int imported = SupportTemplateRepoChoice.importedCount(repo.fileUrls, files);
        final int total = repo.fileUrls.size();
        if (repo.version.isEmpty()) {
            return formatString(R.string.SupportTemplatesRepoInfo, imported, total);
        }
        return formatString(
            R.string.SupportTemplatesRepoInfoVersion, repo.version, imported, total
        );
    }
}
