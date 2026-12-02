package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.ChatObject;
import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.UserObject;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportInfoPaneRules;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.ActionBarLayout;
import org.telegram.ui.ActionBar.ActionBarMenu;
import org.telegram.ui.ActionBar.ActionBarMenuItem;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.ProfileActivity;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

public final class SupportInfoPane implements INavigationLayout.INavigationLayoutDelegate {

    private static final int BAR_ITEM_ID = 9330;
    private static final int ANIMATION_MS = 300;

    private static WeakReference<SupportInfoPane> current = new WeakReference<>(null);

    private final LaunchActivity activity;
    private final ViewGroup parent;
    private final INavigationLayout chatLayout;
    private final ArrayList<BaseFragment> stack = new ArrayList<>();

    private FrameLayout container;
    private ActionBarLayout layout;
    private boolean fits;
    private boolean shown;
    private boolean reserved;
    private boolean updatePending;
    private long shownDialogId;
    private int shownAccount = -1;

    private SupportInfoPane(LaunchActivity activity, ViewGroup parent, INavigationLayout chatLayout) {
        this.activity = activity;
        this.parent = parent;
        this.chatLayout = chatLayout;
    }

    public static SupportInfoPane install(LaunchActivity activity, ViewGroup parent, INavigationLayout chatLayout) {
        final SupportInfoPane old = current.get();
        if (old != null) {
            old.removeProfile();
        }
        final SupportInfoPane pane = new SupportInfoPane(activity, parent, chatLayout);
        current = new WeakReference<>(pane);
        return pane;
    }

    public static boolean isPaneLayout(INavigationLayout layout) {
        final SupportInfoPane pane = current.get();
        return layout != null && pane != null && pane.layout == layout;
    }

    public static void addBarItem(ChatActivity chat, ActionBarMenu menu) {
        if (!AndroidUtilities.isTablet()) {
            return;
        }
        final ActionBarMenuItem item = menu.addItem(BAR_ITEM_ID, R.drawable.menu_sidebar_right);
        item.setContentDescription(LocaleController.getString(R.string.Info));
        item.setVisibility(View.GONE);
        item.setOnClickListener(v -> {
            SupportInfoPaneRules.toggle();
            final SupportInfoPane pane = current.get();
            if (pane != null) {
                pane.update(true);
            }
        });
    }

    public static void onChatChanged() {
        final SupportInfoPane pane = current.get();
        if (pane != null) {
            pane.scheduleUpdate();
        }
    }

