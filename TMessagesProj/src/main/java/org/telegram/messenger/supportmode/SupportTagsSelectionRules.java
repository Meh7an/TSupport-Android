package org.telegram.messenger.supportmode;

import java.util.List;

public final class SupportTagsSelectionRules {

    public static final float REGION_SLOP = 4f;
    public static final float PRESS_SLOP = 2f;
    public static final float VERTICAL_WEIGHT = 4f;

    public static final class Target {
        public final int start;
        public final int end;
        public final float left;
        public final float top;
        public final float right;
        public final float bottom;

        public Target(int start, int end, float left, float top, float right, float bottom) {
            this.start = start;
            this.end = end;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        public boolean overlaps(int from, int to) {
            return Math.max(from, start) < Math.min(to, end);
        }
    }

    public static final class Range {
        public final int start;
        public final int end;
        public final boolean movingStart;

        public Range(int start, int end, boolean movingStart) {
            this.start = start;
            this.end = end;
            this.movingStart = movingStart;
        }
    }

    public static final class Split {
        public final int bodyStart;
        public final int bodyEnd;
        public final int tagsStart;
        public final int tagsEnd;

        Split(int bodyStart, int bodyEnd, int tagsStart, int tagsEnd) {
            this.bodyStart = bodyStart;
            this.bodyEnd = bodyEnd;
            this.tagsStart = tagsStart;
            this.tagsEnd = tagsEnd;
        }
    }

    private SupportTagsSelectionRules() {
    }

    public static boolean isTagsOffset(int offset, int textEnd) {
        return offset > textEnd;
    }

    public static boolean inRegion(List<Target> targets, float y, float slop) {
        if (targets.isEmpty()) {
            return false;
        }
        float top = Float.MAX_VALUE;
        for (Target target : targets) {
            top = Math.min(top, target.top);
        }
        return y >= top - slop;
    }

    public static int pressOffset(List<Target> targets, float x, float y, float slop) {
        for (Target target : targets) {
            if (x >= target.left - slop && x <= target.right + slop && y >= target.top - slop && y <= target.bottom + slop) {
                return target.start + Math.min(1, Math.max(0, target.end - target.start - 1));
            }
        }
        return -1;
    }

    public static int nearestOffset(List<Target> targets, float x, float y, float verticalWeight) {
        Target nearest = null;
        float nearestDistance = Float.MAX_VALUE;
        for (Target target : targets) {
            final float dx = Math.max(0f, Math.max(target.left - x, x - target.right));
            final float dy = Math.max(0f, Math.max(target.top - y, y - target.bottom));
            final float distance = dx + dy * verticalWeight;
            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = target;
            }
        }
        if (nearest == null) {
            return -1;
        }
        return x < (nearest.left + nearest.right) / 2f ? nearest.start : nearest.end;
    }

    public static Range expanded(int start, int end, List<Target> targets) {
        int from = start;
        int to = end;
        for (Target target : targets) {
            if (target.overlaps(from, to)) {
                from = Math.min(from, target.start);
                to = Math.max(to, target.end);
            }
        }
        return new Range(from, to, false);
    }

    public static Range moved(int start, int end, boolean movingStart, int offset) {
        if (movingStart) {
            return offset > end ? new Range(end, offset, false) : new Range(offset, end, true);
        }
        return offset < start ? new Range(offset, start, true) : new Range(start, offset, false);
    }

    public static boolean movesInTags(int start, int end, boolean movingStart, int offset, int textEnd) {
        return isTagsOffset(offset, textEnd) || isTagsOffset(movingStart ? start : end, textEnd);
    }

    public static int handleTarget(List<Target> targets, int start, int end, int offset) {
        int first = -1;
        int last = -1;
        for (int i = 0, size = targets.size(); i < size; i++) {
            if (targets.get(i).overlaps(start, end)) {
                if (first < 0) {
                    first = i;
                }
                last = i;
            }
        }
        if (offset == end && last >= 0) {
            return last;
        }
        if (offset == start && first >= 0) {
            return first;
        }
        for (int i = 0, size = targets.size(); i < size; i++) {
            if (offset <= targets.get(i).end) {
                return i;
            }
        }
        return targets.size() - 1;
    }

    public static boolean leftEdge(Target target, int offset) {
        return offset <= target.start;
    }

    public static Split split(int start, int end, int textEnd, int blockEnd) {
        final int to = Math.min(end, blockEnd);
        final int bodyEnd = Math.max(start, Math.min(to, textEnd));
        final int tagsStart = Math.max(bodyEnd, Math.max(start, textEnd));
        return new Split(start, bodyEnd, tagsStart, Math.max(tagsStart, to));
    }
}
