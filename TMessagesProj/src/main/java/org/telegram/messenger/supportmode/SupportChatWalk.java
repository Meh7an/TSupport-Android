package org.telegram.messenger.supportmode;

import java.util.List;

public final class SupportChatWalk {

    public static final long NO_TARGET = 0;
    public static final long NO_HOLE = SupportChatPeriod.NO_HOLE;

    public interface Targets {
        boolean isTarget(long dialogId);
    }

    public static final class Row {

        public final long dialogId;
        public final boolean pinned;
        public final long date;
        public final long holeDate;
        public final boolean named;

        public Row(long dialogId, boolean pinned, long date, long holeDate, boolean named) {
            this.dialogId = dialogId;
            this.pinned = pinned;
            this.date = date;
            this.holeDate = holeDate;
            this.named = named;
        }

        boolean isBelowHole() {
            return !pinned && holeDate != NO_HOLE && date < holeDate;
        }
    }

    private SupportChatWalk() {
    }

    public static boolean isTarget(
        long dialogId,
        long currentDialogId,
        boolean unread,
        boolean known,
        boolean forum
    ) {
        return dialogId != currentDialogId && unread && known && !forum;
    }

    public static long listTarget(
        List<Row> rows,
        long currentDialogId,
        boolean downward,
        Targets targets
    ) {
        final int position = indexOf(rows, currentDialogId);
        if (position < 0 || rows.get(position).isBelowHole()) {
            return NO_TARGET;
        }
        final int step = downward ? 1 : -1;
        for (int i = position + step; i >= 0 && i < rows.size(); i += step) {
            final Row row = rows.get(i);
            if (row.isBelowHole()) {
                return NO_TARGET;
            }
            if (targets.isTarget(row.dialogId)) {
                return row.dialogId;
            }
        }
        return NO_TARGET;
    }

    public static long folderTarget(
        List<Row> rows,
        Row current,
        boolean downward,
        Targets targets
    ) {
        if (current == null || !current.named && current.isBelowHole()) {
            return NO_TARGET;
        }
        final int position = indexOf(rows, current.dialogId);
        final int start;
        if (position >= 0) {
            start = downward ? position + 1 : position - 1;
        } else {
            final int insertion = insertionIndex(rows, current);
            start = downward ? insertion : insertion - 1;
        }
        final int step = downward ? 1 : -1;
        for (int i = start; i >= 0 && i < rows.size(); i += step) {
            final Row row = rows.get(i);
            if ((!row.isBelowHole() || row.named) && targets.isTarget(row.dialogId)) {
                return row.dialogId;
            }
        }
        return NO_TARGET;
    }

    public static long searchTarget(
        long[] results,
        long currentDialogId,
        boolean downward,
        Targets targets
    ) {
        int position = -1;
        for (int i = 0; i < results.length; i++) {
            if (results[i] == currentDialogId) {
                position = i;
                break;
            }
        }
        if (position < 0) {
            return NO_TARGET;
        }
        final int step = downward ? 1 : -1;
        for (int i = position + step; i >= 0 && i < results.length; i += step) {
            if (targets.isTarget(results[i])) {
                return results[i];
            }
        }
        return NO_TARGET;
    }

    private static int indexOf(List<Row> rows, long dialogId) {
        for (int i = 0, n = rows.size(); i < n; i++) {
            if (rows.get(i).dialogId == dialogId) {
                return i;
            }
        }
        return -1;
    }

    private static int insertionIndex(List<Row> rows, Row current) {
        int i = 0;
        final int n = rows.size();
        while (i < n && rows.get(i).pinned) {
            i++;
        }
        if (current.pinned) {
            return i;
        }
        while (i < n && rows.get(i).date >= current.date) {
            i++;
        }
        return i;
    }
}
