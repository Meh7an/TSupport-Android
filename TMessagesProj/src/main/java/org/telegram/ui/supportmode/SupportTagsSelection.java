package org.telegram.ui.supportmode;

import static org.telegram.messenger.AndroidUtilities.dp;

import android.graphics.Canvas;
import android.graphics.Rect;
import android.text.SpannableStringBuilder;

import org.telegram.messenger.supportmode.SupportTagsSelectionRules;
import org.telegram.ui.Cells.ChatMessageCell;
import org.telegram.ui.Cells.TextSelectionHelper;

import java.util.ArrayList;
import java.util.List;

public final class SupportTagsSelection {

    public static final int NOT_TAGS = Integer.MIN_VALUE;

    private static final List<SupportTagsSelectionRules.Target> targets = new ArrayList<>();
    private static final Rect bounds = new Rect();

    private SupportTagsSelection() {
    }

    private static SupportTagsRow row(ChatMessageCell cell) {
        if (cell == null || cell.getMessageObject() == null) {
            return null;
        }
        final SupportTagsRow row = cell.hasCaptionLayout() ? cell.getCaptionLayout().supportTagsRow : cell.getMessageObject().supportTagsRow;
        return SupportTagsRow.replacesText(row) ? null : row;
    }

    private static List<SupportTagsSelectionRules.Target> targets(ChatMessageCell cell) {
        final SupportTagsRow row = row(cell);
        if (row == null) {
            targets.clear();
        } else {
            row.targets(targets);
        }
        return targets;
    }

    public static void extendArea(Rect area, ChatMessageCell cell) {
        for (SupportTagsSelectionRules.Target target : targets(cell)) {
            area.union((int) target.left, (int) target.top, (int) Math.ceil(target.right), (int) Math.ceil(target.bottom));
        }
    }

    public static int offsetAt(ChatMessageCell cell, int x, int y, boolean press) {
        final List<SupportTagsSelectionRules.Target> list = targets(cell);
        if (!SupportTagsSelectionRules.inRegion(list, y, dp(SupportTagsSelectionRules.REGION_SLOP))) {
            return NOT_TAGS;
        }
        if (press) {
            return SupportTagsSelectionRules.pressOffset(list, x, y, dp(SupportTagsSelectionRules.PRESS_SLOP));
        }
        return SupportTagsSelectionRules.nearestOffset(list, x, y, SupportTagsSelectionRules.VERTICAL_WEIGHT);
    }

    public static boolean isTagsOffset(ChatMessageCell cell, int offset) {
        final SupportTagsRow row = row(cell);
        return row != null && SupportTagsSelectionRules.isTagsOffset(offset, row.footer.textEnd) && !targets(cell).isEmpty();
    }

    public static int bodyEnd(ChatMessageCell cell) {
        return row(cell).footer.textEnd;
    }

    public static boolean movesInTags(ChatMessageCell cell, int start, int end, boolean movingStart, int offset) {
        final SupportTagsRow row = row(cell);
        return row != null && !targets(cell).isEmpty() && SupportTagsSelectionRules.movesInTags(start, end, movingStart, offset, row.footer.textEnd);
    }

    public static Rect handleBounds(ChatMessageCell cell, int start, int end, int offset) {
        final SupportTagsSelectionRules.Target target = handleTarget(cell, start, end, offset);
        if (target == null) {
            return null;
        }
        bounds.set((int) target.left, (int) target.top, (int) Math.ceil(target.right), (int) Math.ceil(target.bottom));
        return bounds;
    }

    public static boolean coord(ChatMessageCell cell, int start, int end, int offset, int textX, int textY, int[] out) {
        if (!isTagsOffset(cell, offset)) {
            return false;
        }
        final SupportTagsSelectionRules.Target target = handleTarget(cell, start, end, offset);
        if (target == null) {
            return false;
        }
        out[0] = (int) (SupportTagsSelectionRules.leftEdge(target, offset) ? target.left : target.right) - textX;
        out[1] = (int) target.bottom - textY;
        return true;
    }

    public static SupportTagsSelectionRules.Range expanded(ChatMessageCell cell, int start, int end) {
        final List<SupportTagsSelectionRules.Target> list = targets(cell);
        if (list.isEmpty() || start < 0 || end < start) {
            return null;
        }
        return SupportTagsSelectionRules.expanded(start, end, list);
    }

    public static CharSequence selectedText(ChatMessageCell cell, CharSequence text, int start, int end) {
        final SupportTagsRow row = row(cell);
        if (row == null || text == null || start < 0 || !SupportTagsSelectionRules.isTagsOffset(end, row.footer.textEnd)) {
            return null;
        }
        final SupportTagsSelectionRules.Split split = SupportTagsSelectionRules.split(start, Math.min(end, text.length()), row.footer.textEnd, row.footer.blockEnd);
        final String tags = text.subSequence(split.tagsStart, split.tagsEnd).toString();
        if (split.bodyStart == split.bodyEnd) {
            return tags;
        }
        return new SpannableStringBuilder(text.subSequence(split.bodyStart, split.bodyEnd)).append(tags);
    }

    public static void draw(ChatMessageCell cell, SupportTagsRow row, Canvas canvas, int color, float alpha) {
        if (row == null || cell.getDelegate() == null) {
            return;
        }
        final TextSelectionHelper.ChatListTextSelectionHelper helper = cell.getDelegate().getTextSelectionHelper();
        if (helper == null || !helper.isSelected(cell.getMessageObject())) {
            return;
        }
        final int type = helper.getTextSelectionType(cell);
        if (type != TextSelectionHelper.ChatListTextSelectionHelper.TYPE_MESSAGE && type != TextSelectionHelper.ChatListTextSelectionHelper.TYPE_CAPTION) {
            return;
        }
        row.drawSelection(canvas, helper.selectionStart, helper.selectionEnd, color, alpha);
    }

    private static SupportTagsSelectionRules.Target handleTarget(ChatMessageCell cell, int start, int end, int offset) {
        final List<SupportTagsSelectionRules.Target> list = targets(cell);
        if (list.isEmpty()) {
            return null;
        }
        return list.get(SupportTagsSelectionRules.handleTarget(list, start, end, offset));
    }
}
