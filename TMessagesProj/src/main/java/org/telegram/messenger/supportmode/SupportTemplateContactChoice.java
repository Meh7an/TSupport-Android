package org.telegram.messenger.supportmode;

public final class SupportTemplateContactChoice {

    public enum Result {
        MALFORMED,
        EDITING,
        CONFIRM
    }

    public final Result result;
    public final SupportTemplateContact contact;
    public final String text;

    private SupportTemplateContactChoice(
        Result result,
        SupportTemplateContact contact,
        String text
    ) {
        this.result = result;
        this.contact = contact;
        this.text = text;
    }

    public static SupportTemplateContactChoice of(
        String value,
        boolean editing,
        String composerText,
        SupportTextRange selection,
        SupportTextRange replacing
    ) {
        final SupportTemplateContact contact = SupportTemplateContact.parse(value);
        if (contact == null) {
            return new SupportTemplateContactChoice(Result.MALFORMED, null, "");
        }
        if (editing) {
            return new SupportTemplateContactChoice(Result.EDITING, contact, "");
        }
        return new SupportTemplateContactChoice(
            Result.CONFIRM,
            contact,
            contact.textToSend(composerText, selection, replacing)
        );
    }

    public static SupportTextRange selection(int selectionStart, int selectionEnd) {
        final int start = Math.min(selectionStart, selectionEnd);
        return new SupportTextRange(start, Math.max(selectionStart, selectionEnd) - start);
    }

    public static int paidMessageCount(int textLength, int maxLength) {
        final int textMessages = maxLength > 0 ? (textLength + maxLength - 1) / maxLength : 0;
        return textMessages + 1;
    }
}
