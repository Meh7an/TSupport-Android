package org.telegram.ui.supportmode;

import android.text.TextUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportCommonGroupBans;
import org.telegram.messenger.supportmode.SupportCommonGroupsRules;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.Components.UItem;
import org.telegram.ui.Components.UniversalAdapter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class SupportCommonGroupsSection {

    private static final int ITEM_ACTION = 4;

    private final int account;
    private final TLRPC.User user;
    private final ArrayList<TLRPC.Chat> groups = new ArrayList<>();
    private final HashSet<Long> checkedIds = new HashSet<>();

    private SupportCommonGroupsSection(int account, TLRPC.User user) {
        this.account = account;
        this.user = user;
    }

    public static SupportCommonGroupsSection create(int account, TLRPC.Chat inChat, boolean monoforum,
                                                    List<TLObject> participants, boolean banOffered, Runnable onLoaded) {
        final boolean firstIsUser = !participants.isEmpty() && participants.get(0) instanceof TLRPC.User;
        if (inChat == null || !SupportCommonGroupsRules.applies(SupportController.getInstance(account).isActive(),
            participants.size(), firstIsUser, monoforum, banOffered)) {
            return null;
        }
        final SupportCommonGroupsSection section = new SupportCommonGroupsSection(account, (TLRPC.User) participants.get(0));
        SupportCommonGroupBans.fetch(account, section.user, inChat.id, loaded -> {
            section.groups.clear();
            section.groups.addAll(loaded);
            if (!loaded.isEmpty() && onLoaded != null) {
                onLoaded.run();
            }
        });
        return section;
    }

    public void fill(ArrayList<UItem> items, boolean banSelected) {
        if (groups.isEmpty() || !banSelected) {
            return;
        }
        final int lastType = items.isEmpty() ? -1 : items.get(items.size() - 1).viewType;
        if (lastType != UniversalAdapter.VIEW_TYPE_SHADOW && lastType != UniversalAdapter.VIEW_TYPE_SHADOW_COLLAPSE_BUTTON) {
            items.add(UItem.asShadow(null));
        }
        items.add(UItem.asHeader(LocaleController.getString(R.string.SupportAlsoBanHeader)));
        for (int i = 0; i < groups.size(); i++) {
            final TLRPC.Chat group = groups.get(i);
            items.add(UItem.asUserCheckbox(ITEM_ACTION << 24 | i, group)
                .setChecked(checkedIds.contains(group.id)));
        }
    }

    public boolean onClick(UItem item) {
        if (item.viewType != UniversalAdapter.VIEW_TYPE_USER_CHECKBOX || item.id >>> 24 != ITEM_ACTION) {
            return false;
        }
        final int index = item.id & 0xffffff;
        if (index < groups.size()) {
            final long id = groups.get(index).id;
            if (!checkedIds.remove(id)) {
                checkedIds.add(id);
            }
        }
        return true;
    }

    public void apply(boolean banSelected, TLRPC.TL_chatBannedRights restriction) {
        SupportCommonGroupBans.banInOrder(account, chatsToBan(banSelected), user, restriction);
    }

    public static String withToastLine(SupportCommonGroupsSection section, String subtitle, boolean banSelected) {
        if (section == null) {
            return subtitle;
        }
        final int count = section.chatsToBan(banSelected).size();
        if (count == 0) {
            return subtitle;
        }
        final String line = LocaleController.formatPluralString("SupportAlsoBanned", count);
        return TextUtils.isEmpty(subtitle) ? line : subtitle + "\n" + line;
    }

    private ArrayList<TLRPC.Chat> chatsToBan(boolean banSelected) {
        return SupportCommonGroupsRules.chatsToBan(groups, chat -> chat.id, checkedIds, banSelected);
    }
}
