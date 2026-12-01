package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.List;

public final class SupportActiveChats {

    public interface Known {
        boolean isKnown(long dialogId);
    }

    public static final class Row {

        public final int index;
        public final long dialogId;

        Row(int index, long dialogId) {
            this.index = index;
            this.dialogId = dialogId;
        }
    }

    private SupportActiveChats() {
    }

    public static ArrayList<Row> rows(List<Long> dialogIds, Known known) {
        final ArrayList<Row> rows = new ArrayList<>();
        for (int i = dialogIds.size() - 1; i >= 0; i--) {
            final long dialogId = dialogIds.get(i);
            if (known.isKnown(dialogId)) {
                rows.add(new Row(i, dialogId));
            }
        }
        return rows;
    }
}
