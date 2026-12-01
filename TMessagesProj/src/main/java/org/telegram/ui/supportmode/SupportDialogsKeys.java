package org.telegram.ui.supportmode;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.supportmode.SupportChatWalk;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.Adapters.DialogsAdapter;
import org.telegram.ui.Cells.DialogCell;
import org.telegram.ui.Cells.ProfileSearchCell;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.SearchViewPager;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.MainTabsActivity;

import java.util.List;

final class SupportDialogsKeys {

    private static final int SAFE_MARGIN_DP = 16;

    private SupportDialogsKeys() {
    }

    static DialogsActivity listShownBy(BaseFragment fragment) {
        if (fragment instanceof MainTabsActivity) {
            final MainTabsActivity tabs = (MainTabsActivity) fragment;
            return tabs.isChatsTabShown() ? tabs.getDialogsActivity() : null;
        }
        if (fragment instanceof DialogsActivity && ((DialogsActivity) fragment).isMainDialogList()) {
            return (DialogsActivity) fragment;
        }
        return null;
    }

    static BaseFragment leftTop(ChatActivity chat) {
        final Activity activity = chat.getParentActivity();
        if (!AndroidUtilities.isTablet() || !(activity instanceof LaunchActivity)) {
            return null;
        }
        return ((LaunchActivity) activity).getActionBarLayout().getLastFragment();
    }

    static BaseFragment underPreview(ChatActivity preview) {
        final INavigationLayout layout = preview.getParentLayout();
        final List<BaseFragment> stack = layout == null ? null : layout.getFragmentStack();
        if (stack == null || stack.size() < 2 || stack.get(stack.size() - 1) != preview) {
            return null;
        }
        return stack.get(stack.size() - 2);
    }

    static DialogsActivity listUnder(ChatActivity chat) {
        final Activity activity = chat.getParentActivity();
        if (!(activity instanceof LaunchActivity)) {
            return null;
        }
        final List<BaseFragment> stack = ((LaunchActivity) activity).getActionBarLayout().getFragmentStack();
        for (int i = stack.size() - 1; i >= 0; i--) {
            final BaseFragment fragment = stack.get(i);
            if (fragment instanceof MainTabsActivity) {
                return ((MainTabsActivity) fragment).getDialogsActivity();
            }
            if (fragment instanceof DialogsActivity && ((DialogsActivity) fragment).isMainDialogList()) {
                return (DialogsActivity) fragment;
            }
        }
        return null;
    }

    static void revealChat(ChatActivity chat) {
        if (chat.isInPreviewMode()) {
            return;
        }
        final long dialogId = SupportClaimScreens.chatDialogId(chat);
        final DialogsActivity list = dialogId == 0 ? null : listUnder(chat);
        if (list != null) {
            reveal(list, dialogId, false);
        }
    }

    static void reveal(DialogsActivity list, long dialogId, boolean center) {
        final RecyclerListView listView = list.supportMainList();
        final DialogsAdapter adapter = list.supportMainAdapter();
        if (list.supportIsSearchShown() || listView == null || adapter == null
            || !(listView.getLayoutManager() instanceof LinearLayoutManager)) {
            return;
        }
        final int position = adapter.findDialogPosition(dialogId);
        if (position < 0) {
            return;
        }
        final LinearLayoutManager manager = (LinearLayoutManager) listView.getLayoutManager();
        final View row = manager.findViewByPosition(position);
        final int rowHeight = row != null ? row.getHeight() : childHeight(listView);
        final int margin = AndroidUtilities.dp(SAFE_MARGIN_DP);
        final int visibleHeight = listView.getHeight() - listView.getPaddingTop() - listView.getPaddingBottom();
        if (center) {
            manager.scrollToPositionWithOffset(position, Math.max(0, (visibleHeight - rowHeight) / 2));
            return;
        }
        final boolean above;
        if (row != null) {
            final int top = row.getTop() - listView.getPaddingTop();
            if (top >= margin && top + rowHeight <= visibleHeight - margin) {
                return;
            }
            above = top + rowHeight / 2 < visibleHeight / 2;
        } else {
            above = position < manager.findFirstVisibleItemPosition();
        }
        manager.scrollToPositionWithOffset(position, above ? margin : visibleHeight - rowHeight - margin);
    }

