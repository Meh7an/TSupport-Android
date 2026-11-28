package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.List;

public final class SupportTemplateContact {

    private static final String PREFIX = "contact:";
    private static final char LINE_FEED = '\n';
    private static final char SPACE = ' ';

    public final String comment;
    public final String phone;
    public final String firstName;
    public final String lastName;

    private SupportTemplateContact(
        String comment,
        String phone,
        String firstName,
        String lastName
    ) {
        this.comment = comment;
        this.phone = phone;
        this.firstName = firstName;
        this.lastName = lastName;
    }

    public static boolean isContact(String value) {
        return value.startsWith(PREFIX);
    }

    public static SupportTemplateContact parse(String value) {
        if (!isContact(value)) {
            return null;
        }
        final String units = value.substring(PREFIX.length());
        final int line = units.indexOf(LINE_FEED);
        final List<String> parts = spaceParts(line < 0 ? units : units.substring(0, line));
        if (parts.size() <= 1) {
            return null;
        }
        final StringBuilder lastName = new StringBuilder();
        for (int i = 2; i < parts.size(); i++) {
            if (lastName.length() > 0) {
                lastName.append(SPACE);
            }
            lastName.append(parts.get(i));
        }
        return new SupportTemplateContact(
            line < 0 ? "" : units.substring(line + 1),
            parts.get(0),
            parts.get(1),
            lastName.toString()
        );
    }

    public String textToSend(
        String composerText,
        SupportTextRange selection,
        SupportTextRange replacing
    ) {
        final SupportTextRange replaced = replacing != null ? replacing : selection;
        if (!replaced.fitsIn(composerText)) {
            return SupportTemplatesText.trimmed(composerText);
        }
        return SupportTemplatesText.trimmed(
            composerText.substring(0, replaced.start)
                + comment
                + composerText.substring(replaced.end())
        );
    }

    private static List<String> spaceParts(String text) {
        final List<String> parts = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= text.length(); i++) {
            if (i == text.length() || text.charAt(i) == SPACE) {
                if (i > start) {
                    parts.add(text.substring(start, i));
                }
                start = i + 1;
            }
        }
        return parts;
    }
}
