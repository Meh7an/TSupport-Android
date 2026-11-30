package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextPaint;
import android.text.TextUtils;

import androidx.core.graphics.ColorUtils;

import org.telegram.messenger.LocaleController;
import org.telegram.messenger.MessageObject;
import org.telegram.messenger.R;
import org.telegram.messenger.SharedConfig;
import org.telegram.messenger.supportmode.SupportController;
import org.telegram.messenger.supportmode.SupportTagsSelectionRules;
import org.telegram.messenger.supportmode.SupportTrailingTags;
import org.telegram.messenger.supportmode.SupportTrailingTagsRules;

import java.util.List;

public final class SupportTagsRow {

    private static final Object measureLock = new Object();
    private static TextPaint measurePaint;
    private static TextPaint drawPaint;
    private static Paint fillPaint;
    private static final RectF pillRect = new RectF();

    public final MessageObject owner;
    public final SupportTrailingTagsRules.Footer footer;
    private final int contentWidth;
    private boolean expanded;
    private SupportTrailingTagsRules.Layout layout;
    private String[] tagLabels;
    private int pillHeight;
    private float baseline;
    private float textSize;
    private int baseTextWidth;
    private int baseLastLineWidth;
    private float drawX;
    private float drawY;
    private boolean drawn;
    public int height;
    public int width;
    public int lastRowWidth;

    private SupportTagsRow(MessageObject owner, int contentWidth) {
        this.owner = owner;
        this.footer = owner.supportTags;
        this.contentWidth = Math.max(1, contentWidth);
        this.expanded = startsExpanded(owner);
        measure();
    }

    public static SupportTagsRow attach(MessageObject message, int contentWidth) {
        if (message.supportTags == null) {
            return null;
        }
        final SupportTagsRow row = new SupportTagsRow(message, contentWidth);
        row.baseTextWidth = message.textWidth;
        row.baseLastLineWidth = message.lastLineWidth;
        row.applyToText();
        return row;
    }

    public static SupportTagsRow forCaption(CharSequence caption, int contentWidth) {
        final MessageObject owner = SupportTrailingTags.captionOwner(caption);
        return owner == null ? null : new SupportTagsRow(owner, contentWidth);
    }

    public static CharSequence layoutText(SupportTagsRow row, CharSequence text) {
        return row == null ? text : SupportTrailingTags.cut(row.footer, text);
    }

    public static boolean replacesText(SupportTagsRow row) {
        return row != null && row.footer.textEnd == 0;
    }

    public static int heightOf(SupportTagsRow row) {
        return row == null ? 0 : row.height;
    }

    public static void applyTo(SupportTagsRow row, MessageObject.TextLayoutBlocks blocks) {
        if (row == null) {
            return;
        }
        blocks.textWidth = Math.max(blocks.textWidth, row.width);
        blocks.lastLineWidth = row.lastRowWidth;
    }

    public static boolean setExpanded(MessageObject message, boolean expanded) {
        if (message.supportTagsExpanded != null && message.supportTagsExpanded == expanded) {
            return false;
        }
        message.supportTagsExpanded = expanded;
        final SupportTagsRow row = message.supportTagsRow;
        if (row != null && row.expanded != expanded) {
            row.expanded = expanded;
            row.measure();
            row.applyToText();
        }
        return true;
    }

    public static void draw(SupportTagsRow row, Canvas canvas, float x, float bottom, int areaWidth, int linkColor, int textColor, int pressedPill, float alpha) {
        if (row != null && alpha > 0) {
            row.draw(canvas, x, bottom - row.height, Math.max(areaWidth, row.width), linkColor, textColor, pressedPill, alpha);
        }
    }

    private static boolean startsExpanded(MessageObject message) {
        if (message.supportTagsExpanded != null) {
            return message.supportTagsExpanded;
        }
        return !SupportController.getInstance(message.currentAccount).collapsesMiddleTags();
    }

    public boolean isExpanded() {
        return expanded;
    }

    public int pillCount() {
        return layout.pills.size();
    }

    public boolean isToggle(int pill) {
        return layout.pills.get(pill).isToggle();
    }

    public String hashtag(int pill) {
        final SupportTrailingTagsRules.Pill item = layout.pills.get(pill);
        return item.isToggle() ? null : footer.hashtags.get(item.index);
    }

    public String accessibilityLabel(int pill) {
        final SupportTrailingTagsRules.Pill item = layout.pills.get(pill);
        if (!item.isToggle()) {
            return footer.hashtags.get(item.index);
        }
        if (layout.hiddenCount > 0) {
            return LocaleController.formatPluralString("SupportTagsShowMore", layout.hiddenCount);
        }
        return LocaleController.getString(R.string.SupportTagsShowFewer);
    }

    public void pillBounds(int pill, Rect out) {
        final SupportTrailingTagsRules.Pill item = layout.pills.get(pill);
        final float top = drawY + dp(7) + item.row * (pillHeight + dp(4));
        out.set((int) (drawX + item.x), (int) top, (int) Math.ceil(drawX + item.x + item.width), (int) top + pillHeight);
    }

    public int pillAt(float x, float y) {
        final float localX = x - drawX;
        final float localY = y - drawY - dp(7);
        if (localY < 0) {
            return -1;
        }
        for (int i = 0, size = layout.pills.size(); i < size; i++) {
            final SupportTrailingTagsRules.Pill item = layout.pills.get(i);
            final float top = item.row * (pillHeight + dp(4));
            if (localX >= item.x && localX <= item.x + item.width && localY >= top && localY <= top + pillHeight) {
                return i;
            }
        }
        return -1;
    }

