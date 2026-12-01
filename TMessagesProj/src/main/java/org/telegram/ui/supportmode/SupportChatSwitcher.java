package org.telegram.ui.supportmode;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.ViewGroup;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.supportmode.SupportChatHistory;
import org.telegram.messenger.supportmode.SupportChatWalk;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportDoneRules;
import org.telegram.messenger.supportmode.SupportKeyboardRules;
import org.telegram.messenger.supportmode.SupportSwipeRules;
import org.telegram.tgnet.ConnectionsManager;
import org.telegram.tgnet.TLObject;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.ChatPullingDownDrawable;
import org.telegram.ui.Components.BackButtonMenu;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.CubicBezierInterpolator;

public final class SupportChatSwitcher implements NotificationCenter.NotificationCenterDelegate {

    private static final int VISITED_LIMIT = 50;
    private static final int PRELOAD_COUNT = 50;
    private static final long PRELOAD_INTERVAL_MS = 1000;
    private static final long FADE_DURATION_MS = 200;

    private final ChatActivity chat;
    private final int account;
    private final int preloadGuid = ConnectionsManager.generateClassGuid();
    private final Runnable preloadRunnable = this::preload;
    private long pendingTarget = SupportChatWalk.NO_TARGET;
    private long preloadedTarget = SupportChatWalk.NO_TARGET;
    private long lastPreloadAt;
    private boolean preloadScheduled;
    private boolean visible;

    private SupportChatSwitcher(ChatActivity chat) {
        this.chat = chat;
        this.account = chat.getCurrentAccount();
    }

    public static SupportChatSwitcher create(ChatActivity chat) {
        if (!SupportController.getInstance(chat.getCurrentAccount()).isActive()) {
            return null;
        }
        return new SupportChatSwitcher(chat);
    }

    public void prepare(boolean switches) {
        pendingTarget = switches && applies() ? currentTarget() : SupportChatWalk.NO_TARGET;
    }

    public void drop() {
        pendingTarget = SupportChatWalk.NO_TARGET;
    }

    public void recordSend() {
        final long dialogId = SupportClaimScreens.chatDialogId(chat);
        final SupportChatHistory history = support().getChatHistory();
        if (dialogId != 0 && history != null) {
            history.push(dialogId);
        }
    }

    boolean switchByKey(long target) {
        return switchTo(target);
    }

    public void afterSend() {
        final long target = pendingTarget;
        pendingTarget = SupportChatWalk.NO_TARGET;
        if (target != SupportChatWalk.NO_TARGET) {
            AndroidUtilities.runOnUIThread(() -> switchTo(target));
        }
    }

    public void onResume() {
        if (visible) {
            return;
        }
        visible = true;
        final NotificationCenter center = NotificationCenter.getInstance(account);
        center.addObserver(this, NotificationCenter.dialogsUnreadCounterChanged);
        center.addObserver(this, NotificationCenter.supportSettingsDidChange);
        schedulePreload();
    }

