package org.telegram.messenger.supportmode;

import org.telegram.messenger.MessagesController;
import org.telegram.messenger.Utilities;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.tl.TL_update;

import java.util.ArrayList;

public final class SupportSentText {

    private SupportSentText() {
    }

    public static boolean serverChanged(String localText, String serverText) {
        return serverText != null && !serverText.equals(localText == null ? "" : localText);
    }

    public static void show(int account, String localText, TLRPC.Message server) {
        if (server == null || !serverChanged(localText, server.message)) {
            return;
        }
        final ArrayList<TLRPC.Update> updates = new ArrayList<>();
        updates.add(editUpdate(server));
        Utilities.stageQueue.postRunnable(() ->
            MessagesController.getInstance(account).processUpdateArray(updates, null, null, false, 0)
        );
    }

    private static TLRPC.Update editUpdate(TLRPC.Message server) {
        if (server.peer_id != null && server.peer_id.channel_id != 0) {
            final TL_update.TL_updateEditChannelMessage update = new TL_update.TL_updateEditChannelMessage();
            update.message = server;
            return update;
        }
        final TL_update.TL_updateEditMessage update = new TL_update.TL_updateEditMessage();
        update.message = server;
        return update;
    }
}
