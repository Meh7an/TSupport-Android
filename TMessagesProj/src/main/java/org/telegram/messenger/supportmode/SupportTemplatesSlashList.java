package org.telegram.messenger.supportmode;

import java.util.Collections;
import java.util.List;

public final class SupportTemplatesSlashList {

    public enum Panel {
        CLOSED,
        SEARCH,
        SLASH
    }

    public enum Action {
        NONE,
        OPEN,
        UPDATE,
        CLOSE
    }

    private static final char RETURN = '\n';
    private static final SupportTemplatesSlashList NONE =
        new SupportTemplatesSlashList(Action.NONE, null, Collections.emptyList());
    private static final SupportTemplatesSlashList CLOSE =
        new SupportTemplatesSlashList(Action.CLOSE, null, Collections.emptyList());

    public final Action action;
    public final SupportTextRange range;
    public final List<SupportTemplatesQuestion> rows;

    private SupportTemplatesSlashList(
        Action action,
        SupportTextRange range,
        List<SupportTemplatesQuestion> rows
    ) {
        this.action = action;
        this.range = range;
        this.rows = rows;
    }

    public static SupportTemplatesSlashList evaluate(
        SupportTemplates templates,
        boolean available,
        String text,
        int selectionStart,
        int selectionEnd,
        Panel panel
    ) {
        final SupportTemplatesSlashQuery slash = available && templates != null
            && selectionStart == selectionEnd
            ? SupportTemplatesSlashQuery.find(text, selectionStart)
            : null;
        final List<SupportTemplatesQuestion> rows = slash != null
            ? templates.slashMatches(slash.query)
            : Collections.emptyList();
        if (slash == null || rows.isEmpty()) {
            return panel == Panel.SLASH ? CLOSE : NONE;
        }
        switch (panel) {
            case SLASH:
                return new SupportTemplatesSlashList(Action.UPDATE, slash.range, rows);
            case SEARCH:
                return NONE;
            default:
                return new SupportTemplatesSlashList(Action.OPEN, slash.range, rows);
        }
    }

    public static boolean canMove(int selected, int count, int delta) {
        final int index = selected + delta;
        return index >= 0 && index < count;
    }

    public static int returnPosition(
        CharSequence text,
        int start,
        int before,
        int count,
        SupportTextRange range
    ) {
        if (range == null || count != before + 1 || start < range.start) {
            return -1;
        }
        final int position = start + count - 1;
        final boolean atEnd = position == range.end()
            && position < text.length()
            && text.charAt(position) == RETURN;
        return atEnd ? position : -1;
    }
}
