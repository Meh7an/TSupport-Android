package org.telegram.messenger.supportmode;

import java.util.List;

public final class SupportTemplatesNoticeText {

    public interface Texts {
        String title(String name);

        String added();

        String modified();

        String removed();

        String question(String question);

        String keys(String keys);

        String answer(String answer);

        String oldFile(String name);
    }

    private static final String LINE = "\n";
    private static final String BLANK = "\n\n";
    private static final String KEY_SEPARATOR = ", ";

    private SupportTemplatesNoticeText() {
    }

    public static String build(Texts texts, String name, SupportTemplatesDelta delta) {
        final StringBuilder result = new StringBuilder(texts.title(name)).append(BLANK);
        if (!delta.added.isEmpty()) {
            result.append(texts.added()).append(BLANK);
            for (SupportTemplatesQuestion question : delta.added) {
                result.append(texts.question(question.question)).append(LINE)
                    .append(texts.keys(joinedKeys(question.originalKeys))).append(LINE)
                    .append(answer(texts, question)).append(BLANK);
            }
        }
        if (!delta.changed.isEmpty()) {
            result.append(texts.modified()).append(BLANK);
            for (SupportTemplatesQuestion question : delta.changed) {
                result.append(texts.question(question.question)).append(LINE)
                    .append(answer(texts, question)).append(BLANK);
            }
        }
        if (!delta.removed.isEmpty()) {
            result.append(texts.removed()).append(BLANK);
            for (SupportTemplatesQuestion question : delta.removed) {
                result.append(texts.question(question.question)).append(BLANK);
            }
        }
        return result.append(texts.oldFile(name)).toString();
    }

    private static String joinedKeys(List<String> keys) {
        final StringBuilder result = new StringBuilder();
        for (String key : keys) {
            if (result.length() > 0) {
                result.append(KEY_SEPARATOR);
            }
            result.append(key);
        }
        return result.toString();
    }

    private static String answer(Texts texts, SupportTemplatesQuestion question) {
        return texts.answer(SupportTemplatesText.trimmed(question.value));
    }
}
