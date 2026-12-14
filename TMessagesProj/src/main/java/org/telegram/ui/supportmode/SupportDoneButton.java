package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.drawable.Drawable;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import androidx.core.content.ContextCompat;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagePreviewParams;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportDonePress;
import org.telegram.messenger.supportmode.SupportDoneRules;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.BulletinFactory;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;

public final class SupportDoneButton extends View
    implements NotificationCenter.NotificationCenterDelegate {

    private static final long FADE_DURATION_MS = 200;
    private static final float HIDDEN_SCALE = 0.4f;
    private static final float CIRCLE_SIZE_DP = 38;
    private static final float CIRCLE_MARGIN_DP = 3;

    private final ChatActivityEnterView enterView;
    private final ChatActivity chat;
    private final FrameLayout container;
    private final View micIcon;
    private final Theme.ResourcesProvider resourcesProvider;
    private final Runnable startHold;
    private final int account;
    private final SupportDonePress press = new SupportDonePress();
    private final Runnable holdRunnable = this::onHoldDue;
    private final Paint circlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Drawable icon;
    private ValueAnimator animator;
    private float progress;
    private boolean shown;
    private CharSequence stockDescription;
    private float stockContainerAlpha;
    private boolean raisedContainerAlpha;

    private SupportDoneButton(
        ChatActivityEnterView enterView,
        ChatActivity chat,
        FrameLayout container,
        View micIcon,
        Theme.ResourcesProvider resourcesProvider,
        Runnable startHold
    ) {
        super(container.getContext());
        this.enterView = enterView;
        this.chat = chat;
        this.container = container;
        this.micIcon = micIcon;
        this.resourcesProvider = resourcesProvider;
        this.startHold = startHold;
        this.account = chat.getCurrentAccount();
        icon = ContextCompat.getDrawable(container.getContext(), R.drawable.msg_markread).mutate();
        icon.setColorFilter(new PorterDuffColorFilter(Color.WHITE, PorterDuff.Mode.SRC_IN));
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setVisibility(GONE);
    }

    public static SupportDoneButton create(
        ChatActivityEnterView enterView,
        ChatActivity chat,
        FrameLayout container,
        View micIcon,
        Theme.ResourcesProvider resourcesProvider,
        Runnable startHold
    ) {
        if (chat == null || !SupportController.getInstance(chat.getCurrentAccount()).isActive()) {
            return null;
        }
        final SupportDoneButton button = new SupportDoneButton(
            enterView, chat, container, micIcon, resourcesProvider, startHold
        );
        container.addView(
            button,
            LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.MATCH_PARENT)
        );
        return button;
    }

    public void update(boolean animated) {
        final boolean shows = SupportDoneRules.shows(
            isUnread(),
            SupportClaimScreens.isPlainChat(chat),
            enterView.hasText() || enterView.isRichDraftActive(),
            enterView.isRecordingAudioVideo(),
            enterView.hasAudioToSend(),
            isForwarding(),
            enterView.isEditingMessage()
        );
        setShown(shows, animated);
    }

    public boolean isDoneShown() {
        return shown;
    }

    public void onRecordButtonChanged() {
        if (!shown) {
            return;
        }
        stockDescription = container.getContentDescription();
        raisedContainerAlpha = false;
        raiseContainerAlpha();
        container.setContentDescription(getString(R.string.SupportDoneNextAccessibility));
    }

    public boolean onReturnKey(KeyEvent event) {
        if (!shown) {
            return false;
        }
        if (event.getRepeatCount() == 0) {
            done();
        }
        return true;
    }

    public boolean onTouch(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!shown) {
                    return false;
                }
                press.down();
                AndroidUtilities.runOnUIThread(holdRunnable, SupportDoneRules.TAP_LIMIT_MS);
                return true;
            case MotionEvent.ACTION_UP:
                if (press.up() != SupportDonePress.Action.DONE) {
                    return false;
                }
                AndroidUtilities.cancelRunOnUIThread(holdRunnable);
                done();
                return true;
            case MotionEvent.ACTION_CANCEL:
                return cancelPress();
            default:
                return press.isPressed();
        }
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.updateInterfaces
            || id == NotificationCenter.dialogsUnreadCounterChanged) {
            update(true);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        final NotificationCenter center = NotificationCenter.getInstance(account);
        center.addObserver(this, NotificationCenter.updateInterfaces);
        center.addObserver(this, NotificationCenter.dialogsUnreadCounterChanged);
        update(false);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        final NotificationCenter center = NotificationCenter.getInstance(account);
        center.removeObserver(this, NotificationCenter.updateInterfaces);
        center.removeObserver(this, NotificationCenter.dialogsUnreadCounterChanged);
        cancelPress();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (progress <= 0) {
            return;
        }
        final float radius = dp(CIRCLE_SIZE_DP) / 2f;
        final float margin = dp(CIRCLE_MARGIN_DP);
        final float centerX = getWidth() - margin - radius;
        final float centerY = getHeight() - margin - radius;
        final float scale = HIDDEN_SCALE + (1 - HIDDEN_SCALE) * progress;
        final int color = Theme.getColor(Theme.key_chat_messagePanelSend, resourcesProvider);
        circlePaint.setColor(color);
        circlePaint.setAlpha((int) (Color.alpha(color) * progress));
        icon.setAlpha((int) (255 * progress));
        final int iconHalfWidth = icon.getIntrinsicWidth() / 2;
        final int iconHalfHeight = icon.getIntrinsicHeight() / 2;
        icon.setBounds(
            (int) centerX - iconHalfWidth,
            (int) centerY - iconHalfHeight,
            (int) centerX + iconHalfWidth,
            (int) centerY + iconHalfHeight
        );
        canvas.save();
        canvas.scale(scale, scale, centerX, centerY);
        canvas.drawCircle(centerX, centerY, radius, circlePaint);
        icon.draw(canvas);
        canvas.restore();
    }

    private void setShown(boolean shows, boolean animated) {
        if (shows == shown) {
            return;
        }
        shown = shows;
        if (shows) {
            stockDescription = container.getContentDescription();
            raiseContainerAlpha();
            container.setContentDescription(getString(R.string.SupportDoneNextAccessibility));
        } else {
            cancelPress();
            container.setContentDescription(stockDescription);
            if (raisedContainerAlpha) {
                raisedContainerAlpha = false;
                container.setAlpha(stockContainerAlpha);
            }
        }
        animateTo(shows ? 1f : 0f, animated && isAttachedToWindow());
    }

    private void raiseContainerAlpha() {
        final float alpha = container.getAlpha();
        if (alpha >= 1f) {
            return;
        }
        stockContainerAlpha = alpha;
        raisedContainerAlpha = true;
        container.setAlpha(1f);
    }

    private void animateTo(float target, boolean animated) {
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
        if (target > 0) {
            setVisibility(VISIBLE);
        }
        if (!animated) {
            applyProgress(target);
            return;
        }
        animator = ValueAnimator.ofFloat(progress, target);
        animator.setDuration(FADE_DURATION_MS);
        animator.setInterpolator(
            target > 0 ? CubicBezierInterpolator.EASE_OUT_BACK : CubicBezierInterpolator.DEFAULT
        );
        animator.addUpdateListener(animation -> applyProgress((float) animation.getAnimatedValue()));
        animator.start();
    }

    private void applyProgress(float value) {
        progress = Math.max(0f, Math.min(1f, value));
        micIcon.setTransitionAlpha(1f - progress);
        if (progress <= 0 && !shown) {
            setVisibility(GONE);
        }
        invalidate();
    }

    private void onHoldDue() {
        if (press.holdDue() != SupportDonePress.Action.HOLD) {
            return;
        }
        setShown(false, false);
        startHold.run();
    }

    private boolean cancelPress() {
        AndroidUtilities.cancelRunOnUIThread(holdRunnable);
        return press.cancel();
    }

    private void done() {
        if (SupportController.getInstance(account).ignoresDone(chat.getDialogId())) {
            return;
        }
        final SupportChatSwitcher switcher = chat.getSupportSwitcher();
        if (switcher == null) {
            return;
        }
        final SupportDoneRules.Result result = switcher.done();
        if (result == SupportDoneRules.Result.SWITCH) {
            return;
        }
        if (result == SupportDoneRules.Result.NO_UNREAD_CHAT_LEFT) {
            final String text = getString(R.string.SupportSwitchingNoUnreadChats);
            BulletinFactory.of(chat).createSimpleBulletin(R.raw.info, text).show();
        }
        chat.scrollToLastMessage(true, false);
    }

    private boolean isUnread() {
        final TLRPC.Dialog dialog =
            MessagesController.getInstance(account).dialogs_dict.get(chat.getDialogId());
        return dialog != null && (dialog.unread_count > 0 || dialog.unread_mark);
    }

    private boolean isForwarding() {
        final MessagePreviewParams params = chat.messagePreviewParams;
        return params != null
            && params.forwardMessages != null
            && params.forwardMessages.messages != null
            && !params.forwardMessages.messages.isEmpty();
    }
}
