package org.telegram.messenger.supportmode;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

public final class SupportOwnTemplate {

    private static final Random RANDOM = new SecureRandom();

    public final String id;
    public final String question;
    public final List<String> keys;
    public final String value;

    public SupportOwnTemplate(String id, String question, List<String> keys, String value) {
        this.id = id;
        this.question = question;
        this.keys = Collections.unmodifiableList(new ArrayList<>(keys));
        this.value = value;
    }

    public static SupportOwnTemplate created(String question, List<String> keys, String value) {
        return new SupportOwnTemplate(newId(RANDOM), question, keys, value);
    }

    static String newId(Random random) {
        long id = 0;
        while (id == 0) {
            id = random.nextLong();
        }
        return String.format(Locale.ROOT, "%016x", id);
    }

    public SupportTemplatesQuestion asQuestion() {
        return SupportTemplatesEdits.question(question, keys, value);
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportOwnTemplate)) {
            return false;
        }
        final SupportOwnTemplate template = (SupportOwnTemplate) other;
        return id.equals(template.id) && question.equals(template.question)
            && keys.equals(template.keys) && value.equals(template.value);
    }

    @Override
    public int hashCode() {
        int result = id.hashCode();
        result = 31 * result + question.hashCode();
        result = 31 * result + keys.hashCode();
        return 31 * result + value.hashCode();
    }

    @Override
    public String toString() {
        return "SupportOwnTemplate(" + id + ", " + question + ", " + keys + ", " + value + ")";
    }
}
