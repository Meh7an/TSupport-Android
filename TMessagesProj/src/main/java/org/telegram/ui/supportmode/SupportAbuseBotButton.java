package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportAbuseBotRules;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.AlertDialog;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.Components.FragmentFloatingButton;

public final class SupportAbuseBotButton {

    private static final long SPINNER_DELAY_MS = 500;

    private SupportAbuseBotButton() {
    }

    public static void showOn(FragmentFloatingButton button) {
        button.setContentDescription(getString(R.string.SupportAbuseBotTitle));
        button.setImageResource(R.drawable.msg_report);
    }

    public static void open(BaseFragment fragment) {
        final Activity activity = fragment.getParentActivity();
        if (activity == null) {
            return;
        }
        final MessagesController controller = fragment.getMessagesController();
        final TLObject cached = controller.getUserOrChat(SupportAbuseBotRules.USERNAME);
        if (cached instanceof TLRPC.User && !((TLRPC.User) cached).min) {
            controller.openChatOrProfileWith((TLRPC.User) cached, null, fragment, 1, false);
            return;
        }
        if (cached instanceof TLRPC.Chat && !((TLRPC.Chat) cached).min) {
            controller.openChatOrProfileWith(null, (TLRPC.Chat) cached, fragment, 1, false);
            return;
        }
        final AlertDialog spinner = new AlertDialog(activity, AlertDialog.ALERT_TYPE_SPINNER);
        final boolean[] finished = {false};
        final boolean[] canceled = {false};
        spinner.setOnCancelListener(dialog -> canceled[0] = true);
        final Runnable showSpinner = () -> {
            if (!finished[0]) {
                fragment.showDialog(spinner);
            }
        };
        controller.getUserNameResolver().resolve(SupportAbuseBotRules.USERNAME, peerId -> {
            finished[0] = true;
            AndroidUtilities.cancelRunOnUIThread(showSpinner);
            spinner.dismiss();
            if (canceled[0] || peerId == null || fragment.getParentActivity() == null) {
                return;
            }
            openPeer(controller, fragment, peerId);
        });
        if (!finished[0]) {
            AndroidUtilities.runOnUIThread(showSpinner, SPINNER_DELAY_MS);
        }
    }

    private static void openPeer(
        MessagesController controller,
        BaseFragment fragment,
        long peerId
    ) {
        if (peerId < 0) {
            controller.openChatOrProfileWith(null, controller.getChat(-peerId), fragment, 1, false);
        } else {
            controller.openChatOrProfileWith(controller.getUser(peerId), null, fragment, 1, false);
        }
    }
}
