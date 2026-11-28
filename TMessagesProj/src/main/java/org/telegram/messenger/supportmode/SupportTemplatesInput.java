package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.List;

public final class SupportTemplatesInput {

    public enum Action {
        NONE,
        OPEN,
        CLOSE,
        EXPAND,
        EXPAND_OR_OPEN
    }

    private SupportTemplatesInput() {
    }

    public static boolean hasUsableTemplates(SupportTemplates templates) {
        if (templates == null) {
            return false;
        }
        for (SupportTemplatesFile file : templates.files.values()) {
            for (SupportTemplatesQuestion question : file.questions.values()) {
                if (!SupportTemplateContact.isContact(question.value)) {
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isAvailable(
        boolean plainChat,
        boolean usableTemplates,
        boolean richDraft
    ) {
        return plainChat && usableTemplates && !richDraft;
    }

    public static boolean showsButton(boolean available, boolean emojiPanel) {
        return available && !emojiPanel;
    }

    public static Action tabAction(boolean available, boolean autocomplete) {
        if (!available) {
            return Action.NONE;
        }
        return autocomplete ? Action.OPEN : Action.EXPAND;
    }

    public static Action buttonAction(boolean panelOpen, boolean autocomplete) {
        if (panelOpen) {
            return Action.CLOSE;
        }
        return autocomplete ? Action.OPEN : Action.EXPAND_OR_OPEN;
    }

    public static List<SupportTemplatesQuestion> panelRows(
        List<SupportTemplatesQuestion> results
    ) {
        final List<SupportTemplatesQuestion> rows = new ArrayList<>(results.size());
        for (SupportTemplatesQuestion question : results) {
            if (!SupportTemplateContact.isContact(question.value)) {
                rows.add(question);
            }
        }
        return rows;
    }

    public static SupportTemplates.Expansion expansion(
        SupportTemplates templates,
        String text,
        int selectionStart,
        int selectionEnd
    ) {
        final int start = Math.min(selectionStart, selectionEnd);
        final int end = Math.max(selectionStart, selectionEnd);
        if (templates == null || start < 0) {
            return null;
        }
        final SupportTemplates.Expansion expansion = templates.expansion(
            text,
            new SupportTextRange(start, end - start)
        );
        return fits(expansion, text) ? expansion : null;
    }

    public static boolean fits(SupportTemplates.Expansion expansion, String text) {
        return expansion != null && expansion.range.fitsIn(text);
    }

    public static boolean inserts(SupportTemplates.Expansion expansion) {
        return !SupportTemplateContact.isContact(expansion.value);
    }

    public static boolean isRightToLeft(String text) {
        int index = 0;
        while (index < text.length()) {
            final int point = text.codePointAt(index);
            if (isRightToLeftPoint(point)) {
                return true;
            }
            if (Character.isAlphabetic(point)) {
                return false;
            }
            index += Character.charCount(point);
        }
        return false;
    }

    private static boolean isRightToLeftPoint(int point) {
        return point >= 0x0590 && point <= 0x08FF
            || point >= 0xFB1D && point <= 0xFDFF
            || point >= 0xFE70 && point <= 0xFEFF;
    }
}
