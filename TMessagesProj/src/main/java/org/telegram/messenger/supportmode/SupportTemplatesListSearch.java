package org.telegram.messenger.supportmode;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

public final class SupportTemplatesListSearch {

    private static final char LINE_FEED = '\n';

    private final List<SupportTemplatesListEntry> entries;
    private final List<String> texts = new ArrayList<>();

    public SupportTemplatesListSearch(List<SupportTemplatesListEntry> entries) {
        this.entries = new ArrayList<>(entries);
        for (SupportTemplatesListEntry entry : entries) {
            texts.add(folded(entry.template.question + LINE_FEED
                + String.join(String.valueOf(LINE_FEED), entry.template.originalKeys)
                + LINE_FEED + entry.template.value));
        }
    }

    public static List<String> words(String query) {
        final String text = folded(query);
        final List<String> result = new ArrayList<>();
        int start = -1;
        for (int i = 0; i <= text.length(); i++) {
            final boolean isSpace = i == text.length()
                || SupportTemplatesText.isSpaceUnit(text.charAt(i));
            if (isSpace && start >= 0) {
                result.add(text.substring(start, i));
                start = -1;
            } else if (!isSpace && start < 0) {
                start = i;
            }
        }
        return result;
    }

    public List<SupportTemplatesListEntry> matches(String query) {
        final List<String> words = words(query);
        if (words.isEmpty()) {
            return new ArrayList<>(entries);
        }
        final List<SupportTemplatesListEntry> result = new ArrayList<>();
        for (int i = 0; i < entries.size(); i++) {
            if (containsAll(texts.get(i), words)) {
                result.add(entries.get(i));
            }
        }
        return result;
    }

    static String folded(String text) {
        final String decomposed = Normalizer.normalize(
            SupportTemplatesText.lowercased(text), Normalizer.Form.NFD
        );
        return SupportTemplatesText.removingAccents(decomposed);
    }

    private static boolean containsAll(String text, List<String> words) {
        for (String word : words) {
            if (!text.contains(word)) {
                return false;
            }
        }
        return true;
    }
}
