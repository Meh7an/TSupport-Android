package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.text.InputType;
import android.util.TypedValue;
import android.view.ActionMode;
import android.view.Gravity;
import android.view.Menu;
import android.view.View;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportNote;
import org.telegram.messenger.supportmode.SupportNoteContent;
import org.telegram.messenger.supportmode.SupportNotes;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.SimpleActionBarDoneButton;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.EditTextCaption;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;
import org.telegram.ui.Components.UniversalFragment;

import java.util.ArrayList;

public class SupportNoteEditActivity extends UniversalFragment {

    private static final int ID_SAVE = 1;
    private static final int FIELD_MIN_HEIGHT = 160;

    private final long userId;
    private boolean editing;
    private EditTextCaption editText;
    private FrameLayout fieldView;
    private SimpleActionBarDoneButton saveButton;
    private SupportNoteContent original;
    private boolean saving;
    private int claimToken;

    public SupportNoteEditActivity(long userId) {
        this.userId = userId;
    }

    public long getUserId() {
        return userId;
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
        return getString(editing ? R.string.SupportNotesEditTitle : R.string.SupportNotesAddTitle);
    }

    @Override
    public View createView(Context context) {
        final SupportNote note = SupportController.getInstance(currentAccount).noteOf(userId);
        editing = note != null;
        editText = createField(context);
        if (note != null) {
            editText.setText(ChatActivityEnterView.applyMessageEntities(
                note.entities(), note.text, editText.getPaint().getFontMetricsInt()
            ));
        }
        original = SupportNoteContent.fromField(currentAccount, editText.getText());
        fieldView = new FrameLayout(context);
        fieldView.addView(editText, LayoutHelper.createFrame(
            LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT
        ));
        fieldView.setOnClickListener(view -> focusField());

        setHasOwnBackground(true);
        fragmentView = super.createView(context);
        listView.setSections();
        listView.setSectionsDrawBackground(true);
        simpleActionBar.setActionBarMenuOnItemClick(new ActionBar.ActionBarMenuOnItemClick() {
            @Override
            public void onItemClick(int id) {
                if (id == -1) {
                    finishFragment();
                } else if (id == ID_SAVE) {
                    save();
                }
            }
        });
        saveButton = simpleActionBar.createDoneButton(ID_SAVE, getString(R.string.Save));
        saveButton.setActive(true, false);
        return fragmentView;
    }

    @Override
    protected void fillItems(ArrayList<UItem> items, UniversalAdapter adapter) {
        items.add(UItem.asCustom(fieldView));
        items.add(UItem.asShadow(null));
    }

    @Override
    protected void onClick(UItem item, View view, int position, float x, float y) {
    }

    @Override
    protected boolean onLongClick(UItem item, View view, int position, float x, float y) {
        return false;
    }

    @Override
    public void onResume() {
        super.onResume();
        claimToken = SupportClaimScreens.updateNoteEditor(this, claimToken, true);
    }

    @Override
    public void onPause() {
        super.onPause();
        claimToken = SupportClaimScreens.updateNoteEditor(this, claimToken, false);
    }

    @Override
    public void onFragmentDestroy() {
        super.onFragmentDestroy();
        claimToken = SupportClaimScreens.updateNoteEditor(this, claimToken, false);
    }

    @Override
    public void onTransitionAnimationEnd(boolean isOpen, boolean backward) {
        super.onTransitionAnimationEnd(isOpen, backward);
        if (isOpen && !backward) {
            focusField();
        }
    }

    private EditTextCaption createField(Context context) {
        final EditTextCaption field = new EditTextCaption(context, getResourceProvider()) {
            @Override
            protected void extendActionMode(ActionMode actionMode, Menu menu) {
                ChatActivity.fillActionModeMenu(menu, null, true, true);
                super.extendActionMode(actionMode, menu);
            }
        };
        field.setAllowTextEntitiesIntersection(true);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 17);
        ThemeBind.hintTextColor(
            field, Theme.key_windowBackgroundWhiteHintText, getResourceProvider()
        );
        ThemeBind.textColor(field, Theme.key_windowBackgroundWhiteBlackText, getResourceProvider());
        field.setCursorColor(
            Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, getResourceProvider())
        );
        field.setCursorSize(dp(19));
        field.setCursorWidth(1.5f);
        field.setBackground(null);
        field.setHint(getString(R.string.SupportNotesPlaceholder));
        field.setInputType(InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            | InputType.TYPE_TEXT_FLAG_MULTI_LINE
            | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT);
        field.setSingleLine(false);
        field.setMaxLines(Integer.MAX_VALUE);
        field.setMinHeight(dp(FIELD_MIN_HEIGHT));
        field.setGravity(Gravity.TOP | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT));
        field.setPadding(dp(21), dp(15), dp(21), dp(15));
        return field;
    }

    private void focusField() {
        if (editText == null || saving) {
            return;
        }
        editText.requestFocus();
        AndroidUtilities.showKeyboard(editText);
    }

    private void save() {
        if (saving || editText == null) {
            return;
        }
        final SupportNoteContent content =
            SupportNoteContent.fromField(currentAccount, editText.getText());
        switch (content.decide(original)) {
            case CLOSE:
                finishFragment();
                break;
            case TOO_LONG:
                showError(R.string.SupportNotesTooLong);
                break;
            case CONFIRM_DELETE:
                confirmDelete(content);
                break;
            case SAVE:
                send(content);
                break;
        }
    }

    private void confirmDelete(SupportNoteContent content) {
        if (getParentActivity() == null) {
            return;
        }
        final AlertDialog.Builder builder = new AlertDialog.Builder(getParentActivity())
            .setTitle(getString(R.string.SupportNotesDeleteTitle))
            .setMessage(getString(R.string.SupportNotesDeleteText))
            .setPositiveButton(getString(R.string.Delete), (dialog, which) -> send(content))
            .setNegativeButton(getString(R.string.Cancel), null);
        builder.makeRed(AlertDialog.BUTTON_POSITIVE);
        showDialog(builder.create());
    }

    private void send(SupportNoteContent content) {
        final SupportNotes notes = SupportController.getInstance(currentAccount).getNotes();
        final TLRPC.User user = getMessagesController().getUser(userId);
        if (notes == null || user == null) {
            showError(R.string.SupportNotesSaveError);
            return;
        }
        setSaving(true);
        notes.save(user, content, saved -> {
            if (isRemovingFromStack() || getParentActivity() == null) {
                return;
            }
            if (saved) {
                finishFragment();
            } else {
                setSaving(false);
                showError(R.string.SupportNotesSaveError);
            }
        });
    }

    private void setSaving(boolean value) {
        saving = value;
        saveButton.setLoading(value, true);
        editText.setEnabled(!value);
    }

    private void showError(int textId) {
        BulletinFactory.of(this).createSimpleBulletin(R.raw.error, getString(textId)).show();
    }
}
