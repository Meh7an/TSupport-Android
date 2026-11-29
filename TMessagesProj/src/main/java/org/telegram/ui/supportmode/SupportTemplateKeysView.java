package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;
import static org.telegram.messenger.LocaleController.getString;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportTemplatesText;
import org.telegram.ui.ActionBar.Theme;
import org.telegram.ui.Components.EditTextBoldCursor;

import java.util.ArrayList;
import java.util.List;

public class SupportTemplateKeysView extends ViewGroup {

    public interface Listener {
        void onAddKey(String key);

        void onRemoveKey(String key);

        void onPendingChanged(String text);
    }

    private static final int PADDING_HORIZONTAL = 21;
    private static final int PADDING_VERTICAL = 10;
    private static final int CHIP_HEIGHT = 32;
    private static final int CHIP_PADDING = 12;
    private static final int GAP = 6;
    private static final int FIELD_MIN_WIDTH = 100;
    private static final float CHIP_TEXT_SIZE = 14;
    private static final float FIELD_TEXT_SIZE = 17;
    private static final float CHIP_BACKGROUND_ALPHA = 0.05f;

    private final Theme.ResourcesProvider resourcesProvider;
    private final Listener listener;
    private final EditTextBoldCursor field;
    private final List<TextView> chips = new ArrayList<>();
    private final List<String> keys = new ArrayList<>();
    private TextView selected;