    public int measure(int columnWidth, int insetRight, int height) {
        final boolean nowFits = SupportInfoPaneRules.fits((columnWidth - insetRight) / AndroidUtilities.density);
        if (nowFits != fits) {
            fits = nowFits;
            scheduleUpdate();
        }
        if (container == null || container.getVisibility() == View.GONE) {
            return 0;
        }
        final int paneWidth = dp(SupportInfoPaneRules.PANE_WIDTH_DP) + insetRight;
        container.measure(View.MeasureSpec.makeMeasureSpec(paneWidth, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        return reserved && fits ? paneWidth : 0;
    }

    public void layout(int width, int height) {
        if (container == null || container.getVisibility() == View.GONE) {
            return;
        }
        final int w = container.getMeasuredWidth();
        container.layout(width - w, 0, width, height);
    }

    public void onResume() {
        if (layout != null && shown) {
            layout.onResume();
        }
    }

    public void onPause() {
        if (layout != null && shown) {
            layout.onPause();
        }
    }

    public void animateThemedValues(Theme.ThemeInfo theme, int accentId, boolean nightTheme, boolean instant) {
        if (layout != null && shown) {
            layout.animateThemedValues(theme, accentId, nightTheme, instant);
        }
        if (container != null) {
            container.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        }
    }

    @Override
    public boolean needPresentFragment(INavigationLayout layout, INavigationLayout.NavigationParams params) {
        chatLayout.presentFragment(params.setRemoveLast(false));
        return false;
    }

    @Override
    public boolean needCloseLastFragment(INavigationLayout layout) {
        AndroidUtilities.runOnUIThread(() -> {
            if (stack.isEmpty()) {
                shownDialogId = 0;
                hide(false);
            }
        });
        return true;
    }

    private void scheduleUpdate() {
        if (updatePending) {
            return;
        }
        updatePending = true;
        AndroidUtilities.runOnUIThread(() -> update(false));
    }

    private void update(boolean animated) {
        updatePending = false;
        final ChatActivity chat = topChat();
        final boolean wholePeer = chat != null && isWholePeer(chat);
        if (chat != null) {
            setBarItemVisible(chat, wholePeer && fits);
        }
        if (SupportInfoPaneRules.shows(wholePeer, fits)) {
            show(chat, animated);
        } else {
            hide(animated);
        }
    }

    private ChatActivity topChat() {
        if (chatLayout.getView() == null || chatLayout.getView().getVisibility() != View.VISIBLE) {
            return null;
        }
        final BaseFragment last = chatLayout.getLastFragment();
        if (!(last instanceof ChatActivity) || !SupportController.getInstance(last.getCurrentAccount()).isActive()) {
            return null;
        }
        return (ChatActivity) last;
    }

    private static boolean isWholePeer(ChatActivity chat) {
        final TLRPC.User user = chat.getCurrentUser();
        final TLRPC.Chat group = chat.getCurrentChat();
        final boolean defaultMode = chat.getChatMode() == ChatActivity.MODE_DEFAULT && !chat.isReport();
        final boolean thread = chat.getThreadId() != 0 || chat.isTopic || chat.isComments;
        final boolean secret = chat.getCurrentEncryptedChat() != null;
        final boolean self = user != null && (UserObject.isUserSelf(user) || UserObject.isReplyUser(user) || user.id == UserObject.VERIFY);
        final boolean sideList = ChatObject.isForum(group) || ChatObject.isMonoForum(group) || UserObject.isBotForum(user);
        return SupportInfoPaneRules.isWholePeer(defaultMode, thread, secret, self, sideList);
    }

    private static void setBarItemVisible(ChatActivity chat, boolean visible) {
        if (chat.getActionBar() == null || chat.getActionBar().menu == null) {
            return;
        }
        final ActionBarMenuItem item = chat.getActionBar().menu.getItem(BAR_ITEM_ID);
        if (item != null) {
            item.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
    }

    private void show(ChatActivity chat, boolean animated) {
        ensureViews();
        final long dialogId = chat.getDialogId();
        final int account = chat.getCurrentAccount();
        if (stack.isEmpty() || dialogId != shownDialogId || account != shownAccount) {
            replaceProfile(dialogId, account);
        }
        if (shown) {
            return;
        }
        shown = true;
        container.animate().cancel();
        container.setVisibility(View.VISIBLE);
        if (animated) {
            container.setTranslationX(dp(SupportInfoPaneRules.PANE_WIDTH_DP));
            container.animate().translationX(0).setDuration(ANIMATION_MS).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).withEndAction(this::reserveWidth).start();
            parent.requestLayout();
        } else {
            container.setTranslationX(0);
            reserveWidth();
        }
    }

    private void reserveWidth() {
        if (!shown) {
            return;
        }
        reserved = true;
        parent.requestLayout();
    }

    private void hide(boolean animated) {
        if (!shown) {
            return;
        }
        shown = false;
        reserved = false;
        parent.requestLayout();
        container.animate().cancel();
        if (animated && container.getWidth() > 0) {
            container.animate().translationX(container.getWidth()).setDuration(ANIMATION_MS).setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT).withEndAction(this::detachPane).start();
        } else {
            detachPane();
        }
    }

    private void detachPane() {
        if (shown) {
            return;
        }
        container.setVisibility(View.GONE);
        container.setTranslationX(0);
        removeProfile();
        parent.requestLayout();
    }

    private void replaceProfile(long dialogId, int account) {
        removeProfile();
        final ProfileActivity profile = ProfileActivity.of(dialogId);
        profile.setCurrentAccount(account);
        if (!layout.presentFragment(new INavigationLayout.NavigationParams(profile).setNoAnimation(true).setCheckPresentFromDelegate(false))) {
            return;
        }
        shownDialogId = dialogId;
        shownAccount = account;
    }

    private void removeProfile() {
        shownDialogId = 0;
        shownAccount = -1;
        if (layout != null && !stack.isEmpty()) {
            layout.removeAllFragments();
        }
    }

    private void ensureViews() {
        if (container != null) {
            return;
        }
        container = new FrameLayout(activity) {
            @Override
            protected void dispatchDraw(Canvas canvas) {
                super.dispatchDraw(canvas);
                canvas.drawRect(0, 0, Math.max(1, AndroidUtilities.dp(0.33f)), getHeight(), Theme.dividerPaint);
            }
        };
        container.setBackgroundColor(Theme.getColor(Theme.key_windowBackgroundGray));
        container.setVisibility(View.GONE);
        layout = new ActionBarLayout(activity, false);
        layout.setIsRightLayout();
        layout.setFragmentStack(stack);
        layout.setDelegate(this);
        container.addView(layout.getView(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        parent.addView(container, parent.indexOfChild(chatLayout.getView()) + 1);
    }
}
