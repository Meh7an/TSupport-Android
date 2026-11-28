package org.telegram.messenger.supportmode;

import static org.telegram.messenger.LocaleController.formatString;
import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.BaseController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class SupportTemplatesNotice extends BaseController {

    private static final long SERVICE_USER_ID = 777000;

    private static final SupportTemplatesNoticeText.Texts TEXTS = new NoticeTexts();

    private static final class NoticeTexts implements SupportTemplatesNoticeText.Texts {
        @Override
        public String title(String name) {
            return formatString(R.string.SupportTemplatesNoticeTitle, name);
        }

        @Override
        public String added() {
            return getString(R.string.SupportTemplatesNoticeAdded);
        }

        @Override
        public String modified() {
            return getString(R.string.SupportTemplatesNoticeModified);
        }

        @Override
        public String removed() {
            return getString(R.string.SupportTemplatesNoticeRemoved);
        }

        @Override
        public String question(String question) {
            return formatString(R.string.SupportTemplatesNoticeQuestion, question);
        }

        @Override
        public String keys(String keys) {
            return formatString(R.string.SupportTemplatesNoticeKeys, keys);
        }

        @Override
        public String answer(String answer) {
            return formatString(R.string.SupportTemplatesNoticeAnswer, answer);
        }

        @Override
        public String oldFile(String name) {
            return formatString(R.string.SupportTemplatesNoticeOldFile, name);
        }
    }

    SupportTemplatesNotice(int accountNum) {
        super(accountNum);
    }

    void post(String fileName, SupportTemplatesDelta delta) {
        final List<String> parts = SupportTemplatesUpdate.noticeParts(
            SupportTemplatesNoticeText.build(TEXTS, fileName, delta),
            SupportTemplatesUpdate.NOTICE_PART_LIMIT
        );
        if (parts.isEmpty()) {
            return;
        }
        final TLRPC.User stored = getMessagesStorage().getUserSync(SERVICE_USER_ID);
        final TLRPC.User user = stored != null ? stored : placeholderUser();
        if (stored == null) {
            getMessagesStorage().putUsersAndChats(
                Collections.singletonList(user), null, true, true
            );
        }
        final int now = getConnectionsManager().getCurrentTime();
        final ArrayList<TLRPC.Message> messages = new ArrayList<>();
        for (int i = 0; i < parts.size(); i++) {
            messages.add(message(parts.get(i), now - (parts.size() - 1 - i)));
        }
        getUserConfig().saveConfig(false);
        getMessagesStorage().putMessages(messages, true, true, false, 0, 0, 0);
        AndroidUtilities.runOnUIThread(() -> {
            if (getMessagesController().getUser(SERVICE_USER_ID) == null) {
                getMessagesController().putUser(user, stored != null);
            }
            final ArrayList<MessageObject> objects = new ArrayList<>();
            for (TLRPC.Message message : messages) {
                objects.add(new MessageObject(currentAccount, message, true, false));
            }
            getMessagesController().updateInterfaceWithMessages(SERVICE_USER_ID, objects, 0);
            getNotificationCenter().postNotificationName(NotificationCenter.dialogsNeedReload);
        });
    }

    private TLRPC.Message message(String text, int date) {
        final TLRPC.TL_message message = new TLRPC.TL_message();
        message.local_id = message.id = getUserConfig().getNewMessageId();
        message.unread = false;
        message.flags = TLRPC.MESSAGE_FLAG_HAS_FROM_ID;
        message.date = date;
        message.from_id = new TLRPC.TL_peerUser();
        message.from_id.user_id = SERVICE_USER_ID;
        message.peer_id = new TLRPC.TL_peerUser();
        message.peer_id.user_id = getUserConfig().getClientUserId();
        message.dialog_id = SERVICE_USER_ID;
        message.message = text;
        return message;
    }

    private static TLRPC.User placeholderUser() {
        final TLRPC.TL_user user = new TLRPC.TL_user();
        user.id = SERVICE_USER_ID;
        user.flags = TLObject.FLAG_1;
        user.first_name = getString(R.string.SupportTemplatesNoticeUser);
        user.verified = true;
        return user;
    }
}
