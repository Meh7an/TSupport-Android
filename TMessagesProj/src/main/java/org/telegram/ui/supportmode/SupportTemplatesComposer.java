package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportSettings;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.messenger.supportmode.SupportTemplates;
import org.telegram.messenger.supportmode.SupportTemplatesInput;
import org.telegram.messenger.supportmode.SupportTemplatesQuestion;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.ChatActivityEnterView;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.blur3.BlurredBackgroundDrawableViewFactory;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;

import java.util.Collections;
import java.util.function.Consumer;

public final class SupportTemplatesComposer
    implements NotificationCenter.NotificationCenterDelegate, SupportTemplatesPanel.Listener {

    private static final int SLOT_DP = ChatActivityEnterView.DEFAULT_HEIGHT;
    private static final long SLIDE_MS = 320;

    private final ChatActivityEnterView enterView;
    private final ChatActivity chat;
    private final int account;
    private final SupportTemplatesButton button;
    private final ViewTreeObserver.OnPreDrawListener followComposer;

    private SupportTemplatesPanel panel;
    private Consumer<Boolean> panelListener;
    private boolean usableTemplates;
    private boolean available;
    private float slide;
    private int attachLayoutMargin = -1;
    private int basePadding;
    private int ownPadding = -1;

    private SupportTemplatesComposer(
        ChatActivityEnterView enterView,
        ChatActivity chat,
        FrameLayout container,
        View emojiButton,
        Theme.ResourcesProvider resourcesProvider
    ) {
        this.enterView = enterView;
        this.chat = chat;
        this.account = chat.getCurrentAccount();
        button = new SupportTemplatesButton(enterView.getContext(), resourcesProvider);
        button.setVisibility(View.GONE);
        button.setOnClickListener(view -> onButtonPressed());
        followComposer = () -> {
            refresh();
            button.follow(emojiButton);
            place();
            return true;
        };
        button.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View view) {
                attach();
            }

            @Override
            public void onViewDetachedFromWindow(View view) {
                detach();
            }
        });
        container.addView(button, LayoutHelper.createFrame(
            SLOT_DP,
            SLOT_DP,
            Gravity.BOTTOM | Gravity.RIGHT,
            0,
            0,
            SLOT_DP,
            0
        ));
    }

    public static SupportTemplatesComposer create(
        ChatActivityEnterView enterView,
        ChatActivity chat,
        FrameLayout container,
        View emojiButton,
        Theme.ResourcesProvider resourcesProvider
    ) {
        if (chat == null || !SupportController.getInstance(chat.getCurrentAccount()).isActive()) {
            return null;
        }
        return new SupportTemplatesComposer(
            enterView, chat, container, emojiButton, resourcesProvider
        );
    }

    public static void attachPanel(
        ChatActivityEnterView enterView,
        ViewGroup parent,
        int index,
        BlurredBackgroundDrawableViewFactory backgroundFactory,
        BlurredBackgroundColorProvider colorProvider,
        Theme.ResourcesProvider resourcesProvider,
        Consumer<Boolean> openListener
    ) {
        final SupportTemplatesComposer composer = of(enterView);
        if (composer == null) {
            return;
        }
        final SupportTemplatesPanel panel = new SupportTemplatesPanel(
            parent.getContext(), resourcesProvider, composer::templates, composer
        );
        panel.setCardBackground(backgroundFactory.create(panel, colorProvider));
        parent.addView(panel, index, LayoutHelper.createFrame(
            LayoutHelper.MATCH_PARENT,
            LayoutHelper.WRAP_CONTENT,
            Gravity.LEFT | Gravity.BOTTOM
        ));
        composer.panel = panel;
        composer.panelListener = openListener;
    }

    private static SupportTemplatesComposer of(ChatActivityEnterView enterView) {
        return enterView != null ? enterView.getSupportTemplates() : null;
    }

    public static boolean isOpen(ChatActivityEnterView enterView) {
        final SupportTemplatesComposer composer = of(enterView);
        return composer != null && isOpen(composer.panel);
    }

    public static void cancel(ChatActivityEnterView enterView) {
        if (isOpen(enterView)) {
            of(enterView).cancel();
        }
    }

    public static void close(ChatActivityEnterView enterView) {
        if (isOpen(enterView)) {
            of(enterView).closePanel();
        }
    }

    public static void setBottomOffset(ChatActivityEnterView enterView, float offset) {
        final SupportTemplatesComposer composer = of(enterView);
        if (composer != null && composer.panel != null) {
            composer.panel.setBottomOffset(offset);
        }
    }

    private static boolean isOpen(SupportTemplatesPanel panel) {
        return panel != null && panel.isOpen();
    }

    public int nearAttachWidth() {
        return available ? dp(SLOT_DP) : 0;
    }

    private void place() {
        final boolean attachInInput = enterView.isAttachInInput();
        final View attachLayout = enterView.getAttachLayout();
        final boolean attachLayoutShown =
            attachLayout != null && attachLayout.getVisibility() == View.VISIBLE;
        final float target = attachInInput ? 0 : dp(SLOT_DP);
        if (target != slide) {
            slide = target;
            button.animate()
                .translationX(target)
                .setDuration(SLIDE_MS)
                .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
                .start();
        }
        final boolean reserves = available && (attachLayoutShown || !attachInInput);
        reserve(enterView.getEditField(), reserves ? dp(SLOT_DP) : 0);
    }

    private void reserve(EditText field, int extra) {
        if (field == null) {
            return;
        }
        final int padding = field.getPaddingRight();
        if (padding != ownPadding) {
            basePadding = padding;
        }
        ownPadding = basePadding + extra;
        if (padding != ownPadding) {
            field.setPadding(
                field.getPaddingLeft(),
                field.getPaddingTop(),
                ownPadding,
                field.getPaddingBottom()
            );
        }
    }

    private void shiftAttachLayout() {
        final View attachLayout = enterView.getAttachLayout();
        if (attachLayout == null) {
            return;
        }
        final ViewGroup.MarginLayoutParams params =
            (ViewGroup.MarginLayoutParams) attachLayout.getLayoutParams();
        if (attachLayoutMargin < 0) {
            attachLayoutMargin = params.rightMargin;
        }
        params.rightMargin = attachLayoutMargin + (available ? dp(SLOT_DP) : 0);
        attachLayout.setLayoutParams(params);
    }

    public boolean onKeyEvent(KeyEvent event) {
        if (event.getKeyCode() != KeyEvent.KEYCODE_TAB || event.isShiftPressed()
            || event.isCtrlPressed() || event.isAltPressed() || event.isMetaPressed()) {
            return false;
        }
        refresh();
        final SupportTemplatesInput.Action action =
            SupportTemplatesInput.tabAction(available, isAutocomplete());
        if (action == SupportTemplatesInput.Action.NONE) {
            return false;
        }
        if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() > 0) {
            return true;
        }
        if (action == SupportTemplatesInput.Action.OPEN) {
            openPanel();
        } else {
            expandKey();
        }
        return true;
    }

    private void onButtonPressed() {
        if (!button.isActionable()) {
            return;
        }
        switch (SupportTemplatesInput.buttonAction(isOpen(panel), isAutocomplete())) {
            case CLOSE:
                cancel();
                break;
            case EXPAND_OR_OPEN:
                if (!expandKey()) {
                    openPanel();
                }
                break;
            default:
                openPanel();
                break;
        }
    }

    private SupportTemplates templates() {
        final SupportTemplateFiles files =
            SupportController.getInstance(account).getTemplateFiles();
        return files != null ? files.templates() : new SupportTemplates(Collections.emptyMap());
    }

    private boolean isAutocomplete() {
        final SupportSettings settings = SupportController.getInstance(account).getSettings();
        return settings == null || settings.isTemplatesAutocomplete();
    }

    private void refresh() {
        final boolean nowAvailable = SupportTemplatesInput.isAvailable(
            SupportClaimScreens.isPlainChat(chat),
            usableTemplates,
            enterView.isRichDraftActive()
        );
        if (nowAvailable != available) {
            available = nowAvailable;
            button.setVisibility(available ? View.VISIBLE : View.GONE);
            shiftAttachLayout();
            if (!available) {
                closePanel();
            }
        }
        button.setShown(SupportTemplatesInput.showsButton(available, enterView.isPopupShowing()));
    }

    private void attach() {
        NotificationCenter.getInstance(account)
            .addObserver(this, NotificationCenter.supportTemplatesDidChange);
        usableTemplates = SupportTemplatesInput.hasUsableTemplates(templates());
        button.getViewTreeObserver().addOnPreDrawListener(followComposer);
        refresh();
    }

    private void detach() {
        NotificationCenter.getInstance(account)
            .removeObserver(this, NotificationCenter.supportTemplatesDidChange);
        button.getViewTreeObserver().removeOnPreDrawListener(followComposer);
    }

    @Override
    public void didReceivedNotification(int id, int account, Object... args) {
        if (id == NotificationCenter.supportTemplatesDidChange) {
            usableTemplates = SupportTemplatesInput.hasUsableTemplates(templates());
            refresh();
        }
    }

    private void openPanel() {
        if (panel == null || panel.isOpen()) {
            return;
        }
        panel.open();
        button.setOpen(true);
        if (panelListener != null) {
            panelListener.accept(true);
        }
    }

    private void closePanel() {
        if (!isOpen(panel)) {
            return;
        }
        panel.close();
        button.setOpen(false);
        if (panelListener != null) {
            panelListener.accept(false);
        }
    }

    private void cancel() {
        focusField();
        closePanel();
    }

    private boolean expandKey() {
        final EditText field = enterView.getEditField();
        if (field == null || field.getText() == null) {
            return false;
        }
        final SupportTemplates.Expansion expansion = SupportTemplatesInput.expansion(
            templates(),
            field.getText().toString(),
            field.getSelectionStart(),
            field.getSelectionEnd()
        );
        if (expansion == null) {
            return false;
        }
        if (SupportTemplatesInput.inserts(expansion)) {
            insert(field, expansion.value, expansion.range.start, expansion.range.end());
        }
        return true;
    }

    private void insert(EditText field, String value, int start, int end) {
        field.getText().replace(start, end, value);
        field.setSelection(Math.min(start + value.length(), field.length()));
    }

    private void focusField() {
        final EditText field = enterView.getEditField();
        if (field != null) {
            field.requestFocus();
            AndroidUtilities.showKeyboard(field);
        }
    }

    @Override
    public void onChosen(SupportTemplatesQuestion question) {
        final EditText field = enterView.getEditField();
        if (field == null || field.getText() == null) {
            return;
        }
        focusField();
        closePanel();
        final int selectionStart = field.getSelectionStart();
        final int selectionEnd = field.getSelectionEnd();
        final int start = Math.max(0, Math.min(selectionStart, selectionEnd));
        final int end = Math.min(field.length(), Math.max(selectionStart, selectionEnd));
        insert(field, question.value, start, Math.max(start, end));
    }

    @Override
    public void onCancelled() {
        cancel();
    }

    @Override
    public void onLostFocus() {
        closePanel();
    }
}
