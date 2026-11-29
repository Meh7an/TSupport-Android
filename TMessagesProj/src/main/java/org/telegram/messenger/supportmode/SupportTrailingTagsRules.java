package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class SupportTrailingTagsRules {

    public static final int MIN_HASHTAGS = 3;
    public static final int TOGGLE = -1;
    public static final String FEWER_LABEL = new String(Character.toChars(0x2212));

    public enum Kind {
        HASHTAG,
        BLOCK_QUOTE,
        PRE,
        CODE
    }

    public static final class Entity {
        public final int start;
        public final int end;
        public final Kind kind;

        public Entity(int start, int end, Kind kind) {
            this.start = start;
            this.end = end;
            this.kind = kind;
        }
    }

    public static final class Block {
        public final int start;
        public final int end;

        Block(int start, int end) {
            this.start = start;
            this.end = end;
        }
    }

    public static final class Footer {
        public final int textEnd;
        public final int blockStart;
        public final int blockEnd;
        public final List<String> hashtags;
        public final int[] hashtagStarts;
        public final String copyText;
        public final String selectionText;

        Footer(int textEnd, int blockStart, int blockEnd, List<String> hashtags, int[] hashtagStarts, String text) {
            this.textEnd = textEnd;
            this.blockStart = blockStart;
            this.blockEnd = blockEnd;
            this.hashtags = hashtags;
            this.hashtagStarts = hashtagStarts;
            this.copyText = text.substring(blockStart, blockEnd);
            this.selectionText = text.substring(textEnd, blockEnd);
        }

        public int selectionStart(int index) {
            return hashtagStarts[index] - textEnd;
        }
    }

    public interface PillWidth {
        float of(String label);
    }

    public static final class Pill {
        public final int index;
        public final String label;
        public final int row;
        public final float x;
        public final float width;

        Pill(int index, String label, int row, float x, float width) {
            this.index = index;
            this.label = label;
            this.row = row;
            this.x = x;
            this.width = width;
        }

        public boolean isToggle() {
            return index == TOGGLE;
        }
    }

    public static final class Layout {
        public final List<Pill> pills;
        public final int rowCount;
        public final int hiddenCount;

        Layout(List<Pill> pills, int rowCount, int hiddenCount) {
            this.pills = pills;
            this.rowCount = rowCount;
            this.hiddenCount = hiddenCount;
        }
    }

    private SupportTrailingTagsRules() {
    }

    public static Block blockRange(String text, List<Entity> entities) {
        final int length = text.length();
        int blockStart = length;
        int blockEnd = length;
        int hashtagCount = 0;
        int lineEnd = length;
        while (lineEnd > 0) {
            final int lineStart = lineStart(text, lineEnd - 1);
            final int lineStop = lineStop(text, lineEnd - 1);
            final int filledLength = filledLength(text, lineStart, lineStop);
            lineEnd = lineStart;
            if (filledLength == 0) {
                if (hashtagCount != 0) {
                    break;
                }
                blockEnd = lineStart;
                continue;
            }
            int lineHashtags = 0;
            int hashtagLength = 0;
            for (Entity entity : entities) {
                if (entity.kind == Kind.HASHTAG && entity.start >= lineStart && entity.end <= lineStop) {
                    lineHashtags++;
                    hashtagLength += entity.end - entity.start;
                }
            }
            if (lineHashtags == 0 || hashtagLength * 2 < filledLength) {
                break;
            }
            hashtagCount += lineHashtags;
            blockStart = lineStart;
        }
        while (blockEnd > blockStart && SupportNoteRules.isWhitespace(text.charAt(blockEnd - 1))) {
            blockEnd--;
        }
        if (hashtagCount < MIN_HASHTAGS || blockStart >= blockEnd) {
            return null;
        }
        for (Entity entity : entities) {
            if (entity.kind != Kind.HASHTAG && entity.start < blockEnd && blockStart < entity.end && entity.start < entity.end) {
                return null;
            }
        }
        return new Block(blockStart, blockEnd);
    }

    public static Footer footer(String text, List<Entity> entities, boolean isCaption) {
        final Block block = blockRange(text, entities);
        if (block == null) {
            return null;
        }
        int textEnd = block.start;
        while (textEnd > 0 && SupportNoteRules.isWhitespace(text.charAt(textEnd - 1))) {
            textEnd--;
        }
        if (textEnd == 0 && !isCaption) {
            return null;
        }
        final List<String> hashtags = new ArrayList<>();
        final List<Integer> starts = new ArrayList<>();
        for (Entity entity : entities) {
            if (entity.kind == Kind.HASHTAG && entity.start >= block.start && entity.end <= text.length()) {
                hashtags.add(text.substring(entity.start, entity.end));
                starts.add(entity.start);
            }
        }
        final int[] hashtagStarts = new int[starts.size()];
        for (int i = 0; i < hashtagStarts.length; i++) {
            hashtagStarts[i] = starts.get(i);
        }
        return new Footer(textEnd, block.start, block.end, Collections.unmodifiableList(hashtags), hashtagStarts, text);
    }

    public static Set<Integer> expandedPositions(
        List<Integer> taggedPositions,
        Integer unreadDividerPosition,
        boolean collapsesMiddle,
        boolean reachesStart,
        boolean reachesEnd
    ) {
        final Set<Integer> result = new TreeSet<>();
        if (!collapsesMiddle) {
            result.addAll(taggedPositions);
            return result;
        }
        if (taggedPositions.isEmpty()) {
            return result;
        }
        if (reachesStart) {
            result.add(taggedPositions.get(0));
        }
        if (unreadDividerPosition != null) {
            for (Integer position : taggedPositions) {
                if (position > unreadDividerPosition) {
                    result.add(position);
                    break;
                }
            }
        }
        if (reachesEnd) {
            result.add(taggedPositions.get(taggedPositions.size() - 1));
        }
        return result;
    }

    public static String moreLabel(int hiddenCount) {
        return "+" + hiddenCount;
    }

    public static Layout layout(float[] tagWidths, boolean expanded, float contentWidth, float spacing, PillWidth toggleWidth) {
        final int count = tagWidths.length;
        int visibleCount = count;
        String toggleLabel = null;
        if (!expanded) {
            float x = 0;
            int fitting = 0;
            for (int i = 0; i < count; i++) {
                final float reserved = i == count - 1 ? 0 : spacing + toggleWidth.of(moreLabel(count - i - 1));
                if (x + tagWidths[i] + reserved > contentWidth && fitting != 0) {
                    break;
                }
                x += tagWidths[i] + spacing;
                fitting++;
            }
            visibleCount = fitting;
            if (visibleCount < count) {
                toggleLabel = moreLabel(count - visibleCount);
            }
        } else {
            float x = 0;
            int rowCount = 1;
            for (float width : tagWidths) {
                if (x != 0 && x + width > contentWidth) {
                    x = 0;
                    rowCount++;
                }
                x += width + spacing;
            }
            if (rowCount > 1) {
                toggleLabel = FEWER_LABEL;
            }
        }
        final List<Pill> pills = new ArrayList<>();
        float x = 0;
        int row = 0;
        for (int i = 0; i <= visibleCount; i++) {
            final boolean toggle = i == visibleCount;
            if (toggle && toggleLabel == null) {
                break;
            }
            final float width = toggle ? toggleWidth.of(toggleLabel) : tagWidths[i];
            if (x != 0 && x + width > contentWidth) {
                x = 0;
                row++;
            }
            pills.add(new Pill(toggle ? TOGGLE : i, toggle ? toggleLabel : null, row, x, width));
            x += width + spacing;
        }
        final int rowCount = pills.isEmpty() ? 0 : row + 1;
        return new Layout(Collections.unmodifiableList(pills), rowCount, count - visibleCount);
    }

    private static boolean isLineTerminator(char unit) {
        return unit == '\n' || unit == '\r' || unit == 0x85 || unit == 0x2028 || unit == 0x2029;
    }

    private static int terminatorOwner(String text, int index) {
        if (text.charAt(index) == '\n' && index > 0 && text.charAt(index - 1) == '\r') {
            return index - 1;
        }
        return index;
    }

    private static int lineStart(String text, int index) {
        for (int i = terminatorOwner(text, index) - 1; i >= 0; i--) {
            if (isLineTerminator(text.charAt(i))) {
                return i + 1;
            }
        }
        return 0;
    }

    private static int lineStop(String text, int index) {
        final int length = text.length();
        for (int i = terminatorOwner(text, index); i < length; i++) {
            final char unit = text.charAt(i);
            if (isLineTerminator(unit)) {
                if (unit == '\r' && i + 1 < length && text.charAt(i + 1) == '\n') {
                    return i + 2;
                }
                return i + 1;
            }
        }
        return length;
    }

    private static int filledLength(String text, int start, int end) {
        int filled = 0;
        for (int i = start; i < end; i++) {
            if (!SupportNoteRules.isWhitespace(text.charAt(i))) {
                filled++;
            }
        }
        return filled;
    }
}
