package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import android.text.SpannableStringBuilder;
import android.text.Spanned;

import org.telegram.messenger.DialogObject;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportClaimText;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ForegroundColorSpanThemable;
import org.telegram.ui.ProfileActivity;

import java.util.List;

public final class SupportClaimScreens {

    private SupportClaimScreens() {
    }

    public static int updateChat(ChatActivity chat, int token, boolean visible) {
        return SupportController.getInstance(chat.getCurrentAccount())
            .updateOpenChat(token, visible ? chatDialogId(chat) : 0);
    }

    public static int updateProfile(ProfileActivity profile, int token, boolean visible) {
        return SupportController.getInstance(profile.getCurrentAccount())
            .updateOpenChat(token, visible ? profileDialogId(profile) : 0);
    }

    public static int updateNoteEditor(SupportNoteEditActivity editor, int token, boolean visible) {
        return SupportController.getInstance(editor.getCurrentAccount())
            .updateOpenChat(token, visible ? noteEditorDialogId(editor) : 0);
    }

    public static String claimKey(int account, long dialogId) {
        final SupportClaimText.Claim claim =
            SupportController.getInstance(account).claimOf(dialogId);
        return claim == null ? null : claim.name;
    }

    public static CharSequence claimLine(
        int account,
        long dialogId,
        Theme.ResourcesProvider resourcesProvider
    ) {
        final SupportClaimText.Claim claim =
            SupportController.getInstance(account).claimOf(dialogId);
        if (claim == null) {
            return null;
        }
        final String text = claim.showsName()
            ? formatString(R.string.SupportClaimsHere, claim.name)
            : getString(R.string.SupportClaimsTaken);
        final SpannableStringBuilder line = new SpannableStringBuilder(text);
        final int color = Theme.key_windowBackgroundWhiteGreenText;
        line.setSpan(
            new ForegroundColorSpanThemable(color, resourcesProvider),
            0,
            line.length(),
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        );
        return line;
    }

    public static boolean isPlainChat(ChatActivity chat) {
        return chat.getDialogId() != 0
            && chat.getChatMode() == 0
            && chat.getThreadId() == 0
            && !chat.isTopic
            && !chat.isInPreviewMode()
            && !chat.isInsideContainer;
    }

    private static long chatDialogId(ChatActivity chat) {
        final long dialogId = chat.getDialogId();
        return isPlainChat(chat) && DialogObject.isUserDialog(dialogId) ? dialogId : 0;
    }

    private static long profileDialogId(ProfileActivity profile) {
        final INavigationLayout layout = profile.getParentLayout();
        if (layout == null || profile.isInPreviewMode()) {
            return 0;
        }
        final List<BaseFragment> stack = layout.getFragmentStack();
        final int index = stack.indexOf(profile);
        if (index < 1 || !(stack.get(index - 1) instanceof ChatActivity)) {
            return 0;
        }
        final long dialogId = chatDialogId((ChatActivity) stack.get(index - 1));
        return dialogId != 0 && dialogId == profile.getDialogId() ? dialogId : 0;
    }

    private static long noteEditorDialogId(SupportNoteEditActivity editor) {
        final INavigationLayout layout = editor.getParentLayout();
        if (layout == null) {
            return 0;
        }
        final List<BaseFragment> stack = layout.getFragmentStack();
        final int index = stack.indexOf(editor);
        if (index < 1 || !(stack.get(index - 1) instanceof ProfileActivity)) {
            return 0;
        }
        final long dialogId = profileDialogId((ProfileActivity) stack.get(index - 1));
        return dialogId != 0 && dialogId == editor.getUserId() ? dialogId : 0;
    }
}
