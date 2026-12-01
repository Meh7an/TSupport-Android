package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.text.Editable;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.FrameLayout;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.MessagesController;
import org.telegram.messenger.NotificationCenter;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportSettings;
import org.telegram.messenger.supportmode.SupportTemplateContact;
import org.telegram.messenger.supportmode.SupportTemplateContactChoice;
import org.telegram.messenger.supportmode.SupportTemplateFiles;
import org.telegram.messenger.supportmode.SupportTemplates;
import org.telegram.messenger.supportmode.SupportTemplatesInput;
import org.telegram.messenger.supportmode.SupportTemplatesQuestion;
import org.telegram.messenger.supportmode.SupportTemplatesSlashList;
import org.telegram.messenger.supportmode.SupportTextRange;
import org.telegram.tgnet.TLRPC;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.ChatActivity;
import org.telegram.ui.Components.AlertsCreator;
import org.telegram.ui.Components.BulletinFactory;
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
    private final Theme.ResourcesProvider resourcesProvider;
    private final SupportTemplatesButton button;
    private final ViewTreeObserver.OnPreDrawListener followComposer;

    private SupportTemplatesPanel panel;
    private Consumer<Boolean> panelListener;
    private SupportTextRange slashRange;
    private int returnPosition = -1;
    private boolean slashEnterDown;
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
        this.resourcesProvider = resourcesProvider;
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

    public static void insertAtSelection(EditText field, String value) {
        insert(field, value, null);
    }

    public static void onComposerChanged(ChatActivityEnterView enterView) {
        final SupportTemplatesComposer composer = of(enterView);
        if (composer != null) {
            composer.updateSlash();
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
        if (onSlashKey(event)) {
            return true;
        }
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

    private boolean onSlashKey(KeyEvent event) {
        switch (event.getKeyCode()) {
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                return onSlashReturn(event);
            case KeyEvent.KEYCODE_DPAD_UP:
                return onSlashMove(event, -1);
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return onSlashMove(event, 1);
            default:
                return false;
        }
    }

    private boolean onSlashMove(KeyEvent event, int delta) {
        if (!isSlashOpen() || !panel.canMoveSelection(delta)) {
            return false;
        }
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            panel.moveSelection(delta);
        }
        return true;
    }

    private boolean onSlashReturn(KeyEvent event) {
        final boolean down = event.getAction() == KeyEvent.ACTION_DOWN;
        if (slashEnterDown && (!down || event.getRepeatCount() > 0)) {
            slashEnterDown = down;
            return true;
        }
        slashEnterDown = false;
        if (!down || selectedSlashRow() == null) {
            return false;
        }
        slashEnterDown = true;
        chooseSlash();
        return true;
    }

    public boolean takesReturn(CharSequence text, int start, int before, int count) {
        if (selectedSlashRow() == null) {
            return false;
        }
        returnPosition = SupportTemplatesSlashList.returnPosition(
            text, start, before, count, slashRange
        );
        return returnPosition >= 0;
    }

    public void afterTextChanged(Editable editable) {
        final int position = returnPosition;
        if (position < 0) {
            return;
        }
        returnPosition = -1;
        if (position < editable.length() && editable.charAt(position) == '\n') {
            editable.delete(position, position + 1);
        }
        AndroidUtilities.runOnUIThread(this::chooseSlash);
    }

    private void updateSlash() {
        final EditText field = enterView.getEditField();
        if (panel == null || field == null || field.getText() == null || returnPosition >= 0) {
            return;
        }
        refresh();
        final SupportTemplatesSlashList list = SupportTemplatesSlashList.evaluate(
            templates(),
            available,
            field.getText().toString(),
            field.getSelectionStart(),
            field.getSelectionEnd(),
            panelState()
        );
        switch (list.action) {
            case OPEN:
                slashRange = list.range;
                panel.openSlash(list.rows);
                onPanelOpened();
                break;
            case UPDATE:
                slashRange = list.range;
                panel.updateSlashRows(list.rows);
                break;
            case CLOSE:
                closePanel();
                break;
            default:
                break;
        }
    }

    private SupportTemplatesSlashList.Panel panelState() {
        if (!isOpen(panel)) {
            return SupportTemplatesSlashList.Panel.CLOSED;
        }
        return panel.isSlashMode()
            ? SupportTemplatesSlashList.Panel.SLASH
            : SupportTemplatesSlashList.Panel.SEARCH;
    }

    private boolean isSlashOpen() {
        return panel != null && panel.isSlashMode();
    }

    private SupportTemplatesQuestion selectedSlashRow() {
        return isSlashOpen() ? panel.selectedRow() : null;
    }

    private void chooseSlash() {
        final SupportTemplatesQuestion row = selectedSlashRow();
        if (row != null) {
            choose(row.value, slashRange);
        }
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
        onPanelOpened();
    }

    private void onPanelOpened() {
        button.setOpen(true);
        if (panelListener != null) {
            panelListener.accept(true);
        }
    }

    private void closePanel() {
        slashRange = null;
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
        choose(expansion.value, expansion.range);
        return true;
    }

    private void choose(String value, SupportTextRange range) {
        final EditText field = enterView.getEditField();
        if (field == null || field.getText() == null) {
            return;
        }
        if (SupportTemplateContact.isContact(value)) {
            chooseContact(field, value, range);
            return;
        }
        focusField();
        closePanel();
        insert(field, value, range);
    }

    private void chooseContact(EditText field, String value, SupportTextRange range) {
        final SupportTemplateContactChoice choice = SupportTemplateContactChoice.of(
            value,
            enterView.isEditingMessage(),
            field.getText().toString(),
            SupportTemplateContactChoice.selection(
                field.getSelectionStart(),
                field.getSelectionEnd()
            ),
            range
        );
        switch (choice.result) {
            case MALFORMED:
                toast(R.string.SupportContactTemplatesMalformed);
                return;
            case EDITING:
                toast(R.string.SupportContactTemplatesFinishEditing);
                return;
            default:
                break;
        }
        if (isOpen(panel) && !panel.isSlashMode()) {
            focusField();
        }
        closePanel();
        SupportTemplateContactSheet.show(
            chat,
            enterView,
            resourcesProvider,
            choice,
            switches -> sendContact(choice.contact, range, switches)
        );
    }

    private void sendContact(
        SupportTemplateContact contact,
        SupportTextRange range,
        boolean switches
    ) {
        final EditText field = enterView.getEditField();
        if (field == null || field.getText() == null) {
            return;
        }
        insert(field, contact.comment, range);
        final TLRPC.User user = new TLRPC.TL_user();
        user.phone = contact.phone;
        user.first_name = contact.firstName;
        user.last_name = contact.lastName;
        final int count = SupportTemplateContactChoice.paidMessageCount(
            field.length(),
            MessagesController.getInstance(account).getMaxMessageLength()
        );
        AlertsCreator.ensurePaidMessageConfirmation(
            account,
            chat.getDialogId(),
            count,
            price -> enterView.sendWithSupportContact(user, switches, price)
        );
    }

    private void toast(int text) {
        BulletinFactory.of(chat).createSimpleBulletin(R.raw.info, getString(text)).show();
    }

    private static void insert(EditText field, String value, SupportTextRange range) {
        final SupportTextRange target = range != null && range.fitsIn(field.getText())
            ? range
            : selection(field);
        field.getText().replace(target.start, target.end(), value);
        field.setSelection(Math.min(target.start + value.length(), field.length()));
    }

    private static SupportTextRange selection(EditText field) {
        final int selectionStart = field.getSelectionStart();
        final int selectionEnd = field.getSelectionEnd();
        final int start = Math.max(0, Math.min(selectionStart, selectionEnd));
        final int end = Math.min(field.length(), Math.max(selectionStart, selectionEnd));
        return new SupportTextRange(start, Math.max(start, end) - start);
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
        choose(question.value, isSlashOpen() ? slashRange : null);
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
