package org.telegram.ui.supportmode;

import android.view.View;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.supportmode.SupportSearchSelection;
import org.telegram.messenger.supportmode.SupportSearchSelection.Row;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Adapters.DialogsSearchAdapter;
import org.telegram.ui.Cells.DialogCell;
import org.telegram.ui.Cells.ProfileSearchCell;

import java.util.ArrayList;

public final class SupportSearchBeside {

    public static final int NOT_SHOWN = -2;
    public static final int NO_ROW = -1;

    private static final int SCROLL_MARGIN_DP = 16;

    private final int account;
    private final SupportDialogsSearch search;
    private final DialogsSearchAdapter adapter;
    private RecyclerView list;
    private long openDialogId;
    private Row selected;
    private Row opened;

    SupportSearchBeside(int account, SupportDialogsSearch search, DialogsSearchAdapter adapter) {
        this.account = account;
        this.search = search;
        this.adapter = adapter;
    }

    void attach(RecyclerView list) {
        this.list = list;
    }

    void detach(RecyclerView list) {
        if (this.list == list) {
            this.list = null;
        }
    }

    void onRowOpened(int position) {
        if (!applies()) {
            return;
        }
        final Row row = rowAt(position);
        if (row == null) {
            return;
        }
        opened = row;
        if (row.dialogId == openDialogId) {
            selected = row;
            refreshVisible();
        }
    }

    void setOpenedChat(long dialogId) {
        final boolean changed = dialogId != openDialogId;
        openDialogId = dialogId;
        if (!applies()) {
            return;
        }
        final ArrayList<Row> walk = walkRows();
        if (opened != null && opened.dialogId == dialogId) {
            selected = opened;
            opened = null;
        } else {
            selected = SupportSearchSelection.follow(walk, selected, dialogId);
        }
        refreshVisible();
        if (changed && dialogId != 0) {
            scrollTo(SupportSearchSelection.scrollRow(walk, selected, dialogId));
        }
    }

    int walk(boolean downward) {
        if (!applies() || !search.hasQuery()) {
            return NOT_SHOWN;
        }
        final Row target = SupportSearchSelection.step(walkRows(), selected, downward);
        if (target == null) {
            return NO_ROW;
        }
        selected = target;
        opened = target;
        refreshVisible();
        scrollTo(target);
        return target.position;
    }

    void mark(View view, int position) {
        if (!applies()) {
            return;
        }
        markView(view, isOpenRow(position));
    }

    private boolean applies() {
        return AndroidUtilities.isTablet() && search.applies();
    }

    private boolean isOpenRow(int position) {
        if (openDialogId == 0 || !search.hasQuery()) {
            return false;
        }
        final Row row = rowAt(position);
        return row != null && SupportSearchSelection.highlighted(
            row.dialogId,
            row.messageId,
            openDialogId,
            selected,
            search.oneRowPerChat()
        );
    }

    private ArrayList<Row> walkRows() {
        final ArrayList<Row> rows = new ArrayList<>();
        if (search.hasQuery()) {
            for (int position = 0, n = adapter.getItemCount(); position < n; position++) {
                final Row row = rowAt(position);
                if (row != null) {
                    rows.add(row);
                }
            }
        }
        return SupportSearchSelection.walkRows(rows, search.oneRowPerChat());
    }

    private Row rowAt(int position) {
        if (position < 0 || position >= adapter.getItemCount()) {
            return null;
        }
        final int type = adapter.getItemViewType(position);
        final Object item = adapter.getItem(position);
        long dialogId = 0;
        int messageId = 0;
        if (type == DialogsSearchAdapter.VIEW_TYPE_PROFILE_CELL
            && !adapter.isGlobalSearch(position)) {
            dialogId = SupportDialogsSearch.dialogIdOf(item);
        } else if (type == DialogsSearchAdapter.VIEW_TYPE_DIALOG_CELL
            && item instanceof MessageObject) {
            final MessageObject message = (MessageObject) item;
            dialogId = search.rowChat(message);
            messageId = message.getId();
        }
        if (dialogId == 0 || isForum(dialogId)) {
            return null;
        }
        return new Row(dialogId, messageId, position);
    }

    private boolean isForum(long dialogId) {
        if (dialogId >= 0) {
            return false;
        }
        final TLRPC.Chat chat = MessagesController.getInstance(account).getChat(-dialogId);
        return ChatObject.isForum(chat) || ChatObject.isMonoForum(chat);
    }

    private void refreshVisible() {
        if (list == null) {
            return;
        }
        for (int i = 0, n = list.getChildCount(); i < n; i++) {
            final View child = list.getChildAt(i);
            final int position = list.getChildAdapterPosition(child);
            if (position != RecyclerView.NO_POSITION) {
                markView(child, isOpenRow(position));
            }
        }
    }

    private void scrollTo(Row row) {
        if (row == null || list == null || list.getLayoutManager() == null) {
            return;
        }
        final View view = list.getLayoutManager().findViewByPosition(row.position);
        if (view == null) {
            list.smoothScrollToPosition(row.position);
            return;
        }
        final int dy = SupportSearchSelection.scrollBy(
            view.getTop(),
            view.getBottom(),
            list.getPaddingTop(),
            list.getHeight() - list.getPaddingBottom(),
            AndroidUtilities.dp(SCROLL_MARGIN_DP)
        );
        if (dy != 0) {
            list.smoothScrollBy(0, dy);
        }
    }

    private static void markView(View view, boolean open) {
        if (view instanceof DialogCell) {
            ((DialogCell) view).setDialogSelected(open);
        } else if (view instanceof ProfileSearchCell) {
            ((ProfileSearchCell) view).setSupportOpenRow(open);
        }
    }
}
