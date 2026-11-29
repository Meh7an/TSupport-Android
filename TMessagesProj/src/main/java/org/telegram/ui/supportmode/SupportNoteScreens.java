package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportNote;
import org.telegram.messenger.supportmode.SupportNoteRules;
import org.telegram.messenger.supportmode.SupportNotes;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Cells.TextDetailCell;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ItemOptions;

public final class SupportNoteScreens {

    private static final long LOADING_DELAY_MS = 150;

    private SupportNoteScreens() {
    }

    public static boolean showsOnProfile(
        int account,
        long userId,
        TLRPC.EncryptedChat encryptedChat
    ) {
        return userId != 0
            && encryptedChat == null
            && userId != UserConfig.getInstance(account).getClientUserId()
            && SupportController.getInstance(account).isActive();
    }

    public static boolean hasNote(int account, long userId) {
        return SupportController.getInstance(account).noteOf(userId) != null;
    }

    public static boolean showsTitleWarning(ChatActivity chat, TLRPC.User user) {
        if (user == null) {
            return false;
        }
        final int account = chat.getCurrentAccount();
        final SupportController controller = SupportController.getInstance(account);
        if (!controller.isActive()) {
            return false;
        }
        return SupportNoteRules.showsTitleWarning(
            controller.noteOf(user.id) != null,
            chat.getCurrentEncryptedChat() == null,
            user.id == UserConfig.getInstance(account).getClientUserId(),
            chat.getChatMode() == ChatActivity.MODE_SCHEDULED
        );
    }

    public static boolean warnsInTitle(Object fragment) {
        if (!(fragment instanceof ChatActivity)) {
            return false;
        }
        final ChatActivity chat = (ChatActivity) fragment;
        return showsTitleWarning(chat, chat.getCurrentUser());
    }

    public static void bindNote(TextDetailCell cell, int account, long userId, boolean divider) {
        final SupportNote note = SupportController.getInstance(account).noteOf(userId);
        if (note != null) {
            cell.setTextAndValue(noteText(note), label(note), divider);
        }
    }

    public static void bindAdd(TextCell cell) {
        cell.setTextAndIcon(getString(R.string.SupportNotesAddTitle), R.drawable.msg_edit, false);
        cell.setColors(
            Theme.key_windowBackgroundWhiteBlueIcon, Theme.key_windowBackgroundWhiteBlueButton
        );
    }

    public static void showOptions(BaseFragment fragment, View view, Drawable scrim, long userId) {
        final SupportNote note =
            SupportController.getInstance(fragment.getCurrentAccount()).noteOf(userId);
        final ItemOptions options = ItemOptions.makeOptions(fragment, view);
        if (scrim != null) {
            options.setScrimViewBackground(scrim);
        }
        options.setLongPressSelectionEnabled(false);
        options.add(
            R.drawable.msg_edit, getString(R.string.Edit), () -> openEditor(fragment, userId)
        );
        if (note != null) {
            options.add(R.drawable.msg_copy, getString(R.string.Copy), () -> {
                AndroidUtilities.addToClipboard(noteText(note));
                BulletinFactory.of(fragment)
                    .createCopyBulletin(getString(R.string.SupportNotesCopied))
                    .show();
            });
        }
        options.show();
    }

    public static void openEditor(BaseFragment fragment, long userId) {
        final int account = fragment.getCurrentAccount();
        final SupportNotes notes = SupportController.getInstance(account).getNotes();
        final TLRPC.User user = MessagesController.getInstance(account).getUser(userId);
        if (notes == null || user == null || fragment.getParentActivity() == null) {
            return;
        }
        final AlertDialog progress = new AlertDialog(
            fragment.getParentActivity(),
            AlertDialog.ALERT_TYPE_SPINNER,
            fragment.getResourceProvider()
        );
        final boolean[] finished = new boolean[1];
        final int requestId = notes.refresh(user, ok -> {
            if (finished[0]) {
                return;
            }
            finished[0] = true;
            progress.dismiss();
            if (fragment.getParentActivity() == null || fragment.isRemovingFromStack()) {
                return;
            }
            if (ok) {
                fragment.presentFragment(new SupportNoteEditActivity(userId));
            } else {
                BulletinFactory.of(fragment)
                    .createSimpleBulletin(R.raw.error, getString(R.string.SupportNotesLoadError))
                    .show();
            }
        });
        progress.setOnCancelListener(dialog -> {
            if (!finished[0]) {
                finished[0] = true;
                notes.cancel(requestId);
            }
        });
        progress.showDelayed(LOADING_DELAY_MS);
    }

    static CharSequence noteText(SupportNote note) {
        final CharSequence formatted =
            MessageObject.formatTextWithEntities(note.textWithEntities(), false);
        final SpannableStringBuilder text = formatted instanceof SpannableStringBuilder
            ? (SpannableStringBuilder) formatted
            : new SpannableStringBuilder(formatted);
        MessageObject.addLinks(false, text);
        return text;
    }

    private static String label(SupportNote note) {
        final String date = LocaleController.formatDateTime(note.date, true);
        return note.author.isEmpty()
            ? date
            : formatString(R.string.SupportNotesLabel, note.author, date);
    }
}
