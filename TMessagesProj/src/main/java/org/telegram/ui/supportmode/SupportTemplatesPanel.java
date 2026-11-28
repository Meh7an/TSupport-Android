package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;

import org.telegram.messenger.AndroidUtilities;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.supportmode.SupportTemplates;
import org.telegram.messenger.supportmode.SupportTemplatesInput;
import org.telegram.messenger.supportmode.SupportTemplatesQuestion;
import org.telegram.messenger.supportmode.SupportTemplatesSlashList;
import org.telegram.ui.ActionBar.ActionBar;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.CubicBezierInterpolator;
import org.telegram.ui.Components.EditTextBoldCursor;
import org.telegram.ui.Components.LayoutHelper;
import org.telegram.ui.Components.blur3.drawable.BlurredBackgroundDrawable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public final class SupportTemplatesPanel extends FrameLayout {

    public interface Listener {
        void onChosen(SupportTemplatesQuestion question);

        void onCancelled();

        void onLostFocus();
    }

    private static final int CARD_INSET_DP = 8;
    private static final int CARD_RADIUS_DP = 20;
    private static final int GLASS_PADDING_DP = 5;
    private static final int MAX_LIST_HEIGHT_DP = 300;
    private static final int HINT_HEIGHT_DP = 96;
    private static final int APPEAR_OFFSET_DP = 24;
    private static final long APPEAR_MS = 300;
    private static final long FADE_MS = 200;
    private static final float DEFAULT_FONT_SIZE = 16;

    private final Theme.ResourcesProvider resourcesProvider;
    private final Supplier<SupportTemplates> templates;
    private final Listener listener;
    private final LinearLayout card;
    private final EditTextBoldCursor searchField;
    private final ListView listView;
    private final LinearLayout rowsView;
    private final TextView hintView;
    private final List<Row> rowViews = new ArrayList<>();
    private final Path clipPath = new Path();
    private final RectF clipBounds = new RectF();

    private BlurredBackgroundDrawable background;
    private List<SupportTemplatesQuestion> rows = Collections.emptyList();
    private int selectedIndex;
    private float bottomOffset;
    private boolean open;
    private boolean slashMode;

    public SupportTemplatesPanel(
        Context context,
        Theme.ResourcesProvider resourcesProvider,
        Supplier<SupportTemplates> templates,
        Listener listener
    ) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.templates = templates;
        this.listener = listener;
        setVisibility(GONE);
        setWillNotDraw(false);

        card = new LinearLayout(context);
        card.setOrientation(LinearLayout.VERTICAL);
        addView(card, LayoutHelper.createFrame(
            LayoutHelper.MATCH_PARENT,
            LayoutHelper.WRAP_CONTENT,
            Gravity.BOTTOM,
            CARD_INSET_DP,
            0,
            CARD_INSET_DP,
            0
        ));

        searchField = createSearchField(context);
        card.addView(searchField, LayoutHelper.createLinear(
            LayoutHelper.MATCH_PARENT,
            LayoutHelper.WRAP_CONTENT,
            CARD_INSET_DP,
            CARD_INSET_DP,
            CARD_INSET_DP,
            CARD_INSET_DP
        ));

        listView = new ListView(context);
        listView.setVerticalScrollBarEnabled(false);
        rowsView = new LinearLayout(context);
        rowsView.setOrientation(LinearLayout.VERTICAL);
        listView.addView(rowsView, new ScrollView.LayoutParams(
            LayoutHelper.MATCH_PARENT,
            LayoutHelper.WRAP_CONTENT
        ));
        card.addView(listView, LayoutHelper.createLinear(
            LayoutHelper.MATCH_PARENT,
            LayoutHelper.WRAP_CONTENT
        ));

        hintView = new TextView(context);
        hintView.setText(getString(R.string.SupportTemplatesPanelSearchHint));
        hintView.setTextSize(TypedValue.COMPLEX_UNIT_DIP, scaled(14));
        hintView.setTextColor(color(Theme.key_windowBackgroundWhiteGrayText));
        hintView.setGravity(Gravity.CENTER);
        hintView.setMaxLines(2);
        hintView.setPadding(dp(16), 0, dp(16), 0);
        card.addView(hintView, LayoutHelper.createLinear(
            LayoutHelper.MATCH_PARENT,
            HINT_HEIGHT_DP
        ));
    }

    private EditTextBoldCursor createSearchField(Context context) {
        final EditTextBoldCursor field = new EditTextBoldCursor(context);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, scaled(16));
        field.setTextColor(color(Theme.key_windowBackgroundWhiteBlackText));
        field.setHintTextColor(color(Theme.key_windowBackgroundWhiteHintText));
        field.setHint(getString(R.string.SupportTemplatesPanelSearchPlaceholder));
        field.setCursorColor(color(Theme.key_windowBackgroundWhiteBlackText));
        field.setCursorSize(dp(20));
        field.setCursorWidth(1.5f);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setBackground(Theme.createRoundRectDrawable(
            dp(10),
            color(Theme.key_chat_emojiSearchBackground)
        ));
        field.setPadding(dp(12), dp(8), dp(12), dp(8));
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                search(text.toString());
            }
        });
        field.setOnEditorActionListener((view, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) {
                submit();
                return true;
            }
            return false;
        });
        field.setOnKeyListener((view, keyCode, event) -> onSearchKey(keyCode, event));
        field.setOnFocusChangeListener((view, focused) -> {
            if (!focused && open) {
                listener.onLostFocus();
            }
        });
        return field;
    }

    public void setCardBackground(@NonNull BlurredBackgroundDrawable background) {
        this.background = background;
        background.setRadius(dp(CARD_RADIUS_DP));
        background.setPadding(dp(GLASS_PADDING_DP));
        invalidate();
    }

    public void setBottomOffset(float offset) {
        setTranslationY(-offset);
        if (Math.abs(bottomOffset - offset) >= 1) {
            bottomOffset = offset;
            if (open) {
                requestLayout();
            }
        }
    }

    public boolean isOpen() {
        return open;
    }

    public boolean isSlashMode() {
        return open && slashMode;
    }

    public void open() {
        if (open) {
            return;
        }
        open = true;
        setSlashMode(false);
        searchField.setText("");
        search("");
        appear();
        searchField.requestFocus();
        AndroidUtilities.showKeyboard(searchField);
    }

    public void openSlash(List<SupportTemplatesQuestion> slashRows) {
        if (open) {
            return;
        }
        open = true;
        setSlashMode(true);
        showRows(slashRows);
        appear();
    }

    public void updateSlashRows(List<SupportTemplatesQuestion> slashRows) {
        if (isSlashMode() && !rows.equals(slashRows)) {
            showRows(slashRows);
        }
    }

    public boolean canMoveSelection(int delta) {
        return SupportTemplatesSlashList.canMove(selectedIndex, rows.size(), delta);
    }

    public SupportTemplatesQuestion selectedRow() {
        return canMoveSelection(0) ? rows.get(selectedIndex) : null;
    }

    private void setSlashMode(boolean slash) {
        slashMode = slash;
        searchField.setVisibility(slash ? GONE : VISIBLE);
    }

    private void appear() {
        animate().cancel();
        card.animate().cancel();
        setVisibility(VISIBLE);
        setAlpha(0);
        card.setTranslationY(dp(APPEAR_OFFSET_DP));
        animate().alpha(1).setDuration(FADE_MS).setListener(null).start();
        card.animate()
            .translationY(0)
            .setDuration(APPEAR_MS)
            .setInterpolator(CubicBezierInterpolator.EASE_OUT_QUINT)
            .setUpdateListener(animation -> invalidate())
            .start();
    }

    public void close() {
        if (!open) {
            return;
        }
        open = false;
        card.animate().cancel();
        card.animate()
            .translationY(dp(APPEAR_OFFSET_DP))
            .setDuration(FADE_MS)
            .setInterpolator(CubicBezierInterpolator.EASE_IN)
            .setUpdateListener(animation -> invalidate())
            .start();
        animate().cancel();
        animate().alpha(0).setDuration(FADE_MS).withEndAction(() -> {
            if (!open) {
                setVisibility(GONE);
            }
        }).start();
    }

    private void search(String text) {
        showRows(templates.get().query(text));
    }

    private void showRows(List<SupportTemplatesQuestion> shown) {
        rows = shown;
        selectedIndex = 0;
        updateRows();
        listView.scrollTo(0, 0);
    }

    private boolean onSearchKey(int keyCode, KeyEvent event) {
        final int move;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_UP:
                move = -1;
                break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                move = 1;
                break;
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_ESCAPE:
            case KeyEvent.KEYCODE_TAB:
                move = 0;
                break;
            default:
                return false;
        }
        if (event.getAction() != KeyEvent.ACTION_DOWN) {
            return true;
        }
        if (move != 0) {
            moveSelection(move);
        } else if (keyCode == KeyEvent.KEYCODE_ESCAPE || keyCode == KeyEvent.KEYCODE_TAB) {
            listener.onCancelled();
        } else {
            submit();
        }
        return true;
    }

    public void moveSelection(int delta) {
        if (!canMoveSelection(delta)) {
            return;
        }
        selectedIndex += delta;
        updateRows();
        final Row row = rowViews.get(selectedIndex);
        listView.post(() -> listView.scrollToShow(row));
    }

    private void submit() {
        if (selectedIndex >= 0 && selectedIndex < rows.size()) {
            listener.onChosen(rows.get(selectedIndex));
        }
    }

    private void updateRows() {
        while (rowViews.size() < rows.size()) {
            final Row row = new Row(getContext());
            final int index = rowViews.size();
            row.setOnClickListener(view -> {
                selectedIndex = index;
                submit();
            });
            rowViews.add(row);
            rowsView.addView(row, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT,
                LayoutHelper.WRAP_CONTENT
            ));
        }
        for (int i = 0; i < rowViews.size(); i++) {
            final Row row = rowViews.get(i);
            if (i >= rows.size()) {
                row.setVisibility(GONE);
                continue;
            }
            row.setVisibility(VISIBLE);
            row.bind(rows.get(i), i == selectedIndex, i == rows.size() - 1);
        }
        listView.setVisibility(rows.isEmpty() ? GONE : VISIBLE);
        hintView.setVisibility(rows.isEmpty() ? VISIBLE : GONE);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int reserved = AndroidUtilities.statusBarHeight
            + ActionBar.getCurrentActionBarHeight()
            + dp(CARD_INSET_DP);
        final int available = Math.max(
            0,
            MeasureSpec.getSize(heightMeasureSpec) - (int) bottomOffset - reserved
        );
        final int fieldWidth = MeasureSpec.getSize(widthMeasureSpec) - dp(CARD_INSET_DP) * 4;
        searchField.measure(
            MeasureSpec.makeMeasureSpec(Math.max(0, fieldWidth), MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        );
        final int searchHeight = slashMode
            ? 0
            : searchField.getMeasuredHeight() + dp(CARD_INSET_DP) * 2;
        listView.maxHeight = Math.min(dp(MAX_LIST_HEIGHT_DP), Math.max(0, available - searchHeight));
        super.onMeasure(
            widthMeasureSpec,
            MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST)
        );
    }

    @Override
    protected void dispatchDraw(@NonNull Canvas canvas) {
        if (background == null) {
            super.dispatchDraw(canvas);
            return;
        }
        final int top = (int) (card.getTop() + card.getTranslationY());
        final int glass = dp(GLASS_PADDING_DP);
        background.setBounds(
            card.getLeft() - glass,
            top - glass,
            card.getRight() + glass,
            top + card.getHeight() + glass
        );
        background.draw(canvas);
        clipBounds.set(background.getPaddedBounds());
        clipPath.rewind();
        final float radius = dp(CARD_RADIUS_DP);
        clipPath.addRoundRect(clipBounds, radius, radius, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(clipPath);
        super.dispatchDraw(canvas);
        canvas.restore();
    }

    private int color(int key) {
        return Theme.getColor(key, resourcesProvider);
    }

    private static float scaled(float size) {
        return size * SharedConfig.fontSize / DEFAULT_FONT_SIZE;
    }

    private static final class ListView extends ScrollView {
        int maxHeight = Integer.MAX_VALUE;

        ListView(Context context) {
            super(context);
        }

        void scrollToShow(View child) {
            if (child.getTop() < getScrollY()) {
                scrollTo(0, child.getTop());
            } else if (child.getBottom() > getScrollY() + getHeight()) {
                scrollTo(0, child.getBottom() - getHeight());
            }
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            super.onMeasure(
                widthMeasureSpec,
                MeasureSpec.makeMeasureSpec(maxHeight, MeasureSpec.AT_MOST)
            );
        }
    }

    private final class Row extends LinearLayout {
        private final TextView question;
        private final TextView keys;
        private final TextView answer;
        private final Paint separatorPaint = new Paint();
        private boolean separatorShown;

        Row(Context context) {
            super(context);
            setOrientation(VERTICAL);
            setPadding(dp(16), dp(9), dp(16), dp(8));
            setWillNotDraw(false);
            question = label(context, 14, Theme.key_windowBackgroundWhiteBlueText4);
            question.setTypeface(AndroidUtilities.bold());
            keys = label(context, 13, Theme.key_windowBackgroundWhiteGrayText);
            answer = label(context, 14, Theme.key_windowBackgroundWhiteBlackText);
            answer.setMaxLines(2);
            answer.setEllipsize(TextUtils.TruncateAt.END);
            separatorPaint.setColor(color(Theme.key_divider));
        }

        private TextView label(Context context, float size, int colorKey) {
            final TextView label = new TextView(context);
            label.setTextSize(TypedValue.COMPLEX_UNIT_DIP, scaled(size));
            label.setTextColor(color(colorKey));
            label.setTypeface(Typeface.DEFAULT);
            addView(label, LayoutHelper.createLinear(
                LayoutHelper.MATCH_PARENT,
                LayoutHelper.WRAP_CONTENT,
                0,
                0,
                0,
                1
            ));
            return label;
        }

        void bind(SupportTemplatesQuestion template, boolean selected, boolean last) {
            show(question, template.question);
            show(keys, TextUtils.join(", ", template.originalKeys));
            show(answer, template.value);
            setContentDescription(template.question + ", " + template.value);
            setSelected(selected);
            setBackground(selected
                ? new ColorDrawable(color(Theme.key_listSelector))
                : Theme.getSelectorDrawable(false, resourcesProvider));
            separatorShown = !last;
            invalidate();
        }

        private void show(TextView label, String text) {
            label.setVisibility(text.isEmpty() ? GONE : VISIBLE);
            label.setText(text);
            final boolean rightToLeft = SupportTemplatesInput.isRightToLeft(text);
            label.setGravity(rightToLeft ? Gravity.RIGHT : Gravity.LEFT);
        }

        @Override
        protected void dispatchDraw(@NonNull Canvas canvas) {
            super.dispatchDraw(canvas);
            if (separatorShown) {
                canvas.drawRect(
                    dp(16),
                    getHeight() - Math.max(1, dp(0.5f)),
                    getWidth() - dp(16),
                    getHeight(),
                    separatorPaint
                );
            }
        }
    }
}
