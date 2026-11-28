package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.view.View;

import org.telegram.messenger.MessageObject;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserConfig;
import org.telegram.messenger.supportmode.SupportTemplateContact;
import org.telegram.messenger.supportmode.SupportTemplateContactChoice;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.ItemOptions;
import org.telegram.ui.MessageSendPreview;

import java.util.ArrayList;
import java.util.function.Consumer;

final class SupportTemplateContactSheet {

    private static final int TITLE_SIZE_DP = 13;

    private final int account;
    private final long dialogId;
    private final Consumer<Boolean> send;
    private final MessageSendPreview preview;
    private boolean resolved;

    private SupportTemplateContactSheet(
        ChatActivity chat,
        ChatActivityEnterView enterView,
        ChatActivityEnterView.SendButton anchor,
        Theme.ResourcesProvider resourcesProvider,
        SupportTemplateContactChoice choice,
        Consumer<Boolean> send
    ) {
        this.account = chat.getCurrentAccount();
        this.dialogId = chat.getDialogId();
        this.send = send;
        preview = new MessageSendPreview(enterView.getContext(), resourcesProvider);
        preview.setOnDismissListener(dialog -> resolved = true);
        preview.setMessageObjects(messages(choice.text, choice.contact));
        preview.setSendButton(anchor, false, view -> resolve(true));

        final ItemOptions options = ItemOptions.makeOptions(enterView, resourcesProvider, anchor);
        options.addText(getString(R.string.SupportContactTemplatesConfirmTitle), TITLE_SIZE_DP);
        options.addGap();
        options.add(R.drawable.msg_send, getString(R.string.Send), () -> resolve(true));
        if (SupportChatSwitcher.offersSendWithoutSwitching(chat, false)) {
            options.add(
                R.drawable.msg_message,
                getString(R.string.SupportSwitchingSendWithoutSwitching),
                () -> resolve(false)
            );
        }
        options.setupSelectors();
        preview.setItemOptions(options);
    }

    static void show(
        ChatActivity chat,
        ChatActivityEnterView enterView,
        Theme.ResourcesProvider resourcesProvider,
        SupportTemplateContactChoice choice,
        Consumer<Boolean> send
    ) {
        final View anchor = enterView.getSendButtonInternal();
        if (!(anchor instanceof ChatActivityEnterView.SendButton)) {
            return;
        }
        new SupportTemplateContactSheet(
            chat,
            enterView,
            (ChatActivityEnterView.SendButton) anchor,
            resourcesProvider,
            choice,
            send
        ).preview.show();
    }

    private void resolve(boolean switches) {
        if (resolved) {
            return;
        }
        resolved = true;
        send.accept(switches);
        preview.dismiss(true);
    }

    private ArrayList<MessageObject> messages(String text, SupportTemplateContact contact) {
        final ArrayList<MessageObject> messages = new ArrayList<>();
        if (!text.isEmpty()) {
            final TLRPC.TL_message message = message(messages.size());
            message.message = text;
            messages.add(previewOf(message));
        }
        final TLRPC.TL_messageMediaContact media = new TLRPC.TL_messageMediaContact();
        media.phone_number = contact.phone;
        media.first_name = contact.firstName;
        media.last_name = contact.lastName;
        media.vcard = "";
        final TLRPC.TL_message message = message(messages.size());
        message.message = "";
        message.media = media;
        messages.add(previewOf(message));
        return messages;
    }

    private TLRPC.TL_message message(int id) {
        final MessagesController messages = MessagesController.getInstance(account);
        final TLRPC.TL_message message = new TLRPC.TL_message();
        message.id = id;
        message.out = true;
        message.peer_id = messages.getPeer(dialogId);
        message.from_id = messages.getPeer(UserConfig.getInstance(account).getClientUserId());
        return message;
    }

    private MessageObject previewOf(TLRPC.TL_message message) {
        final MessageObject messageObject = new MessageObject(account, message, false, true);
        messageObject.isOutOwnerCached = true;
        messageObject.generateLayout(null);
        messageObject.notime = true;
        messageObject.sendPreview = true;
        return messageObject;
    }
}
