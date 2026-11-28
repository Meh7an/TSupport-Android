package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SupportTemplatesQuestion {

    public final String question;
    public final List<String> originalKeys;
    public final List<String> normalizedKeys;
    public final String value;

    public SupportTemplatesQuestion(
        String question,
        List<String> originalKeys,
        List<String> normalizedKeys,
        String value
    ) {
        this.question = question;
        this.originalKeys = Collections.unmodifiableList(new ArrayList<>(originalKeys));
        this.normalizedKeys = Collections.unmodifiableList(new ArrayList<>(normalizedKeys));
        this.value = value;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportTemplatesQuestion)) {
            return false;
        }
        final SupportTemplatesQuestion entry = (SupportTemplatesQuestion) other;
        return question.equals(entry.question)
            && originalKeys.equals(entry.originalKeys)
            && normalizedKeys.equals(entry.normalizedKeys)
            && value.equals(entry.value);
    }

    @Override
    public int hashCode() {
        int result = question.hashCode();
        result = 31 * result + originalKeys.hashCode();
        result = 31 * result + normalizedKeys.hashCode();
        return 31 * result + value.hashCode();
    }

    @Override
    public String toString() {
        return "SupportTemplatesQuestion(" + question + ", " + originalKeys + ", " + value + ")";
    }
}
