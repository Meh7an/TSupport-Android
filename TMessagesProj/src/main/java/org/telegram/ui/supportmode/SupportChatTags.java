package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportTagsExpansion;
import org.telegram.messenger.supportmode.SupportTrailingTags;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.RecyclerListView;
import org.telegram.ui.Components.URLSpanNoUnderline;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SupportChatTags {

    public static final int OPTION_COPY_TAGS = 4200;

    private final ChatActivity chat;
    private final SupportController controller;
    private final HashMap<Integer, Boolean> toggles = new HashMap<>();
    private boolean shows;
    private boolean collapses;
    private boolean held;

    private SupportChatTags(ChatActivity chat, SupportController controller) {
        this.chat = chat;
        this.controller = controller;
        this.shows = controller.showsTrailingTags();
        this.collapses = controller.collapsesMiddleTags();
    }

    public static SupportChatTags create(ChatActivity chat) {
        final SupportController controller = SupportController.getInstance(chat.getCurrentAccount());
        if (!controller.isActive()) {
            return null;
        }
        return new SupportChatTags(chat, controller);
    }

    public boolean settingsChanged() {
        final boolean nowShows = controller.showsTrailingTags();
        final boolean nowCollapses = controller.collapsesMiddleTags();
        if (nowShows == shows && nowCollapses == collapses) {
            return false;
        }
        shows = nowShows;
        collapses = nowCollapses;
        return true;
    }

    public boolean holdChanged(boolean hold) {
        if (hold == held) {
            return false;
        }
        held = hold;
        controller.holdTags(chat.getDialogId(), hold);
        return true;
    }

    public void release() {
        holdChanged(false);
    }

    public void onRows(ArrayList<MessageObject> messages, MessageObject divider, boolean reachesStart, boolean reachesEnd) {
        final List<SupportTagsExpansion.Item> items = new ArrayList<>(messages.size());
        boolean tagged = false;
        for (int i = 0, size = messages.size(); i < size; i++) {
            final MessageObject message = messages.get(i);
            tagged |= message.supportTags != null;
            items.add(new SupportTagsExpansion.Item(message.getId(), message.hasValidGroupId() ? message.getGroupId() : 0, message.supportTags != null));
        }
        if (!tagged) {
            return;
        }
        final int dividerIndex = divider == null ? -1 : messages.indexOf(divider);
        final Set<Integer> expanded = SupportTagsExpansion.expandedIds(items, dividerIndex, collapses, reachesStart, reachesEnd);
        final Set<MessageObject> changed = new HashSet<>();
        for (int i = 0, size = messages.size(); i < size; i++) {
            final MessageObject message = messages.get(i);
            if (message.supportTags == null) {
                continue;
            }
            final Boolean toggled = toggles.get(message.getId());
            if (SupportTagsRow.setExpanded(message, toggled != null ? toggled : expanded.contains(message.getId()))) {
                message.forceUpdate = true;
                changed.add(message);
            }
        }
        if (!changed.isEmpty()) {
            AndroidUtilities.runOnUIThread(() -> refresh(changed));
        }
    }

    public void onPress(ChatMessageCell cell, SupportTagsRow row, int pill, boolean longPress) {
        final ChatMessageCell.ChatMessageCellDelegate delegate = cell.getDelegate();
        if (delegate == null) {
            return;
        }
        if (row.isToggle(pill)) {
            if (longPress) {
                return;
            }
            final boolean expanded = !row.isExpanded();
            toggles.put(row.owner.getId(), expanded);
            SupportTagsRow.setExpanded(row.owner, expanded);
            delegate.forceUpdate(cell, true);
            return;
        }
        final String hashtag = row.hashtag(pill);
        if (longPress) {
            AndroidUtilities.addToClipboard(hashtag);
            BulletinFactory.of(chat).createCopyBulletin(getString(R.string.HashtagCopied)).show();
            return;
        }
        delegate.didPressUrl(cell, new URLSpanNoUnderline(hashtag), false);
    }

    public void addCopyItem(MessageObject selected, MessageObject.GroupedMessages group, ArrayList<Integer> icons, ArrayList<CharSequence> items, ArrayList<Integer> options) {
        if (SupportTrailingTags.taggedMessage(selected, group) == null) {
            return;
        }
        final int copy = options.indexOf(ChatActivity.OPTION_COPY);
        if (copy < 0) {
            return;
        }
        options.add(copy + 1, OPTION_COPY_TAGS);
        items.add(copy + 1, getString(R.string.SupportTagsCopy));
        icons.add(copy + 1, R.drawable.msg_copy);
    }

    public void copyTags(MessageObject selected, MessageObject.GroupedMessages group) {
        final MessageObject tagged = SupportTrailingTags.taggedMessage(selected, group);
        if (tagged == null) {
            return;
        }
        AndroidUtilities.addToClipboard(tagged.supportTags.copyText);
        AndroidUtilities.runOnUIThread(() -> BulletinFactory.of(chat).createCopyBulletin(getString(R.string.TextCopied)).show(), 200);
    }

    private void refresh(Set<MessageObject> changed) {
        final RecyclerListView list = chat.getChatListView();
        if (list == null) {
            return;
        }
        for (int i = 0, count = list.getChildCount(); i < count; i++) {
            final View child = list.getChildAt(i);
            if (!(child instanceof ChatMessageCell)) {
                continue;
            }
            final ChatMessageCell cell = (ChatMessageCell) child;
            final SupportTagsRow captionRow = cell.captionLayout == null ? null : cell.captionLayout.supportTagsRow;
            if ((changed.contains(cell.getMessageObject()) || captionRow != null && changed.contains(captionRow.owner)) && cell.getDelegate() != null) {
                cell.getDelegate().forceUpdate(cell, true);
            }
        }
    }
}
