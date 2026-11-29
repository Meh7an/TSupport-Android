package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.view.Gravity;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportOwnTemplate;
import org.telegram.messenger.supportmode.SupportTemplateEdit;
import org.telegram.messenger.supportmode.SupportTemplateEditorState;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.messenger.supportmode.SupportTemplatesListEntry;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.SimpleActionBarDoneButton;
import org.telegram.ui.Cells.EditTextCell;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class SupportTemplateEditActivity extends UniversalFragment {

    private static final int ID_DONE = 1;
    private static final int ID_RESTORE_DEFAULT = 1;
    private static final int ID_DELETE = 2;
    private static final int ANSWER_MIN_HEIGHT = 120;

    private final String fileName;
    private final SupportTemplatesListEntry entry;
    private final SupportOwnTemplate ownTemplate;
    private final SupportTemplateEditorState state;

    private EditTextCell questionCell;
    private SupportTemplateKeysView keysView;
    private EditTextCell answerCell;
    private SimpleActionBarDoneButton doneButton;

    private SupportTemplateEditActivity(
        String fileName,
        SupportTemplatesListEntry entry,
        SupportOwnTemplate ownTemplate,
        SupportTemplateEditorState state
    ) {
        this.fileName = fileName;
        this.entry = entry;
        this.ownTemplate = ownTemplate;
        this.state = state;
    }

    public static SupportTemplateEditActivity forFile(
        String fileName,
        SupportTemplatesListEntry entry
    ) {
        final SupportTemplateEditorState state = new SupportTemplateEditorState(
            entry.template.question, entry.template.originalKeys, entry.template.value
        );
        return new SupportTemplateEditActivity(fileName, entry, null, state);
    }

    public static SupportTemplateEditActivity forOwn(SupportOwnTemplate template) {
        final SupportTemplateEditorState state = template == null
            ? SupportTemplateEditorState.empty()
            : new SupportTemplateEditorState(template.question, template.keys, template.value);
        return new SupportTemplateEditActivity(null, null, template, state);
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
        return getString(isNew()
            ? R.string.SupportTemplatesNewTitle
            : R.string.SupportTemplatesEditTitle);
    }

    @Override
    public View createView(Context context) {
        questionCell = new EditTextCell(
            context, getString(R.string.SupportTemplatesQuestionPlaceholder), false, false, -1,
            getResourceProvider()
        ) {
            @Override
            protected void onTextChanged(CharSequence newText) {
                super.onTextChanged(newText);
                state.question = newText.toString();
                updateDone(true);
            }
        };
        questionCell.setText(state.question);
        keysView = new SupportTemplateKeysView(
            context, getResourceProvider(), new SupportTemplateKeysView.Listener() {
                @Override
                public void onAddKey(String key) {
                    state.addKey(key);
                    keysView.setKeys(state.keys());
                    updateDone(true);
                }

                @Override
                public void onRemoveKey(String key) {
                    state.removeKey(key);
                    keysView.setKeys(state.keys());
                    updateDone(true);
                }

                @Override
                public void onPendingChanged(String text) {
                    state.pendingKey = text;
                    updateDone(true);
                }
            }
        );
        keysView.setKeys(state.keys());
        answerCell = new EditTextCell(
            context, getString(R.string.SupportTemplatesAnswerPlaceholder), true, false, -1,
            getResourceProvider()
        ) {
            @Override
            protected void onTextChanged(CharSequence newText) {
                super.onTextChanged(newText);
                state.value = newText.toString();
                updateDone(true);
            }
        };
        answerCell.editText.setMaxLines(Integer.MAX_VALUE);
        answerCell.editText.setMinHeight(dp(ANSWER_MIN_HEIGHT));
        answerCell.editText.setGravity(
            Gravity.TOP | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT)
        );
        answerCell.setText(state.value);
        focusOnTap(questionCell);
        focusOnTap(answerCell);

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
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesQuestionHeader)));
        items.add(UItem.asCustom(questionCell));
        items.add(UItem.asShadow(null));
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesKeysHeader)));
        items.add(UItem.asCustom(keysView));
        items.add(UItem.asShadow(getString(R.string.SupportTemplatesKeysInfo)));
        items.add(UItem.asHeader(getString(R.string.SupportTemplatesAnswerHeader)));
        items.add(UItem.asCustom(answerCell));
        if (entry == null) {
            items.add(UItem.asShadow(null));
            if (ownTemplate != null) {
                items.add(deleteButton());
                items.add(UItem.asShadow(null));
            }
            return;
        }
        switch (entry.status) {
            case ORIGINAL:
                items.add(fileInfo(R.string.SupportTemplatesFromFileInfo));
                items.add(deleteButton());
                break;
            case EDITED:
                items.add(fileInfo(R.string.SupportTemplatesEditedInfo));
                items.add(restoreDefaultButton());
                items.add(deleteButton());
                break;
            case REMOVED:
                items.add(fileInfo(R.string.SupportTemplatesDeletedInfo));
                items.add(restoreDefaultButton());
                break;
        }
        items.add(UItem.asShadow(null));
    }

    private static void focusOnTap(EditTextCell cell) {
        cell.setOnClickListener(view -> {
            cell.editText.requestFocus();
            AndroidUtilities.showKeyboard(cell.editText);
        });
    }

    private UItem fileInfo(int textId) {
        return UItem.asShadow(formatString(textId, fileName));
    }

    private static UItem deleteButton() {
        return UItem.asButton(ID_DELETE, getString(R.string.SupportTemplatesDelete)).red();
    }

    private static UItem restoreDefaultButton() {
        return UItem.asButton(
            ID_RESTORE_DEFAULT, getString(R.string.SupportTemplatesRestoreDefault)
        );
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
        if (item.id == ID_RESTORE_DEFAULT) {
            final SupportTemplateFiles templates = getTemplateFiles();
            if (templates != null && entry != null) {
                templates.setEdit(fileName, entry.id, null);
            }
            finishFragment();
        } else if (item.id == ID_DELETE) {
            delete();
        }
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    private boolean isNew() {
        return entry == null && ownTemplate == null;
    }

    private SupportTemplateFiles getTemplateFiles() {
        return SupportController.getInstance(currentAccount).getTemplateFiles();
    }

    private void updateDone(boolean animated) {
        if (doneButton != null) {
            doneButton.setActive(state.canSave(), animated);
        }
    }

    private void delete() {
        final SupportTemplateFiles templates = getTemplateFiles();
        if (templates == null) {
            return;
        }
        if (entry != null) {
            templates.setEdit(fileName, entry.id, SupportTemplateEdit.REMOVAL);
            finishFragment();
            return;
        }
        if (ownTemplate == null || getParentActivity() == null) {
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity())
            .setMessage(getString(R.string.SupportTemplatesDeleteConfirm))
            .setPositiveButton(getString(R.string.Delete), (dialog, which) -> {
                templates.removeOwnTemplate(ownTemplate.id);
                finishFragment();
            })
            .setNegativeButton(getString(R.string.Cancel), null);
        builder.makeRed(AlertDialog.BUTTON_POSITIVE);
        showDialog(builder.create());
    }

    private void save() {
        final SupportTemplateFiles templates = getTemplateFiles();
        if (!state.canSave() || templates == null) {
            return;
        }
        if (entry != null) {
            if (entry.original != null) {
                templates.setEdit(fileName, entry.id, SupportTemplateEdit.of(
                    entry.original, state.question, state.keyList(), state.value
                ));
            }
        } else if (ownTemplate != null) {
            templates.saveOwnTemplate(new SupportOwnTemplate(
                ownTemplate.id, state.question, state.keyList(), state.value
            ));
        } else {
            templates.saveOwnTemplate(
                SupportOwnTemplate.created(state.question, state.keyList(), state.value)
            );
        }
        finishFragment();
    }
}
