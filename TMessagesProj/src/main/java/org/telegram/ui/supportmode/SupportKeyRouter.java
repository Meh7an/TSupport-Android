package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.app.Activity;
import android.view.KeyEvent;
import android.view.View;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.DialogObject;
import org.telegram.messenger.FileLog;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationsController;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.supportmode.SupportChatHistory;
import org.telegram.messenger.supportmode.SupportChatWalk;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportKeyCombo;
import org.telegram.messenger.supportmode.SupportKeyNames;
import org.telegram.messenger.supportmode.SupportShortcutAction;
import org.telegram.messenger.supportmode.SupportShortcuts;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.MainTabsActivity;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class SupportKeyRouter {

    private static final List<SupportShortcutAction> OTHER_ACTIONS = Collections.singletonList(
        SupportShortcutAction.RELOAD_TEMPLATES
    );
    private static final List<SupportShortcutAction> CHAT_ACTIONS = Arrays.asList(
        SupportShortcutAction.MUTE_CHAT,
        SupportShortcutAction.SEND_AND_STAY,
        SupportShortcutAction.CLOSE_CHAT,
        SupportShortcutAction.RELOAD_TEMPLATES
    );
    private static final List<SupportShortcutAction> SUPPORT_CHAT_ACTIONS = Arrays.asList(
        SupportShortcutAction.MUTE_CHAT,
        SupportShortcutAction.SEND_AND_STAY,
        SupportShortcutAction.CLOSE_CHAT,
        SupportShortcutAction.RELOAD_TEMPLATES,
        SupportShortcutAction.PREVIOUS_CHAT,
        SupportShortcutAction.NEXT_CHAT,
        SupportShortcutAction.PREVIOUS_OPENED_CHAT,
        SupportShortcutAction.NEXT_OPENED_CHAT
    );

    private SupportKeyRouter() {
    }

    public static boolean onUnhandledKey(LaunchActivity activity, KeyEvent event) {
        if (SharedConfig.isWaitingForPasscodeEnter) {
            return false;
        }
        final BaseFragment fragment = topFragment(activity);
        return fragment != null && route(fragment, event);
    }

    public static boolean onComposerKey(ChatActivity chat, KeyEvent event) {
        return chat != null && route(chat, event);
    }

    public static boolean claimsBeforeIme(ChatActivity chat, KeyEvent event) {
        if (chat == null) {
            return false;
        }
        final SupportController support = SupportController.getInstance(chat.getCurrentAccount());
        if (!support.isActive()) {
            return false;
        }
        final SupportKeyCombo combo = comboOf(event);
        return combo != null && (combo.isFormatKey() || match(chat, combo, support) != null);
    }

    private static BaseFragment topFragment(LaunchActivity activity) {
        if (AndroidUtilities.isTablet()) {
            final INavigationLayout layers = activity.getLayersActionBarLayout();
            if (layers != null && layers.getView().getVisibility() == View.VISIBLE) {
                return layers.getLastFragment();
            }
            final INavigationLayout right = activity.getRightActionBarLayout();
            if (right != null && right.getView().getVisibility() == View.VISIBLE
                && !right.getFragmentStack().isEmpty()) {
                return right.getLastFragment();
            }
        }
        return LaunchActivity.getLastFragment();
    }

    private static boolean route(BaseFragment fragment, KeyEvent event) {
        final SupportController support = SupportController.getInstance(fragment.getCurrentAccount());
        if (!support.isActive() || BaseFragment.hasSheets(fragment)
            || fragment.getParentActivity() == null) {
            return false;
        }
        final SupportKeyCombo combo = comboOf(event);
        final SupportShortcutAction action = combo == null ? null : match(fragment, combo, support);
        if (action == null) {
            return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
            FileLog.d("SupportKeyRouter account " + fragment.getCurrentAccount() + " " + action.id);
            perform(action, fragment, chatOf(fragment), support);
        }
        return true;
    }

    private static SupportKeyCombo comboOf(KeyEvent event) {
        return SupportKeyNames.combo(event.getKeyCode(), event.getMetaState(), event.getUnicodeChar(0));
    }

    private static ChatActivity chatOf(BaseFragment fragment) {
        return fragment instanceof ChatActivity && !fragment.isInPreviewMode()
            ? (ChatActivity) fragment
            : null;
    }

    private static SupportShortcutAction match(
        BaseFragment fragment,
        SupportKeyCombo combo,
        SupportController support
    ) {
        final ChatActivity chat = chatOf(fragment);
        final List<SupportShortcutAction> available = chat == null
            ? OTHER_ACTIONS
            : SupportClaimScreens.chatDialogId(chat) != 0 ? SUPPORT_CHAT_ACTIONS : CHAT_ACTIONS;
        return SupportShortcuts.action(combo, available, support.shortcutOverrides());
    }

    private static void perform(
        SupportShortcutAction action,
        BaseFragment fragment,
        ChatActivity chat,
        SupportController support
    ) {
        switch (action) {
            case RELOAD_TEMPLATES:
                reloadTemplates(fragment, support);
                break;
            case MUTE_CHAT:
                toggleMute(chat);
                break;
            case SEND_AND_STAY:
                sendAndStay(chat);
                break;
            case CLOSE_CHAT:
                closeChat(chat);
                break;
            case PREVIOUS_CHAT:
            case NEXT_CHAT:
                walkList(chat, support, action == SupportShortcutAction.NEXT_CHAT);
                break;
            case PREVIOUS_OPENED_CHAT:
            case NEXT_OPENED_CHAT:
                walkHistory(chat, support, action == SupportShortcutAction.NEXT_OPENED_CHAT ? 1 : -1);
                break;
            default:
                break;
        }
    }

    private static void reloadTemplates(BaseFragment fragment, SupportController support) {
        final SupportTemplateFiles templates = support.getTemplateFiles();
        if (templates == null || templates.state().isReloading) {
            return;
        }
        templates.reload(result -> SupportTemplatesTexts.showResult(
            fragment, result, getString(R.string.SupportTemplatesReloaded)
        ));
    }

    private static void toggleMute(ChatActivity chat) {
        if (chat.getChatMode() != 0 || chat.isPaused()) {
            return;
        }
        final int account = chat.getCurrentAccount();
        final long dialogId = chat.getDialogId();
        final long topicId = chat.getTopicId();
        final boolean muted = MessagesController.getInstance(account).isDialogMuted(dialogId, topicId);
        NotificationsController.getInstance(account).muteDialog(dialogId, topicId, !muted);
    }

    private static void sendAndStay(ChatActivity chat) {
        final ChatActivityEnterView enterView = chat.getChatActivityEnterView();
        if (enterView != null && enterView.getVisibility() == View.VISIBLE
            && enterView.isSendButtonVisible()) {
            enterView.sendMessage();
        }
    }

    private static void closeChat(ChatActivity chat) {
        final ChatActivityEnterView enterView = chat.getChatActivityEnterView();
        if (SupportTemplatesComposer.isOpen(enterView)) {
            SupportTemplatesComposer.cancel(enterView);
        } else if (enterView != null && enterView.isEditingMessage()) {
            chat.showFieldPanel(false, null, null, null, null, true, 0, null, true, 0, true);
        } else {
            chat.finishFragment();
        }
    }

    private static void walkList(ChatActivity chat, SupportController support, boolean downward) {
        final SupportChatSwitcher switcher = chat.getSupportSwitcher();
        if (switcher == null || chat.isPaused()) {
            return;
        }
        final DialogsActivity dialogs = dialogsBeside(chat);
        if (dialogs != null && dialogs.supportWalkSearchResults(downward)) {
            return;
        }
        final long target = support.listNeighbour(chat.getDialogId(), chat.getDialogFilterId(), downward);
        if (target != SupportChatWalk.NO_TARGET) {
            switcher.switchByKey(target);
        }
    }

    private static void walkHistory(ChatActivity chat, SupportController support, int direction) {
        final SupportChatSwitcher switcher = chat.getSupportSwitcher();
        final SupportChatHistory history = support.getChatHistory();
        if (switcher == null || history == null || chat.isPaused()) {
            return;
        }
        final int steps = history.steps(direction, chat.getDialogId());
        final long target = history.target(steps);
        if (target == SupportChatHistory.NO_TARGET || !isKnown(chat.getCurrentAccount(), target)) {
            return;
        }
        history.move(steps);
        if (!switcher.switchByKey(target)) {
            history.move(-steps);
        }
    }

    private static boolean isKnown(int account, long dialogId) {
        final MessagesController controller = MessagesController.getInstance(account);
        if (DialogObject.isEncryptedDialog(dialogId)) {
            return controller.getEncryptedChat(DialogObject.getEncryptedChatId(dialogId)) != null;
        }
        if (DialogObject.isUserDialog(dialogId)) {
            return controller.getUser(dialogId) != null;
        }
        return controller.getChat(-dialogId) != null;
    }

    private static DialogsActivity dialogsBeside(ChatActivity chat) {
        final Activity activity = chat.getParentActivity();
        if (!AndroidUtilities.isTablet() || !(activity instanceof LaunchActivity)) {
            return null;
        }
        final List<BaseFragment> stack = ((LaunchActivity) activity).getActionBarLayout().getFragmentStack();
        for (int i = stack.size() - 1; i >= 0; i--) {
            final BaseFragment fragment = stack.get(i);
            if (fragment instanceof DialogsActivity) {
                return (DialogsActivity) fragment;
            }
            if (fragment instanceof MainTabsActivity) {
                return ((MainTabsActivity) fragment).getDialogsActivity();
            }
        }
        return null;
    }
}