    static boolean openChat(BaseFragment from, long dialogId) {
        final Bundle args = chatArgs(dialogId);
        return args != null
            && from.getMessagesController().checkCanOpenChat(args, from)
            && from.presentFragment(new ChatActivity(args));
    }

    static Bundle chatArgs(long dialogId) {
        final Bundle args = new Bundle();
        if (DialogObject.isEncryptedDialog(dialogId)) {
            args.putInt("enc_id", DialogObject.getEncryptedChatId(dialogId));
        } else if (DialogObject.isUserDialog(dialogId)) {
            args.putLong("user_id", dialogId);
        } else if (DialogObject.isChatDialog(dialogId)) {
            args.putLong("chat_id", -dialogId);
        } else {
            return null;
        }
        return args;
    }

    static void openTopChat(DialogsActivity list) {
        final RecyclerListView listView = list.supportMainList();
        final DialogsAdapter adapter = list.supportMainAdapter();
        if (listView == null || adapter == null) {
            return;
        }
        for (int position = 0; position < adapter.getItemCount(); position++) {
            final Object item = adapter.getItem(position);
            if (item instanceof TLRPC.Dialog && !(item instanceof TLRPC.TL_dialogFolder)) {
                final RecyclerView.LayoutManager manager = listView.getLayoutManager();
                final View view = manager == null ? null : manager.findViewByPosition(position);
                list.supportClickRow(view, position, adapter);
                return;
            }
        }
    }

    static void openPreview(DialogsActivity list, ChatActivity preview) {
        final long dialogId = preview.getDialogId();
        final RecyclerListView listView = rowsList(list);
        final View row = listView == null ? null : visibleRow(listView, dialogId);
        preview.finishPreviewFragment();
        if (row != null) {
            list.supportClickRow(row, listView.getChildAdapterPosition(row), listView.getAdapter());
        } else {
            openChat(list, dialogId);
        }
    }

    static void movePreview(
        DialogsActivity list,
        ChatActivity preview,
        SupportController support,
        boolean downward
    ) {
        final long target = support.listNeighbour(preview.getDialogId(), filterId(list), downward);
        if (target == SupportChatWalk.NO_TARGET) {
            return;
        }
        reveal(list, target, false);
        final RecyclerListView listView = rowsList(list);
        final View row = listView == null ? null : visibleRow(listView, target);
        if (row instanceof DialogCell) {
            preview.finishPreviewFragment();
            list.showChatPreview((DialogCell) row);
        }
    }

    private static RecyclerListView rowsList(DialogsActivity list) {
        if (!list.supportIsSearchShown()) {
            return list.supportMainList();
        }
        final SearchViewPager pager = list.supportSearchPager();
        return pager == null ? null : pager.searchListView;
    }

    private static View visibleRow(RecyclerListView listView, long dialogId) {
        for (int i = 0; i < listView.getChildCount(); i++) {
            final View child = listView.getChildAt(i);
            final long id = child instanceof DialogCell
                ? ((DialogCell) child).getDialogId()
                : child instanceof ProfileSearchCell ? ((ProfileSearchCell) child).getDialogId() : 0;
            if (id == dialogId && listView.getChildAdapterPosition(child) != RecyclerView.NO_POSITION) {
                return child;
            }
        }
        return null;
    }

    private static int childHeight(RecyclerListView listView) {
        return listView.getChildCount() > 0 ? listView.getChildAt(0).getHeight() : 0;
    }

    private static int filterId(DialogsActivity list) {
        final DialogsAdapter adapter = list.supportMainAdapter();
        final int type = adapter == null ? 0 : adapter.getDialogsType();
        if (type != DialogsActivity.DIALOGS_TYPE_FOLDER1 && type != DialogsActivity.DIALOGS_TYPE_FOLDER2) {
            return 0;
        }
        final MessagesController.DialogFilter filter = list.getMessagesController()
            .selectedDialogFilter[type == DialogsActivity.DIALOGS_TYPE_FOLDER1 ? 0 : 1];
        return filter == null ? 0 : filter.id;
    }
}
