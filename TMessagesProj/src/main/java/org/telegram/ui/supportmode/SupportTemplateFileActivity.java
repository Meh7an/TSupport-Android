package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputType;
import android.view.View;

import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.messenger.supportmode.SupportTemplatesFile;
import org.telegram.messenger.supportmode.SupportTemplatesFileChangeError;
import org.telegram.messenger.supportmode.SupportTemplatesText;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.SimpleActionBarDoneButton;
import org.telegram.ui.Cells.EditTextCell;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class SupportTemplateFileActivity extends UniversalFragment {

    public interface Listener {
        void changed(String newName);
    }

    private static final int ID_DONE = 1;
    private static final String NAME_PLACEHOLDER = "tl_name.txt";
    private static final String URL_PLACEHOLDER = "https://";

    private final String fileName;
    private final String fileUrl;
    private final Listener listener;
    private String name;
    private String url;
    private boolean isSaving;
    private boolean isDestroyed;

    private EditTextCell nameCell;
    private EditTextCell urlCell;
    private SimpleActionBarDoneButton doneButton;

    public SupportTemplateFileActivity(String fileName, String fileUrl, Listener listener) {
        this.fileName = fileName;
        this.fileUrl = fileUrl;
        this.listener = listener;
        this.name = fileName;
        this.url = fileUrl;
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
        return getString(R.string.SupportTemplatesFileTitle);
    }

    @Override
    public void onFragmentDestroy() {
        isDestroyed = true;
        super.onFragmentDestroy();
    }

    @Override
    public View createView(Context context) {
        nameCell = new EditTextCell(
            context, NAME_PLACEHOLDER, false, false, -1, getResourceProvider()
        ) {
            @Override
            protected void onTextChanged(CharSequence newText) {
                super.onTextChanged(newText);
                name = newText.toString();
                updateDone(true);
            }
        };
        nameCell.editText.setInputType(
            InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        );
        nameCell.setText(name);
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
        SupportTemplateEditActivity.focusOnTap(nameCell);
        SupportTemplateEditActivity.focusOnTap(urlCell);

        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == ID_DONE) {
                    save();
                }
            }
        });
        doneButton = simpleActionBar.createDoneButton(ID_DONE, getString(R.string.Done));
        updateDone(false);
        return fragmentView;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesFileNameHeader)));
        items.add(UItem.asCustom(nameCell));
        items.add(UItem.asShadow(getString(R.string.SupportTemplatesFileNameInfo)));
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesFileUrlHeader)));
        items.add(UItem.asCustom(urlCell));
        items.add(UItem.asShadow(getString(R.string.SupportTemplatesFileUrlInfo)));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private void updateDone(boolean animated) {
        if (doneButton != null) {
            doneButton.setActive(!SupportTemplatesText.trimmed(name).isEmpty(), animated);
        }
    }

    private void setSaving(boolean saving) {
        isSaving = saving;
        nameCell.editText.setEnabled(!saving);
        urlCell.editText.setEnabled(!saving);
        doneButton.setLoading(saving, true);
    }

    private void save() {
        final SupportTemplateFiles templates =
            SupportController.getInstance(currentAccount).getTemplateFiles();
        if (isSaving || templates == null || SupportTemplatesText.trimmed(name).isEmpty()) {
            return;
        }
        final String newName = SupportTemplatesFile.normalizedName(name);
        final String newUrl = SupportTemplatesText.trimmed(url);
        if (newName.equals(fileName) && newUrl.equals(fileUrl)) {
            finishFragment();
            return;
        }
        setSaving(true);
        templates.changeFile(fileName, newName, newUrl, error -> {
            if (isDestroyed) {
                if (error == null) {
                    listener.changed(newName);
                }
                return;
            }
            setSaving(false);
            if (error == null) {
                listener.changed(newName);
                finishFragment();
            } else {
                showError(error);
            }
        });
    }

    private void showError(SupportTemplatesFileChangeError error) {
        if (getParentActivity() == null) {
            return;
        }
        showDialog(new AlertDialog.Builder(getParentActivity())
            .setTitle(getString(R.string.SupportTemplatesFileErrorTitle))
            .setMessage(SupportTemplatesTexts.fileChangeErrorText(error))
            .setPositiveButton(getString(R.string.OK), null)
            .create());
    }
}
