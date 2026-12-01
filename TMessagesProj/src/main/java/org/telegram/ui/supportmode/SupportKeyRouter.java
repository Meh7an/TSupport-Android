package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import android.view.KeyEvent;
import android.view.View;
import android.widget.EditText;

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
import org.telegram.messenger.supportmode.SupportTypedText;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.BaseFragment;
import org.telegram.ui.ActionBar.INavigationLayout;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.DialogsActivity;
import org.telegram.ui.LaunchActivity;
import org.telegram.ui.MainTabsActivity;

import java.util.ArrayList;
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
    private static final List<SupportShortcutAction> LIST_ACTIONS = Arrays.asList(
        SupportShortcutAction.RELOAD_TEMPLATES,
        SupportShortcutAction.PREVIOUS_CHAT,
        SupportShortcutAction.NEXT_CHAT
    );
    private static final List<SupportShortcutAction> ROOT_LIST_ACTIONS = Arrays.asList(
        SupportShortcutAction.RELOAD_TEMPLATES,
        SupportShortcutAction.PREVIOUS_CHAT,
        SupportShortcutAction.NEXT_CHAT,
        SupportShortcutAction.PREVIOUS_OPENED_CHAT,
        SupportShortcutAction.NEXT_OPENED_CHAT,
        SupportShortcutAction.OPEN_ABUSE_BOT
    );

    private static final class Target {

        final BaseFragment fragment;
        final ChatActivity chat;
        final ChatActivity preview;
        final DialogsActivity list;
        final boolean rootList;

        Target(BaseFragment fragment, ChatActivity chat, ChatActivity preview, BaseFragment listFragment) {
            this.fragment = fragment;
            this.chat = chat;
            this.preview = preview;
            final DialogsActivity shown = listFragment == null ? null : SupportDialogsKeys.listShownBy(listFragment);
            final ActionBar bar = shown == null ? null : shown.getActionBar();
            this.list = bar != null && bar.isActionModeShowed() ? null : shown;
            this.rootList = list != null && listFragment instanceof MainTabsActivity;
        }

        static Target of(BaseFragment fragment) {
            if (!(fragment instanceof ChatActivity)) {
                return new Target(fragment, null, null, fragment);
            }
            final ChatActivity chat = (ChatActivity) fragment;
            if (chat.isInPreviewMode()) {
                return new Target(fragment, null, chat, SupportDialogsKeys.underPreview(chat));
            }
            return new Target(fragment, chat, null, SupportDialogsKeys.leftTop(chat));
        }

        List<SupportShortcutAction> actions() {
            if (preview != null) {
                return list == null ? OTHER_ACTIONS : LIST_ACTIONS;
            }
            if (chat == null) {
                return list == null ? OTHER_ACTIONS : rootList ? ROOT_LIST_ACTIONS : LIST_ACTIONS;
            }
            final List<SupportShortcutAction> chatActions =
                SupportClaimScreens.chatDialogId(chat) != 0 ? SUPPORT_CHAT_ACTIONS : CHAT_ACTIONS;
            if (list == null) {
                return chatActions;
            }
            final List<SupportShortcutAction> actions = new ArrayList<>(chatActions);
            actions.add(SupportShortcutAction.SHOW_CURRENT_CHAT);
            if (rootList) {
                actions.add(SupportShortcutAction.OPEN_ABUSE_BOT);
            }
            return actions;
        }
    }

    private SupportKeyRouter() {
    }

    public static boolean onUnhandledKey(LaunchActivity activity, KeyEvent event) {
        if (SharedConfig.isWaitingForPasscodeEnter) {
            return false;
        }
        final BaseFragment fragment = topFragment(activity);
        return fragment != null && route(fragment, event, true);
    }

    public static boolean onComposerKey(ChatActivity chat, KeyEvent event) {
        return chat != null && route(chat, event, false);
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
        if (combo == null) {
            return false;
        }
        final Target target = Target.of(chat);
        return combo.isFormatKey() || match(target, combo, support) != null || takesPreviewKey(target, combo, event);
    }

    public static boolean isViewerEscape(int account, KeyEvent event) {
        return event != null && event.getKeyCode() == KeyEvent.KEYCODE_ESCAPE
            && KeyEvent.metaStateHasNoModifiers(event.getMetaState())
            && SupportController.getInstance(account).isActive();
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

    private static boolean route(BaseFragment fragment, KeyEvent event, boolean unhandled) {
        final SupportController support = SupportController.getInstance(fragment.getCurrentAccount());
        if (!support.isActive() || BaseFragment.hasSheets(fragment)
            || fragment.getParentActivity() == null) {
            return false;
        }
        final SupportKeyCombo combo = comboOf(event);
        if (combo == null) {
            return false;
        }
        final Target target = Target.of(fragment);
        final SupportShortcutAction action = match(target, combo, support);
        if (action != null) {
            if (isNewPress(event)) {
                FileLog.d("SupportKeyRouter account " + fragment.getCurrentAccount() + " " + action.id);
                perform(action, target, support);
            }
            return true;
        }
        if (takesPreviewKey(target, combo, event)) {
            if (isNewPress(event) && isPlainReturn(combo)) {
                SupportDialogsKeys.openPreview(target.list, target.preview);
            }
            return true;
        }
        if (!unhandled || event.getAction() != KeyEvent.ACTION_DOWN) {
            return false;
        }
        if (target.chat != null) {
            return typeIntoChat(target.chat, event);
        }
        if (target.rootList) {
            final String text = typedText(event, target.list.supportIsSearchShown());
            if (text != null) {
                target.list.supportTypeIntoSearch(text);
                return true;
            }
        }
        return false;
    }

    private static boolean isNewPress(KeyEvent event) {
        return event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0;
    }

    private static boolean isPlainReturn(SupportKeyCombo combo) {
        return SupportKeyCombo.RETURN.equals(combo.key) && combo.modifiers == 0;
    }

    private static boolean takesPreviewKey(Target target, SupportKeyCombo combo, KeyEvent event) {
        return target.preview != null && target.list != null
            && (isPlainReturn(combo) || typedText(event, true) != null);
    }

    private static String typedText(KeyEvent event, boolean appending) {
        return SupportTypedText.of(
            event.getUnicodeChar(),
            SupportKeyNames.modifiers(event.getMetaState()),
            appending
        );
    }

    private static SupportKeyCombo comboOf(KeyEvent event) {
        return SupportKeyNames.combo(event.getKeyCode(), event.getMetaState(), event.getUnicodeChar(0));
    }

    private static SupportShortcutAction match(
        Target target,
        SupportKeyCombo combo,
        SupportController support
    ) {
        return SupportShortcuts.action(combo, target.actions(), support.shortcutOverrides());
    }

    private static void perform(SupportShortcutAction action, Target target, SupportController support) {
        switch (action) {
            case RELOAD_TEMPLATES:
                reloadTemplates(target.fragment, support);
                break;
            case MUTE_CHAT:
                toggleMute(target.chat);
                break;
            case SEND_AND_STAY:
                sendAndStay(target.chat);
                break;
            case CLOSE_CHAT:
                closeChat(target.chat);
                break;
            case PREVIOUS_CHAT:
            case NEXT_CHAT:
                walkList(target, support, action == SupportShortcutAction.NEXT_CHAT);
                break;
            case PREVIOUS_OPENED_CHAT:
            case NEXT_OPENED_CHAT:
                walkHistory(target, support, action == SupportShortcutAction.NEXT_OPENED_CHAT ? 1 : -1);
                break;
            case SHOW_CURRENT_CHAT:
                SupportDialogsKeys.reveal(target.list, target.chat.getDialogId(), true);
                break;
            case OPEN_ABUSE_BOT:
                SupportAbuseBotButton.open(target.list);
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

    private static boolean typeIntoChat(ChatActivity chat, KeyEvent event) {
        final ChatActivityEnterView enterView = chat.getChatActivityEnterView();
        final ActionBar bar = chat.getActionBar();
        if (enterView == null || enterView.getVisibility() != View.VISIBLE || chat.isPaused()
            || enterView.isRecordingAudioVideo()
            || bar != null && (bar.isActionModeShowed() || bar.isSearchFieldVisible())) {
            return false;
        }
        final EditText field = enterView.getEditField();
        if (field == null || field.isFocused() || !field.isShown()) {
            return false;
        }
        final String text = typedText(event, field.length() != 0);
        if (text == null) {
            return false;
        }
        enterView.setFieldFocused();
        SupportTemplatesComposer.insertAtSelection(field, text);
        return true;
    }

    private static void walkList(Target target, SupportController support, boolean downward) {
        if (target.preview != null) {
            SupportDialogsKeys.movePreview(target.list, target.preview, support, downward);
            return;
        }
        if (target.chat == null) {
            if (!target.list.supportWalkSearchResults(downward) && !target.list.supportIsSearchShown()) {
                SupportDialogsKeys.openTopChat(target.list);
            }
            return;
        }
        final ChatActivity chat = target.chat;
        final SupportChatSwitcher switcher = chat.getSupportSwitcher();
        if (switcher == null || chat.isPaused()) {
            return;
        }
        final DialogsActivity dialogs = AndroidUtilities.isTablet() ? SupportDialogsKeys.listUnder(chat) : null;
        if (dialogs != null && dialogs.supportWalkSearchResults(downward)) {
            return;
        }
        final long next = support.listNeighbour(chat.getDialogId(), chat.getDialogFilterId(), downward);
        if (next != SupportChatWalk.NO_TARGET) {
            switcher.switchByKey(next);
        }
    }

    private static void walkHistory(Target target, SupportController support, int direction) {
        final SupportChatHistory history = support.getChatHistory();
        final ChatActivity chat = target.chat;
        final SupportChatSwitcher switcher = chat == null ? null : chat.getSupportSwitcher();
        if (history == null || chat != null && (switcher == null || chat.isPaused())) {
            return;
        }
        final int steps = history.steps(direction, chat == null ? 0 : chat.getDialogId());
        final long next = history.target(steps);
        if (next == SupportChatHistory.NO_TARGET || !isKnown(target.fragment.getCurrentAccount(), next)) {
            return;
        }
        history.move(steps);
        final boolean opened = switcher != null
            ? switcher.switchByKey(next)
            : SupportDialogsKeys.openChat(target.list, next);
        if (!opened) {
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
}
