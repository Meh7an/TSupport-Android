package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

public final class SupportSearchSelection {

    public static final class Row {
        public final long dialogId;
        public final int messageId;
        public final int position;

        public Row(long dialogId, int messageId, int position) {
            this.dialogId = dialogId;
            this.messageId = messageId;
            this.position = position;
        }

        public boolean is(Row other) {
            return other != null && dialogId == other.dialogId && messageId == other.messageId;
        }
    }

    private SupportSearchSelection() {
    }

    public static ArrayList<Row> walkRows(List<Row> rows, boolean oneRowPerChat) {
        final ArrayList<Row> result = new ArrayList<>(rows.size());
        final HashSet<Long> shown = new HashSet<>();
        for (int i = 0, n = rows.size(); i < n; i++) {
            final Row row = rows.get(i);
            if (!oneRowPerChat || shown.add(row.dialogId)) {
                result.add(row);
            }
        }
        return result;
    }

    public static Row step(List<Row> walk, Row selected, boolean downward) {
        final int position = selected == null ? -1 : indexOf(walk, selected);
        final int target;
        if (position >= 0) {
            target = downward ? position + 1 : position - 1;
        } else {
            target = downward ? 0 : walk.size() - 1;
        }
        return target >= 0 && target < walk.size() ? walk.get(target) : null;
    }

    public static Row follow(List<Row> walk, Row selected, long openDialogId) {
        if (openDialogId == 0) {
            return null;
        }
        if (selected != null && selected.dialogId == openDialogId) {
            return selected;
        }
        return firstOf(walk, openDialogId);
    }

    public static Row scrollRow(List<Row> walk, Row selected, long dialogId) {
        if (selected != null && selected.dialogId == dialogId) {
            for (int i = 0, n = walk.size(); i < n; i++) {
                if (walk.get(i).is(selected)) {
                    return walk.get(i);
                }
            }
        }
        return firstOf(walk, dialogId);
    }

    public static boolean highlighted(
        long rowDialogId,
        int rowMessageId,
        long openDialogId,
        Row selected,
        boolean oneRowPerChat
    ) {
        if (openDialogId == 0 || rowDialogId != openDialogId) {
            return false;
        }
        return selected == null || oneRowPerChat || rowMessageId == selected.messageId;
    }

    public static int scrollBy(int top, int bottom, int viewTop, int viewBottom, int margin) {
        final int above = top - margin - viewTop;
        if (above < 0) {
            return above;
        }
        final int below = bottom + margin - viewBottom;
        return below > 0 ? Math.min(below, above) : 0;
    }

    private static int indexOf(List<Row> walk, Row selected) {
        int sameChat = -1;
        for (int i = 0, n = walk.size(); i < n; i++) {
            final Row row = walk.get(i);
            if (row.is(selected)) {
                return i;
            }
            if (sameChat < 0 && row.dialogId == selected.dialogId) {
                sameChat = i;
            }
        }
        return sameChat;
    }

    private static Row firstOf(List<Row> walk, long dialogId) {
        for (int i = 0, n = walk.size(); i < n; i++) {
            if (walk.get(i).dialogId == dialogId) {
                return walk.get(i);
            }
        }
        return null;
    }
}