    public void targets(List<SupportTagsSelectionRules.Target> out) {
        out.clear();
        if (!drawn) {
            return;
        }
        for (int i = 0, size = layout.pills.size(); i < size; i++) {
            final SupportTrailingTagsRules.Pill item = layout.pills.get(i);
            if (item.isToggle()) {
                continue;
            }
            final int start = footer.textEnd + footer.selectionStart(item.index);
            final float top = drawY + dp(7) + item.row * (pillHeight + dp(4));
            out.add(new SupportTagsSelectionRules.Target(start, start + footer.hashtags.get(item.index).length(), drawX + item.x, top, drawX + item.x + item.width, top + pillHeight));
        }
    }

    public void drawSelection(Canvas canvas, int start, int end, int color, float alpha) {
        if (!drawn || start >= end || alpha <= 0) {
            return;
        }
        if (fillPaint == null) {
            fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        }
        fillPaint.setColor(ColorUtils.setAlphaComponent(color, (int) (Color.alpha(color) * alpha)));
        final float radius = pillHeight / 2f;
        for (int i = 0, size = layout.pills.size(); i < size; i++) {
            final SupportTrailingTagsRules.Pill item = layout.pills.get(i);
            if (item.isToggle()) {
                continue;
            }
            final int tagStart = footer.textEnd + footer.selectionStart(item.index);
            if (Math.max(start, tagStart) >= Math.min(end, tagStart + footer.hashtags.get(item.index).length())) {
                continue;
            }
            final float top = drawY + dp(7) + item.row * (pillHeight + dp(4));
            pillRect.set(drawX + item.x, top, drawX + item.x + item.width, top + pillHeight);
            canvas.drawRoundRect(pillRect, radius, radius, fillPaint);
        }
    }

    private void applyToText() {
        owner.textWidth = Math.max(baseTextWidth, width);
        owner.lastLineWidth = lastRowWidth;
    }

    private void measure() {
        final int inset = dp(8);
        final int spacing = dp(4);
        final int count = footer.hashtags.size();
        final float[] tagWidths = new float[count];
        tagLabels = new String[count];
        synchronized (measureLock) {
            if (measurePaint == null) {
                measurePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            }
            textSize = dp((float) Math.floor(SharedConfig.fontSize * 12f / 17f));
            measurePaint.setTextSize(textSize);
            final Paint.FontMetrics metrics = measurePaint.getFontMetrics();
            final float lineHeight = metrics.descent - metrics.ascent;
            pillHeight = (int) Math.floor(lineHeight) + dp(5);
            baseline = (pillHeight - lineHeight) / 2f - metrics.ascent;
            final float labelRoom = Math.max(1, contentWidth - inset * 2);
            for (int i = 0; i < count; i++) {
                tagLabels[i] = TextUtils.ellipsize(footer.hashtags.get(i), measurePaint, labelRoom, TextUtils.TruncateAt.END).toString();
                tagWidths[i] = pillWidth(measurePaint.measureText(tagLabels[i]), inset);
            }
            layout = SupportTrailingTagsRules.layout(tagWidths, expanded, contentWidth, spacing, label -> pillWidth(measurePaint.measureText(label), inset));
        }
        final int rows = Math.max(1, layout.rowCount);
        height = dp(7) + rows * pillHeight + (rows - 1) * spacing;
        width = 0;
        lastRowWidth = 0;
        for (SupportTrailingTagsRules.Pill item : layout.pills) {
            final int right = (int) Math.ceil(item.x + item.width);
            width = Math.max(width, right);
            if (item.row == rows - 1) {
                lastRowWidth = Math.max(lastRowWidth, right);
            }
        }
    }

    private float pillWidth(float labelWidth, int inset) {
        return Math.min(contentWidth, (float) Math.ceil(labelWidth) + inset * 2);
    }

    private void draw(Canvas canvas, float x, float top, int areaWidth, int linkColor, int textColor, int pressedPill, float alpha) {
        drawX = x;
        drawY = top;
        drawn = true;
        if (drawPaint == null) {
            drawPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
            fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        }
        final int multiplied = (int) (255 * alpha);
        fillPaint.setColor(ColorUtils.setAlphaComponent(textColor, (int) (multiplied * 0.12f)));
        canvas.drawRect(x, top + dp(2), x + areaWidth, top + dp(2) + Math.max(1, dp(0.5f)), fillPaint);
        drawPaint.setTextSize(textSize);
        drawPaint.setColor(ColorUtils.setAlphaComponent(linkColor, multiplied));
        final float radius = pillHeight / 2f;
        for (int i = 0, size = layout.pills.size(); i < size; i++) {
            final SupportTrailingTagsRules.Pill item = layout.pills.get(i);
            final float pillTop = top + dp(7) + item.row * (pillHeight + dp(4));
            pillRect.set(x + item.x, pillTop, x + item.x + item.width, pillTop + pillHeight);
            fillPaint.setColor(ColorUtils.setAlphaComponent(linkColor, (int) (multiplied * (i == pressedPill ? 0.24f : 0.12f))));
            canvas.drawRoundRect(pillRect, radius, radius, fillPaint);
            final String label = item.isToggle() ? item.label : tagLabels[item.index];
            canvas.drawText(label, pillRect.left + dp(8), pillTop + baseline, drawPaint);
        }
    }
}
