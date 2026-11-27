package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportChatPeriod;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.DialogsActivity;

public class SupportLoadMoreCell extends LinearLayout
    implements NotificationCenter.NotificationCenterDelegate {

    private static final int TITLE_SIZE = 16;
    private static final int CAPTION_SIZE = 12;

    private final int account;
    private final TextView titleView;
    private final TextView captionView;
    private int dialogsType;
    private int folderId;
    private SupportChatPeriod.State state;

    public SupportLoadMoreCell(Context context, int account) {
        super(context);
        this.account = account;
        setOrientation(VERTICAL);
        setGravity(Gravity.CENTER_HORIZONTAL);
        setPadding(dp(16), dp(12), dp(16), dp(12));

        titleView = createText(context, TITLE_SIZE);
        addView(titleView, LayoutHelper.createLinear(
            LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT
        ));

        captionView = createText(context, CAPTION_SIZE);
        captionView.setText(getString(R.string.SupportChatLoadingFolderLimit));
        addView(captionView, LayoutHelper.createLinear(
            LayoutHelper.WRAP_CONTENT, LayoutHelper.WRAP_CONTENT, 0, 4, 0, 0
        ));
    }

    public static boolean isShown(int account, int dialogsType, int folderId, int dialogsCount) {
        if (!SupportController.getInstance(account).isActive()) {
            return false;
        }
        final SupportChatPeriod.State state = rowState(account, dialogsType, folderId);
        if (state == null || state.kind == SupportChatPeriod.Kind.ALL_LOADED) {
            return false;
        }
        return state.isHeld() || dialogsCount > 0;
    }

    private static TextView createText(Context context, int size) {
        final TextView view = new TextView(context);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, size);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private static SupportChatPeriod.State rowState(int account, int dialogsType, int folderId) {
        final SupportController support = SupportController.getInstance(account);
        final MessagesController messages = MessagesController.getInstance(account);
        if (dialogsType == DialogsActivity.DIALOGS_TYPE_DEFAULT) {
            if (folderId != 0 && folderId != 1 || !messages.isDialogsEndReached(folderId)) {
                return null;
            }
            return support.chatListState(folderId);
        }
        if (!isFolder(dialogsType)) {
            return null;
        }
        final int slot = dialogsType - DialogsActivity.DIALOGS_TYPE_FOLDER1;
        final MessagesController.DialogFilter filter = messages.selectedDialogFilter[slot];
        if (filter == null) {
            return null;
        }
        if ((filter.flags & MessagesController.DIALOG_FILTER_FLAG_EXCLUDE_ARCHIVED) != 0) {
            return support.chatListState(0);
        }
        return support.chatListState(0, 1);
    }

    private static boolean isFolder(int dialogsType) {
        return dialogsType == DialogsActivity.DIALOGS_TYPE_FOLDER1
            || dialogsType == DialogsActivity.DIALOGS_TYPE_FOLDER2;
    }

    public void bind(int dialogsType, int folderId) {
        this.dialogsType = dialogsType;
        this.folderId = folderId;
        update();
    }

    public void loadMore() {
        if (state != null && state.isHeld()) {
            SupportController.getInstance(account).loadMoreChats(state.holeTimestamp);
        }
    }

    private void update() {
        state = rowState(account, dialogsType, folderId);
        final boolean held = state != null && state.isHeld();
        final int title = held
            ? R.string.SupportChatLoadingLoadMore
            : R.string.SupportChatLoadingLoadingMore;
        final int titleColor = held
            ? Theme.key_windowBackgroundWhiteBlueText4
            : Theme.key_windowBackgroundWhiteGrayText;
        titleView.setText(getString(title));
        titleView.setTextColor(Theme.getColor(titleColor));
        captionView.setTextColor(Theme.getColor(Theme.key_windowBackgroundWhiteGrayText));
        captionView.setVisibility(isFolder(dialogsType) ? VISIBLE : GONE);
        setBackground(held ? Theme.getSelectorDrawable(false) : null);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        NotificationCenter.getInstance(account)
            .addObserver(this, NotificationCenter.dialogsNeedReload);
        update();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        NotificationCenter.getInstance(account)
            .removeObserver(this, NotificationCenter.dialogsNeedReload);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.dialogsNeedReload) {
            update();
        }
    }
}
