package org.telegram.messenger.supportmode;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.List;

public final class SupportCommonGroupBans {

    private SupportCommonGroupBans() {
    }

    public static SupportCommonGroupsRules.Kind kindOf(TLRPC.Chat chat) {
        if (chat == null || ChatObject.isCommunity(chat)) {
            return SupportCommonGroupsRules.Kind.OTHER;
        }
        if (ChatObject.isChannel(chat)) {
            return chat.megagroup ? SupportCommonGroupsRules.Kind.SUPERGROUP : SupportCommonGroupsRules.Kind.BROADCAST;
        }
        return SupportCommonGroupsRules.Kind.BASIC_GROUP;
    }

    public static boolean canModerate(TLRPC.Chat chat, long currentChatId) {
        if (chat == null) {
            return false;
        }
        final boolean canBanUsers = chat.admin_rights != null && chat.admin_rights.ban_users;
        return SupportCommonGroupsRules.canModerate(kindOf(chat), chat.id, currentChatId, chat.creator, canBanUsers);
    }

    public static void fetch(int account, TLRPC.User user, long currentChatId, Utilities.Callback<ArrayList<TLRPC.Chat>> done) {
        final TLRPC.TL_messages_getCommonChats req = new TLRPC.TL_messages_getCommonChats();
        req.user_id = MessagesController.getInstance(account).getInputUser(user);
        req.max_id = 0;
        req.limit = SupportCommonGroupsRules.LIMIT;
        ConnectionsManager.getInstance(account).sendRequest(req, (res, err) -> AndroidUtilities.runOnUIThread(() -> {
            if (!(res instanceof TLRPC.messages_Chats)) {
                FileLog.d("SupportCommonGroupBans account " + account + " common chats failed"
                    + (err != null ? ": " + err.text : ""));
                return;
            }
            final ArrayList<TLRPC.Chat> chats = ((TLRPC.messages_Chats) res).chats;
            MessagesController.getInstance(account).putChats(chats, false);
            final ArrayList<TLRPC.Chat> groups = new ArrayList<>();
            for (TLRPC.Chat chat : chats) {
                if (canModerate(chat, currentChatId)) {
                    groups.add(chat);
                }
            }
            FileLog.d("SupportCommonGroupBans account " + account + " common chats " + chats.size()
                + ", can ban in " + groups.size());
            done.run(groups);
        }));
    }

    public static void banInOrder(int account, List<TLRPC.Chat> groups, TLRPC.User user, TLRPC.TL_chatBannedRights restriction) {
        if (groups.isEmpty() || user == null) {
            return;
        }
        banFrom(account, new ArrayList<>(groups), 0, 0, user, restriction != null ? restriction : fullBanRights());
    }

    private static void banFrom(int account, List<TLRPC.Chat> groups, int index, int succeeded,
                                TLRPC.User user, TLRPC.TL_chatBannedRights rights) {
        if (index >= groups.size()) {
            FileLog.d("SupportCommonGroupBans account " + account + " banned in " + succeeded
                + " of " + groups.size() + " groups");
            return;
        }
        final TLRPC.TL_channels_editBanned req = new TLRPC.TL_channels_editBanned();
        req.channel = MessagesController.getInputChannel(groups.get(index));
        req.participant = MessagesController.getInputPeer(user);
        req.banned_rights = rights;
        ConnectionsManager.getInstance(account).sendRequest(req, (res, err) -> {
            final boolean ok = err == null && res instanceof TLRPC.Updates;
            if (ok) {
                MessagesController.getInstance(account).processUpdates((TLRPC.Updates) res, false);
            } else {
                FileLog.d("SupportCommonGroupBans account " + account + " group " + (index + 1)
                    + " failed" + (err != null ? ": " + err.text : ""));
            }
            AndroidUtilities.runOnUIThread(() -> banFrom(account, groups, index + 1, succeeded + (ok ? 1 : 0), user, rights));
        });
    }

    private static TLRPC.TL_chatBannedRights fullBanRights() {
        final TLRPC.TL_chatBannedRights rights = new TLRPC.TL_chatBannedRights();
        rights.view_messages = true;
        rights.send_media = true;
        rights.send_messages = true;
        rights.send_stickers = true;
        rights.send_gifs = true;
        rights.send_games = true;
        rights.send_inline = true;
        rights.embed_links = true;
        rights.pin_messages = true;
        rights.send_polls = true;
        rights.invite_users = true;
        rights.change_info = true;
        rights.edit_rank = true;
        rights.send_reactions = true;
        return rights;
    }
}
