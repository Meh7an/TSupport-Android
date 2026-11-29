package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class SupportTemplatesFile {

    private static final String NAME_PREFIX = "tl_";
    private static final String NAME_SUFFIX = ".txt";
    private static final char LINE_FEED = '\n';

    public final String url;
    public final Map<String, SupportTemplatesQuestion> questions;

    public SupportTemplatesFile(String url, Map<String, SupportTemplatesQuestion> questions) {
        this.url = url;
        this.questions = Collections.unmodifiableMap(new TreeMap<>(questions));
    }

    public boolean isEmpty() {
        return url.isEmpty() && questions.isEmpty();
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportTemplatesFile)) {
            return false;
        }
        final SupportTemplatesFile file = (SupportTemplatesFile) other;
        return url.equals(file.url) && questions.equals(file.questions);
    }

    @Override
    public int hashCode() {
        return 31 * url.hashCode() + questions.hashCode();
    }

    @Override
    public String toString() {
        return "SupportTemplatesFile(" + url + ", " + questions.values() + ")";
    }

    public static boolean isFileName(String name) {
        final String lowercased = SupportTemplatesText.lowercased(name);
        return lowercased.startsWith(NAME_PREFIX) && lowercased.endsWith(NAME_SUFFIX);
    }

    public static String normalizedName(String name) {
        String result = SupportTemplatesText.trimmed(name);
        if (!SupportTemplatesText.lowercased(result).startsWith(NAME_PREFIX)) {
            result = NAME_PREFIX + result;
        }
        if (!SupportTemplatesText.lowercased(result).endsWith(NAME_SUFFIX)) {
            result = result + NAME_SUFFIX;
        }
        return result;
    }

    public static boolean isValidName(String name) {
        return isFileName(name)
            && name.indexOf('/') < 0
            && !SupportTemplatesText.lowercased(name).equals(NAME_PREFIX + NAME_SUFFIX);
    }

    public static SupportTemplatesFile parse(byte[] data) {
        final Parser parser = new Parser();
        SupportTemplatesReader.read(data, parser);
        parser.emit();
        return new SupportTemplatesFile(parser.url, parser.questions);
    }

    private static final class Parser implements SupportTemplatesReader.Lines {
        private final Map<String, SupportTemplatesQuestion> questions = new TreeMap<>();
        private String url = "";
        private String question = "";
        private final List<String> originalKeys = new ArrayList<>();
        private final List<String> normalizedKeys = new ArrayList<>();
        private final StringBuilder value = new StringBuilder();

        @Override
        public void stateChange(SupportTemplatesReader.State previous) {
            if (previous == SupportTemplatesReader.State.VALUE) {
                emit();
            }
        }

        @Override
        public void line(SupportTemplatesReader.State state, String text, boolean isStateChange) {
            if (isStateChange) {
                return;
            }
            switch (state) {
                case KEYS:
                    addKey(text);
                    break;
                case VALUE:
                    if (value.length() > 0) {
                        value.append(LINE_FEED);
                    }
                    value.append(text);
                    break;
                case QUESTION:
                    if (question.isEmpty()) {
                        question = text;
                    }
                    break;
                case URL:
                    if (url.isEmpty()) {
                        url = text;
                    }
                    break;
                default:
                    break;
            }
        }

        private void addKey(String text) {
            if (text.isEmpty()) {
                return;
            }
            originalKeys.add(text);
            final String normalized = SupportTemplatesText.normalizedKey(text);
            if (!normalized.isEmpty()) {
                normalizedKeys.add(normalized);
            }
        }

        void emit() {
            int end = value.length();
            while (end > 0 && value.charAt(end - 1) == LINE_FEED) {
                end--;
            }
            final String normalized = SupportTemplatesText.normalizedQuestion(question);
            if (!normalized.isEmpty() && !questions.containsKey(normalized)) {
                questions.put(normalized, new SupportTemplatesQuestion(
                    question,
                    originalKeys,
                    normalizedKeys,
                    value.substring(0, end)
                ));
            }
            question = "";
            originalKeys.clear();
            normalizedKeys.clear();
            value.setLength(0);
        }
    }
}