    public SupportTemplateKeysView(
        Context context,
        Theme.ResourcesProvider resourcesProvider,
        Listener listener
    ) {
        super(context);
        this.resourcesProvider = resourcesProvider;
        this.listener = listener;
        field = new EditTextBoldCursor(context);
        field.setTextSize(TypedValue.COMPLEX_UNIT_DIP, FIELD_TEXT_SIZE);
        field.setBackground(null);
        field.setPadding(0, 0, 0, 0);
        field.setSingleLine(true);
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        field.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setHintText(getString(R.string.SupportTemplatesKeysPlaceholder));
        field.setGravity(Gravity.CENTER_VERTICAL
            | (LocaleController.isRTL ? Gravity.RIGHT : Gravity.LEFT));
        field.setCursorSize(dp(20));
        field.setCursorWidth(1.5f);
        field.setOnEditorActionListener((view, actionId, event) -> {
            final boolean isEnter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER;
            if (actionId != EditorInfo.IME_ACTION_DONE && !isEnter) {
                return false;
            }
            if (event == null || event.getAction() == KeyEvent.ACTION_DOWN) {
                commitPending();
            }
            return true;
        });
        field.setOnKeyListener((view, keyCode, event) -> {
            if (keyCode != KeyEvent.KEYCODE_DEL || event.getAction() != KeyEvent.ACTION_DOWN
                || field.length() > 0 || chips.isEmpty()) {
                return false;
            }
            if (selected != null) {
                listener.onRemoveKey((String) selected.getTag());
            } else {
                select(chips.get(chips.size() - 1));
            }
            return true;
        });
        field.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                if (text.length() > 0) {
                    select(null);
                }
                listener.onPendingChanged(text.toString());
            }
        });
        addView(field);
        setOnClickListener(view -> field.requestFocus());
        updateColors();
    }

    public void setKeys(List<String> newKeys) {
        if (keys.equals(newKeys)) {
            return;
        }
        keys.clear();
        keys.addAll(newKeys);
        for (TextView chip : chips) {
            removeView(chip);
        }
        chips.clear();
        selected = null;
        for (String key : newKeys) {
            final TextView chip = createChip(key);
            chips.add(chip);
            addView(chip, getChildCount() - 1);
        }
        requestLayout();
    }

    public EditTextBoldCursor getField() {
        return field;
    }

    public void updateColors() {
        final int textColor =
            Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider);
        field.setTextColor(textColor);
        field.setCursorColor(textColor);
        field.setHintColor(
            Theme.getColor(Theme.key_windowBackgroundWhiteHintText, resourcesProvider)
        );
        for (TextView chip : chips) {
            applyChipColors(chip);
        }
    }

    private void commitPending() {
        final String text = field.getText() == null
            ? ""
            : SupportTemplatesText.trimmed(field.getText().toString());
        if (!TextUtils.isEmpty(text)) {
            listener.onAddKey(text);
        }
        field.setText("");
    }

    private TextView createChip(String key) {
        final TextView chip = new TextView(getContext());
        chip.setTag(key);
        chip.setText(key);
        chip.setSingleLine(true);
        chip.setEllipsize(TextUtils.TruncateAt.END);
        chip.setTextSize(TypedValue.COMPLEX_UNIT_DIP, CHIP_TEXT_SIZE);
        chip.setGravity(Gravity.CENTER);
        chip.setPadding(dp(CHIP_PADDING), 0, dp(CHIP_PADDING), 0);
        chip.setOnClickListener(view -> {
            if (selected == chip) {
                listener.onRemoveKey(key);
            } else {
                select(chip);
                field.requestFocus();
            }
        });
        applyChipColors(chip);
        return chip;
    }

    private void select(TextView chip) {
        if (selected == chip) {
            return;
        }
        final TextView previous = selected;
        selected = chip;
        if (previous != null) {
            applyChipColors(previous);
        }
        if (chip != null) {
            applyChipColors(chip);
        }
    }

    private void applyChipColors(TextView chip) {
        final boolean isSelected = chip == selected;
        final GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(CHIP_HEIGHT / 2f));
        background.setColor(isSelected
            ? Theme.getColor(Theme.key_featuredStickers_addButton, resourcesProvider)
            : Theme.multAlpha(
                Theme.getColor(Theme.key_windowBackgroundWhiteBlackText, resourcesProvider),
                CHIP_BACKGROUND_ALPHA
            ));
        chip.setBackground(background);
        chip.setTextColor(Theme.getColor(
            isSelected ? Theme.key_featuredStickers_buttonText : Theme.key_groupcreate_spanText,
            resourcesProvider
        ));
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        final int width = MeasureSpec.getSize(widthMeasureSpec);
        final int available = width - dp(PADDING_HORIZONTAL) * 2;
        final int chipHeight = dp(CHIP_HEIGHT);
        final int gap = dp(GAP);
        int x = 0;
        int y = dp(PADDING_VERTICAL);
        for (TextView chip : chips) {
            chip.measure(
                MeasureSpec.makeMeasureSpec(available, MeasureSpec.AT_MOST),
                MeasureSpec.makeMeasureSpec(chipHeight, MeasureSpec.EXACTLY)
            );
            if (x > 0 && x + chip.getMeasuredWidth() > available) {
                x = 0;
                y += chipHeight + gap;
            }
            x += chip.getMeasuredWidth() + gap;
        }
        if (x > 0 && available - x < dp(FIELD_MIN_WIDTH)) {
            x = 0;
            y += chipHeight + gap;
        }
        field.measure(
            MeasureSpec.makeMeasureSpec(available - x, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(chipHeight, MeasureSpec.EXACTLY)
        );
        setMeasuredDimension(width, y + chipHeight + dp(PADDING_VERTICAL));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        final int width = right - left;
        final int available = width - dp(PADDING_HORIZONTAL) * 2;
        final int chipHeight = dp(CHIP_HEIGHT);
        final int gap = dp(GAP);
        int x = 0;
        int y = dp(PADDING_VERTICAL);
        for (TextView chip : chips) {
            if (x > 0 && x + chip.getMeasuredWidth() > available) {
                x = 0;
                y += chipHeight + gap;
            }
            place(chip, x, y, width);
            x += chip.getMeasuredWidth() + gap;
        }
        if (x > 0 && available - x < dp(FIELD_MIN_WIDTH)) {
            x = 0;
            y += chipHeight + gap;
        }
        place(field, x, y, width);
    }

    private static void place(View child, int x, int y, int width) {
        final int start = dp(PADDING_HORIZONTAL) + x;
        final int left = LocaleController.isRTL ? width - start - child.getMeasuredWidth() : start;
        child.layout(left, y, left + child.getMeasuredWidth(), y + child.getMeasuredHeight());
    }
}
