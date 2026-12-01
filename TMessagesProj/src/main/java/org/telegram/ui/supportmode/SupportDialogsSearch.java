package org.telegram.ui.supportmode;

import android.content.Context;
import android.content.DialogInterface;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.HashtagSearchController;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportActiveChats;
import org.telegram.messenger.supportmode.SupportChatHistory;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportSearchReads;
import org.telegram.messenger.supportmode.SupportSearchResults;
import org.telegram.messenger.supportmode.SupportSearchRules;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ActionBar.ThemeBind;
import org.telegram.ui.Adapters.DialogsSearchAdapter;
import org.telegram.ui.Cells.DialogCell;
import org.telegram.ui.Cells.GraySectionCell;
import org.telegram.ui.Cells.TextCell;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.DialogsActivity;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;

public final class SupportDialogsSearch
    implements SupportSearchResults.Source, NotificationCenter.NotificationCenterDelegate {

    public static final int VIEW_TYPE_HASHTAG = 11;

    private static final long REFRESH_DELAY_MS = 300;
    private static final int REFRESH_MASK = MessagesController.UPDATE_MASK_READ_DIALOG_MESSAGE
        | MessagesController.UPDATE_MASK_NEW_MESSAGE;

    private final int account;
    private final DialogsSearchAdapter adapter;
    private final boolean eligible;
    private final ArrayList<String> hashtags = new ArrayList<>();
    private final ArrayList<MessageObject> posts = new ArrayList<>();
    private final ArrayList<SupportActiveChats.Row> active = new ArrayList<>();
    private final Runnable refresh = this::refresh;
    private final SupportSearchBeside beside;
    private String query;
    private boolean attached;
    private boolean refreshScheduled;

    private ArrayList<MessageObject> grouped = new ArrayList<>();
    private List<MessageObject> groupedFrom;
    private int groupedSize = -1;
    private MessageObject groupedFirst;
    private MessageObject groupedLast;
    private int groupedPeers = -1;

    public SupportDialogsSearch(
        int account,
        DialogsSearchAdapter adapter,
        int messagesSearch,
        int dialogsType
    ) {
        this.account = account;
        this.adapter = adapter;
        this.eligible = messagesSearch == 1 && dialogsType == DialogsActivity.DIALOGS_TYPE_DEFAULT;
        this.beside = new SupportSearchBeside(account, this, adapter);
    }

    public boolean applies() {
        return eligible
            && support().isActive()
            && (adapter.delegate == null || adapter.delegate.getSearchForumDialogId() == 0);
    }

    public boolean oneRowPerChat() {
        return applies() && !support().showsAllSearchResults();
    }

    public void onQuery(String text) {
        query = text;
        posts.clear();
        hashtags.clear();
        refreshActive();
        if (text == null || text.isEmpty()) {
            final SupportSearchReads reads = support().getSearchReads();
            if (reads != null) {
                reads.resetRequests();
            }
            return;
        }
        if (applies()) {
            hashtags.addAll(SupportSearchRules.recentHashtags(history().history, text));
        }
    }

    public ArrayList<MessageObject> posts(ArrayList<MessageObject> stock) {
        return applies() ? posts : stock;
    }

    public int headCount() {
        return hashtags.size();
    }

    public int activeCount() {
        return active.isEmpty() ? 0 : active.size() + 1;
    }

    public Object activeItem(int index) {
        if (index <= 0 || index > active.size()) {
            return null;
        }
        final long dialogId = active.get(index - 1).dialogId;
        final MessagesController controller = MessagesController.getInstance(account);
        if (DialogObject.isEncryptedDialog(dialogId)) {
            return controller.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
        }
        if (DialogObject.isUserDialog(dialogId)) {
            return controller.getUser(dialogId);
        }
        return controller.getChat(-dialogId);
    }

    public void bindActiveHeader(GraySectionCell cell) {
        cell.setText(LocaleController.getString(R.string.SupportActiveChatsHeader));
    }

    public boolean selectActive(int index) {
        if (index <= 0 || index > active.size()) {
            return false;
        }
        final SupportActiveChats.Row row = active.get(index - 1);
        final SupportChatHistory chatHistory = support().getChatHistory();
        if (chatHistory != null) {
            chatHistory.select(row.index, row.dialogId);
        }
        return true;
    }

    private boolean refreshActive() {
        final ArrayList<Long> before = activeIds();
        active.clear();
        final SupportChatHistory chatHistory = support().getChatHistory();
        if (applies() && (query == null || query.isEmpty()) && adapter.supportFolderId() == 0
            && chatHistory != null) {
            active.addAll(SupportActiveChats.rows(chatHistory.dialogIds(), this::isKnown));
        }
        return !before.equals(activeIds());
    }

    private ArrayList<Long> activeIds() {
        final ArrayList<Long> ids = new ArrayList<>(active.size());
        for (SupportActiveChats.Row row : active) {
            ids.add(row.dialogId);
        }
        return ids;
    }

    private boolean isKnown(long dialogId) {
        final MessagesController controller = MessagesController.getInstance(account);
        if (DialogObject.isEncryptedDialog(dialogId)) {
            return controller.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId)) != null;
        }
        if (DialogObject.isUserDialog(dialogId)) {
            return controller.getUser(dialogId) != null;
        }
        return controller.getChat(-dialogId) != null;
    }

    public int tailCount() {
        return posts.isEmpty() ? 0 : posts.size() + 1;
    }

    public String hashtagAt(int position) {
        return position >= 0 && position < hashtags.size() ? hashtags.get(position) : null;
    }

    public int tailStart(int itemCount) {
        return itemCount - tailCount();
    }

    public Object tailItem(int position, int itemCount) {
        final int start = tailStart(itemCount);
        return position == start ? null : posts.get(position - start - 1);
    }

    public int tailViewType(int position, int itemCount) {
        return position == tailStart(itemCount)
            ? DialogsSearchAdapter.VIEW_TYPE_GRAY_SECTION
            : DialogsSearchAdapter.VIEW_TYPE_PUBLIC_POST;
    }

    public boolean isTail(int position, int itemCount) {
        return tailCount() > 0 && position >= tailStart(itemCount);
    }

    public ArrayList<MessageObject> messages(
        ArrayList<MessageObject> raw,
        List<?> recent,
        List<?> local,
        List<?> localServer,
        List<?> global
    ) {
        if (!oneRowPerChat()) {
            return raw;
        }
        final int peers = recent.size() + local.size() + localServer.size() + global.size();
        final MessageObject first = raw.isEmpty() ? null : raw.get(0);
        final MessageObject last = raw.isEmpty() ? null : raw.get(raw.size() - 1);
        if (groupedFrom == raw && groupedSize == raw.size() && groupedFirst == first
            && groupedLast == last && groupedPeers == peers) {
            return grouped;
        }
        final HashSet<Long> shown = new HashSet<>(peers);
        addChats(shown, recent);
        addChats(shown, local);
        addChats(shown, localServer);
        addChats(shown, global);
        grouped = SupportSearchRules.onePerChat(raw, this::rowChat, row -> row.deleted, shown);
        groupedFrom = raw;
        groupedSize = raw.size();
        groupedFirst = first;
        groupedLast = last;
        groupedPeers = peers;
        return grouped;
    }

    public void onMessagesLoaded(ArrayList<MessageObject> shown) {
        if (!oneRowPerChat()) {
            return;
        }
        final SupportSearchReads reads = support().getSearchReads();
        if (reads == null) {
            return;
        }
        final ArrayList<Long> chats = new ArrayList<>(shown.size());
        for (int i = 0, n = shown.size(); i < n; i++) {
            chats.add(rowChat(shown.get(i)));
        }
        reads.fetchMissing(chats, adapter::notifyDataSetChanged);
    }

    public long bindRow(DialogCell cell, MessageObject message, boolean messageRow) {
        final boolean row = messageRow && message != null && oneRowPerChat();
        if (!row) {
            cell.setSupportSearchRow(false, 0, false);
            return message == null ? 0 : message.getDialogId();
        }
        final long chat = rowChat(message);
        final SupportSearchReads reads = support().getSearchReads();
        cell.setSupportSearchRow(
            true,
            reads == null ? 0 : reads.unreadCount(chat),
            reads != null && reads.unreadMark(chat)
        );
        return chat;
    }

    public String messagesTitle(String stock) {
        return oneRowPerChat() ? LocaleController.getString(R.string.SupportSearchResults) : stock;
    }

    public long openChat(MessageObject message) {
        return rowChat(message);
    }

    public void onRowOpened(int position) {
        beside.onRowOpened(position);
    }

    public void setOpenedChat(long dialogId) {
        beside.setOpenedChat(dialogId);
    }

    public int walk(boolean downward) {
        return beside.walk(downward);
    }

    public void markRow(View view, int position) {
        beside.mark(view, position);
    }

    boolean hasQuery() {
        return query != null && !query.trim().isEmpty();
    }

    public void saveHashtag(CharSequence text) {
        if (!applies() || text == null) {
            return;
        }
        final String hashtag = SupportSearchRules.searchedHashtag(text.toString());
        if (hashtag == null) {
            return;
        }
        history().putToHistory(hashtag);
        FileLog.d("SupportDialogsSearch account " + account + " saved a searched hashtag");
        if (query != null) {
            onQuery(query);
            adapter.notifyDataSetChanged();
        }
    }

    public void setShown(boolean shown) {
        support().setSearchResults(this, shown);
        if (shown && refreshActive()) {
            adapter.notifyDataSetChanged();
        }
    }

    @Override
    public long[] resultChats() {
        if (!applies() || query == null || query.trim().isEmpty()) {
            return null;
        }
        final ArrayList<Long> chats = new ArrayList<>();
        adapter.collectSupportResultChats(chats);
        return SupportSearchRules.distinctChats(chats);
    }

    public void addChats(Collection<Long> chats, List<?> rows) {
        for (int i = 0, n = rows.size(); i < n; i++) {
            final long dialogId = dialogIdOf(rows.get(i));
            if (dialogId != 0) {
                chats.add(dialogId);
            }
        }
    }

    public void addMessageChats(List<Long> chats, List<MessageObject> messages) {
        for (int i = 0, n = messages.size(); i < n; i++) {
            chats.add(rowChat(messages.get(i)));
        }
    }

    public boolean onLongClick(BaseFragment fragment, View view, int position, Object item) {
        if (!applies()) {
            return false;
        }
        if (position < headCount()) {
            confirmRemove(fragment, hashtags.get(position));
            return true;
        }
        if (item instanceof MessageObject) {
            showResultsMenu(fragment, view);
            return true;
        }
        return false;
    }

    public static View createHashtagCell(Context context) {
        final TextCell cell = new TextCell(context);
        ThemeBind.backgroundColor(cell, Theme.key_windowBackgroundWhite);
        return cell;
    }

    public void bindHashtag(View view, int position) {
        final String hashtag = hashtags.get(position);
        final int icon = hashtag.startsWith("$") ? R.drawable.menu_cashtag : R.drawable.menu_hashtag;
        ((TextCell) view).setTextAndIcon(hashtag.substring(1), icon, position != headCount() - 1);
    }

    public void attach(RecyclerView list) {
        beside.attach(list);
        if (attached) {
            return;
        }
        attached = true;
        final NotificationCenter center = NotificationCenter.getInstance(account);
        center.addObserver(this, NotificationCenter.updateInterfaces);
        center.addObserver(this, NotificationCenter.dialogsNeedReload);
        center.addObserver(this, NotificationCenter.notificationsSettingsUpdated);
    }

    public void detach(RecyclerView list) {
        beside.detach(list);
        if (!attached) {
            return;
        }
        attached = false;
        final NotificationCenter center = NotificationCenter.getInstance(account);
        center.removeObserver(this, NotificationCenter.updateInterfaces);
        center.removeObserver(this, NotificationCenter.dialogsNeedReload);
        center.removeObserver(this, NotificationCenter.notificationsSettingsUpdated);
        AndroidUtilities.cancelRunOnUIThread(refresh);
        refreshScheduled = false;
    }

    @Override
    public void didReceivedNotification(int id, int notificationAccount, Object... args) {
        final boolean showsActive = applies() && (query == null || query.isEmpty());
        if (!showsActive && (!oneRowPerChat() || grouped.isEmpty())) {
            return;
        }
        if (id == NotificationCenter.updateInterfaces) {
            final int mask = (Integer) args[0];
            if ((mask & REFRESH_MASK) == 0) {
                return;
            }
        }
        if (!refreshScheduled) {
            refreshScheduled = true;
            AndroidUtilities.runOnUIThread(refresh, REFRESH_DELAY_MS);
        }
    }

    private void refresh() {
        refreshScheduled = false;
        final boolean changed = refreshActive();
        if (changed || !active.isEmpty() || oneRowPerChat() && !grouped.isEmpty()) {
            adapter.notifyDataSetChanged();
        }
    }

    private void showResultsMenu(BaseFragment fragment, View view) {
        final boolean all = support().showsAllSearchResults();
        final String text = LocaleController.getString(
            all ? R.string.SupportSearchOnePerChat : R.string.SupportSearchAllMessages
        );
        ItemOptions.makeOptions(fragment, view)
            .add(text, () -> {
                support().setAllSearchResults(!all);
                FileLog.d("SupportDialogsSearch account " + account + " all results " + !all);
                adapter.notifyDataSetChanged();
                onMessagesLoaded(adapter.supportShownMessages());
            })
            .show();
    }

    private void confirmRemove(BaseFragment fragment, String hashtag) {
        final AlertDialog.Builder builder =
            new AlertDialog.Builder(fragment.getParentActivity(), fragment.getResourceProvider());
        builder.setTitle(LocaleController.getString(R.string.ClearSearchSingleAlertTitle));
        builder.setMessage(LocaleController.formatString(
            R.string.ClearSearchSingleHashtagAlertText,
            hashtag
        ));
        builder.setPositiveButton(LocaleController.getString(R.string.ClearSearchRemove), (d, i) -> {
            history().removeHashtagFromHistory(hashtag);
            onQuery(query);
            adapter.notifyDataSetChanged();
        });
        builder.setNegativeButton(LocaleController.getString(R.string.Cancel), null);
        final AlertDialog dialog = builder.create();
        fragment.showDialog(dialog);
        final TextView button = (TextView) dialog.getButton(DialogInterface.BUTTON_POSITIVE);
        if (button != null) {
            ThemeBind.textColor(button, Theme.key_text_RedBold, fragment.getResourceProvider());
        }
    }

    long rowChat(MessageObject message) {
        return support().searchRowChat(message);
    }

    static long dialogIdOf(Object row) {
        if (row instanceof DialogsSearchAdapter.RecentSearchObject) {
            return ((DialogsSearchAdapter.RecentSearchObject) row).did;
        }
        if (row instanceof TLRPC.User) {
            return ((TLRPC.User) row).id;
        }
        if (row instanceof TLRPC.Chat) {
            return -((TLRPC.Chat) row).id;
        }
        if (row instanceof TLRPC.EncryptedChat) {
            return DialogObject.makeEncryptedDialogId(((TLRPC.EncryptedChat) row).id);
        }
        return 0;
    }

    private HashtagSearchController history() {
        return HashtagSearchController.getInstance(account);
    }

    private SupportController support() {
        return SupportController.getInstance(account);
    }
}