    public void onPause() {
        if (!visible) {
            return;
        }
        visible = false;
        final NotificationCenter center = NotificationCenter.getInstance(account);
        center.removeObserver(this, NotificationCenter.dialogsUnreadCounterChanged);
        center.removeObserver(this, NotificationCenter.supportSettingsDidChange);
        AndroidUtilities.cancelRunOnUIThread(preloadRunnable);
        preloadScheduled = false;
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.dialogsUnreadCounterChanged
            || id == NotificationCenter.supportSettingsDidChange) {
            schedulePreload();
        }
    }

    private SupportController support() {
        return SupportController.getInstance(account);
    }

    private long currentTarget() {
        return support().switchTarget(chat.getDialogId(), chat.getDialogFilterId());
    }

    public static boolean offersSendWithoutSwitching(ChatActivity chat, boolean hasMediaPreview) {
        if (chat == null) {
            return false;
        }
        final SupportController support = SupportController.getInstance(chat.getCurrentAccount());
        if (!support.isActive()) {
            return false;
        }
        final boolean switches = support.switchesAfterSend()
            && SupportClaimScreens.isPlainChat(chat);
        return SupportDoneRules.offersSendWithoutSwitching(switches, hasMediaPreview);
    }

    public SupportDoneRules.Result done() {
        final long dialogId = chat.getDialogId();
        final boolean switches = applies();
        final long target = switches ? currentTarget() : SupportChatWalk.NO_TARGET;
        support().readOnSend(dialogId);
        final SupportDoneRules.Result result =
            SupportDoneRules.result(switches, target != SupportChatWalk.NO_TARGET);
        FileLog.d("SupportChatSwitcher account " + account + " done: " + result);
        if (result == SupportDoneRules.Result.SWITCH && !switchTo(target)) {
            return SupportDoneRules.Result.STAY;
        }
        return result;
    }

    private boolean applies() {
        return support().switchesAfterSend() && SupportClaimScreens.isPlainChat(chat);
    }

    private boolean isTopFragment() {
        final INavigationLayout layout = chat.getParentLayout();
        return layout != null
            && layout.getLastFragment() == chat
            && !chat.isPaused()
            && chat.getParentActivity() != null;
    }

    public boolean swipesInChat() {
        final MessagesController controller = MessagesController.getInstance(account);
        final long dialogId = chat.getDialogId();
        return SupportSwipeRules.appliesToChat(
            support().swipesToNextChat(),
            SupportClaimScreens.isPlainChat(chat),
            ChatObject.isChannelAndNotMegaGroup(chat.getCurrentChat()),
            controller.isForum(dialogId) || controller.isMonoForum(dialogId)
        );
    }

    public boolean swipes() {
        if (!swipesInChat()) {
            return false;
        }
        final ChatActivityEnterView field = chat.getChatActivityEnterView();
        return field == null || SupportSwipeRules.allowsWithComposer(
            field.hasText(),
            field.isRecordingAudioVideo(),
            field.hasAudioToSend()
        );
    }

    public void updatePull(ChatPullingDownDrawable drawable) {
        final long target = support().swipeTarget(chat.getDialogId(), chat.getDialogFilterId());
        final TLObject peer = target == SupportChatWalk.NO_TARGET ? null : peerOf(target);
        final CharSequence name = peer == null
            ? LocaleController.getString(R.string.SupportSwipeNextNoUnreadChats)
            : nameOf(peer);
        drawable.updateSupportDialog(target, peer, name);
    }

    public boolean swipeTo(ChatPullingDownDrawable drawable) {
        if (!drawable.isSupportPull()) {
            return false;
        }
        if (drawable.nextDialogId != SupportChatWalk.NO_TARGET) {
            switchTo(drawable.nextDialogId);
        }
        return true;
    }

    public boolean opensKeyboardOnOpen(boolean kept) {
        final boolean plainChat = SupportClaimScreens.isPlainChat(chat);
        final boolean skipped = plainChat
            && !kept
            && support().takeComposerFocusSkip(chat.getDialogId());
        return SupportKeyboardRules.opensOnOpen(
            plainChat,
            kept,
            skipped,
            support().hidesKeyboardOnSwitch()
        );
    }

    private TLObject peerOf(long dialogId) {
        final MessagesController controller = MessagesController.getInstance(account);
        if (DialogObject.isEncryptedDialog(dialogId)) {
            final TLRPC.EncryptedChat encrypted =
                controller.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId));
            return encrypted == null ? null : controller.getUser(encrypted.user_id);
        }
        if (DialogObject.isUserDialog(dialogId)) {
            return controller.getUser(dialogId);
        }
        return controller.getChat(-dialogId);
    }

    private static CharSequence nameOf(TLObject peer) {
        if (peer instanceof TLRPC.User) {
            return UserObject.getFirstName((TLRPC.User) peer);
        }
        return ((TLRPC.Chat) peer).title;
    }

    private boolean switchTo(long target) {
        if (!SupportClaimScreens.isPlainChat(chat) || !isTopFragment()) {
            return false;
        }
        final ChatActivity next = createChat(target);
        if (next == null) {
            return false;
        }
        final boolean hidesKeyboard = support().hidesKeyboardOnSwitch();
        final boolean keepsKeyboard =
            SupportKeyboardRules.keepsOnSwitch(hidesKeyboard, chat.isKeyboardVisible());
        if (hidesKeyboard) {
            support().skipComposerFocus(target);
        }
        FileLog.d("SupportChatSwitcher account " + account + " switch keyboard: "
            + (hidesKeyboard ? "hide" : keepsKeyboard ? "keep" : "down"));
        final ViewGroup layoutView = chat.getParentLayout().getView();
        final Bitmap snapshot = snapshot(layoutView);
        support().releaseClaim(() -> {
        });
        BackButtonMenu.addToPulledDialogsAsNewest(
            chat,
            chat.getCurrentChat(),
            chat.getCurrentUser(),
            chat.getDialogId(),
            chat.getDialogFolderId(),
            chat.getDialogFilterId(),
            VISITED_LIMIT
        );
        chat.supportReplaceWith(next, keepsKeyboard);
        support().guardDone(target);
        if (snapshot != null) {
            fadeOut(layoutView, snapshot);
        }
        return true;
    }

    private ChatActivity createChat(long target) {
        final Bundle args = new Bundle();
        if (DialogObject.isEncryptedDialog(target)) {
            args.putInt("enc_id", DialogObject.getEncryptedChatId(target));
        } else if (DialogObject.isUserDialog(target)) {
            args.putLong("user_id", target);
        } else if (DialogObject.isChatDialog(target)) {
            args.putLong("chat_id", -target);
        } else {
            return null;
        }
        args.putInt("dialog_folder_id", chat.getDialogFolderId());
        args.putInt("dialog_filter_id", chat.getDialogFilterId());
        return new ChatActivity(args);
    }

    private static Bitmap snapshot(ViewGroup view) {
        if (view.getWidth() <= 0 || view.getHeight() <= 0) {
            return null;
        }
        try {
            return AndroidUtilities.snapshotView(view);
        } catch (Throwable e) {
            FileLog.e(e);
            return null;
        }
    }

    private static void fadeOut(ViewGroup view, Bitmap snapshot) {
        final BitmapDrawable drawable = new BitmapDrawable(view.getResources(), snapshot);
        drawable.setBounds(0, 0, snapshot.getWidth(), snapshot.getHeight());
        view.getOverlay().add(drawable);
        final ValueAnimator animator = ValueAnimator.ofInt(255, 0);
        animator.setDuration(FADE_DURATION_MS);
        animator.setInterpolator(CubicBezierInterpolator.DEFAULT);
        animator.addUpdateListener(
            animation -> drawable.setAlpha((int) animation.getAnimatedValue())
        );
        animator.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                view.getOverlay().remove(drawable);
                snapshot.recycle();
            }
        });
        animator.start();
    }

    private void schedulePreload() {
        if (!visible || preloadScheduled) {
            return;
        }
        preloadScheduled = true;
        final long now = SystemClock.elapsedRealtime();
        final long wait = Math.max(0, lastPreloadAt + PRELOAD_INTERVAL_MS - now);
        AndroidUtilities.runOnUIThread(preloadRunnable, wait);
    }

    private void preload() {
        preloadScheduled = false;
        if (!visible || !applies()) {
            return;
        }
        lastPreloadAt = SystemClock.elapsedRealtime();
        final long target = currentTarget();
        if (target == SupportChatWalk.NO_TARGET
            || target == preloadedTarget
            || DialogObject.isEncryptedDialog(target)) {
            return;
        }
        preloadedTarget = target;
        MessagesController.getInstance(account).loadMessages(
            target, 0, false, PRELOAD_COUNT, 0, 0, false, 0, preloadGuid, 0, 0, 0, 0, 0, 0, false
        );
    }
}
