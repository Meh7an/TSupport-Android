package org.telegram.messenger.supportmode;

import java.text.BreakIterator;
import java.util.Objects;

public final class SupportTemplatesListEntry {

    public enum Status {
        ORIGINAL,
        EDITED,
        REMOVED
    }

    private static final String KEY_SEPARATOR = ", ";
    private static final char MIDDLE_DOT = 0x00B7;
    private static final String DETAIL_SEPARATOR = " " + MIDDLE_DOT + " ";
    private static final int DETAIL_CHARACTERS = 200;

    public final String id;
    public final SupportTemplatesQuestion template;
    public final SupportTemplatesQuestion original;
    public final Status status;

    public SupportTemplatesListEntry(
        String id,
        SupportTemplatesQuestion template,
        SupportTemplatesQuestion original,
        Status status
    ) {
        this.id = id;
        this.template = template;
        this.original = original;
        this.status = status;
    }

    public String title() {
        return template.question.isEmpty()
            ? String.join(KEY_SEPARATOR, template.originalKeys)
            : template.question;
    }

    public String detail() {
        final String value = prefix(template.value, DETAIL_CHARACTERS).replace('\n', ' ');
        if (template.originalKeys.isEmpty()) {
            return value;
        }
        return String.join(KEY_SEPARATOR, template.originalKeys) + DETAIL_SEPARATOR + value;
    }

    static String prefix(String text, int characters) {
        final BreakIterator iterator = BreakIterator.getCharacterInstance();
        iterator.setText(text);
        int end = 0;
        for (int i = 0; i < characters; i++) {
            final int next = iterator.next();
            if (next == BreakIterator.DONE) {
                return text;
            }
            end = next;
        }
        return text.substring(0, end);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportTemplatesListEntry)) {
            return false;
        }
        final SupportTemplatesListEntry entry = (SupportTemplatesListEntry) other;
        return id.equals(entry.id) && template.equals(entry.template)
            && Objects.equals(original, entry.original) && status == entry.status;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, template, original, status);
    }

    @Override
    public String toString() {
        return "SupportTemplatesListEntry(" + id + ", " + status + ", " + template + ")";
    }
}
