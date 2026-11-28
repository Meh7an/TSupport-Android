package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

public final class SupportTemplates {

    public static final int QUERY_LIMIT = 10;
    public static final int SLASH_LIMIT = 100;

    private static final int WEIGHT_STEP = 1000;
    private static final int KEY_WEIGHT = WEIGHT_STEP * WEIGHT_STEP;
    private static final int QUESTION_WEIGHT = WEIGHT_STEP;
    private static final int VALUE_WEIGHT = 1;

    public static final class KeyMatch {
        public final SupportTemplatesQuestion question;
        public final String key;

        KeyMatch(SupportTemplatesQuestion question, String key) {
            this.question = question;
            this.key = key;
        }
    }

    public static final class Expansion {
        public final SupportTextRange range;
        public final String value;

        public Expansion(SupportTextRange range, String value) {
            this.range = range;
            this.value = value;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof Expansion)) {
                return false;
            }
            final Expansion expansion = (Expansion) other;
            return range.equals(expansion.range) && value.equals(expansion.value);
        }

        @Override
        public int hashCode() {
            return 31 * range.hashCode() + value.hashCode();
        }

        @Override
        public String toString() {
            return "Expansion(" + range + ", " + value + ")";
        }
    }

    private static final class Entry {
        final String file;
        final String normalized;
        final SupportTemplatesQuestion question;
        final List<Term> terms = new ArrayList<>();

        Entry(String file, String normalized, SupportTemplatesQuestion question) {
            this.file = file;
            this.normalized = normalized;
            this.question = question;
        }
    }

    private static final class Term {
        final String word;
        final int weight;

        Term(String word, int weight) {
            this.word = word;
            this.weight = weight;
        }
    }

    private static final class Scored {
        final Entry entry;
        final long weight;

        Scored(Entry entry, long weight) {
            this.entry = entry;
            this.weight = weight;
        }
    }

    private static final class SlashMatch {
        final SupportTemplatesQuestion question;
        final int keyLength;
        final int order;

        SlashMatch(SupportTemplatesQuestion question, int keyLength, int order) {
            this.question = question;
            this.keyLength = keyLength;
            this.order = order;
        }
    }

    private static final Comparator<Term> TERM_ORDER = (lhs, rhs) -> {
        final int byWord = lhs.word.compareTo(rhs.word);
        return byWord != 0 ? byWord : Integer.compare(lhs.weight, rhs.weight);
    };

    private static final Comparator<Scored> RESULT_ORDER = (lhs, rhs) -> {
        if (lhs.weight != rhs.weight) {
            return Long.compare(rhs.weight, lhs.weight);
        }
        final int byFile = rhs.entry.file.compareTo(lhs.entry.file);
        return byFile != 0 ? byFile : lhs.entry.normalized.compareTo(rhs.entry.normalized);
    };

    private static final Comparator<SlashMatch> SLASH_ORDER = (lhs, rhs) -> {
        if (lhs.keyLength != rhs.keyLength) {
            return Integer.compare(lhs.keyLength, rhs.keyLength);
        }
        return Integer.compare(lhs.order, rhs.order);
    };

    public final Map<String, SupportTemplatesFile> files;
    public final int maxKeyLength;

    private final List<Entry> entries = new ArrayList<>();
    private final Map<Character, List<Entry>> first = new HashMap<>();

    public SupportTemplates(Map<String, SupportTemplatesFile> files) {
        this.files = Collections.unmodifiableMap(new TreeMap<>(files));
        for (Map.Entry<String, SupportTemplatesFile> file : this.files.entrySet()) {
            for (Map.Entry<String, SupportTemplatesQuestion> question
                : file.getValue().questions.entrySet()) {
                entries.add(new Entry(file.getKey(), question.getKey(), question.getValue()));
            }
        }
        int longestKey = 0;
        for (Entry entry : entries) {
            final TreeSet<Term> terms = new TreeSet<>(TERM_ORDER);
            for (String key : entry.question.normalizedKeys) {
                longestKey = Math.max(longestKey, key.length());
                push(entry, terms, key, KEY_WEIGHT);
            }
            push(entry, terms, entry.question.question, QUESTION_WEIGHT);
            push(entry, terms, entry.question.value, VALUE_WEIGHT);
            entry.terms.addAll(terms);
        }
        maxKeyLength = longestKey;
    }

    private void push(Entry entry, TreeSet<Term> terms, String text, int weight) {
        for (String word : SupportTemplatesText.searchWords(text)) {
            List<Entry> list = first.get(word.charAt(0));
            if (list == null) {
                list = new ArrayList<>();
                first.put(word.charAt(0), list);
            }
            if (list.isEmpty() || list.get(list.size() - 1) != entry) {
                list.add(entry);
            }
            terms.add(new Term(word, weight));
        }
    }

    private static long weight(Entry entry, List<String> words) {
        final List<Term> terms = entry.terms;
        long result = 0;
        for (String word : words) {
            int index = 0;
            while (index < terms.size() && terms.get(index).word.compareTo(word) < 0) {
                index++;
            }
            Term best = null;
            while (index < terms.size() && terms.get(index).word.startsWith(word)) {
                if (best == null || terms.get(index).weight > best.weight) {
                    best = terms.get(index);
                }
                index++;
            }
            if (best == null) {
                return 0;
            }
            result += (long) best.weight * (best.word.equals(word) ? 2 : 1);
        }
        return result;
    }

    public List<SupportTemplatesQuestion> query(String text) {
        final List<String> words = SupportTemplatesText.searchWords(text);
        String best = null;
        int bestCount = 0;
        for (String word : words) {
            final List<Entry> list = first.get(word.charAt(0));
            final int count = list == null ? 0 : list.size();
            if (best == null || count < bestCount) {
                best = word;
                bestCount = count;
            }
        }
        final List<SupportTemplatesQuestion> result = new ArrayList<>();
        final List<Entry> narrowed = best == null ? null : first.get(best.charAt(0));
        if (narrowed == null) {
            return result;
        }
        final List<Scored> scored = new ArrayList<>();
        for (Entry entry : narrowed) {
            final long weight = weight(entry, words);
            if (weight > 0) {
                scored.add(new Scored(entry, weight));
            }
        }
        Collections.sort(scored, RESULT_ORDER);
        for (int i = 0; i < scored.size() && i < QUERY_LIMIT; i++) {
            result.add(scored.get(i).entry.question);
        }
        return result;
    }

    public List<SupportTemplatesQuestion> slashMatches(String query) {
        final String normalized = SupportTemplatesText.normalizedKey(query);
        final List<SupportTemplatesQuestion> result = new ArrayList<>();
        if (normalized.isEmpty()) {
            for (int i = 0; i < entries.size() && i < SLASH_LIMIT; i++) {
                result.add(entries.get(i).question);
            }
            return result;
        }
        final List<SlashMatch> matches = new ArrayList<>();
        for (int order = 0; order < entries.size(); order++) {
            final SupportTemplatesQuestion question = entries.get(order).question;
            int best = -1;
            for (String key : question.normalizedKeys) {
                if (key.startsWith(normalized) && (best < 0 || key.length() < best)) {
                    best = key.length();
                }
            }
            if (best >= 0) {
                matches.add(new SlashMatch(question, best, order));
            }
        }
        Collections.sort(matches, SLASH_ORDER);
        for (int i = 0; i < matches.size() && i < SLASH_LIMIT; i++) {
            result.add(matches.get(i).question);
        }
        return result;
    }

    public KeyMatch matchExact(String query) {
        if (query.isEmpty() || query.length() > maxKeyLength) {
            return null;
        }
        final String normalized = SupportTemplatesText.normalizedKey(query);
        for (Entry entry : entries) {
            for (String key : entry.question.normalizedKeys) {
                if (key.equals(normalized)) {
                    return new KeyMatch(entry.question, key);
                }
            }
        }
        return null;
    }

    public KeyMatch matchFromEnd(String query) {
        final String units = query.length() > maxKeyLength
            ? query.substring(query.length() - maxKeyLength)
            : query;
        final String[] queries = new String[units.length()];
        for (int i = 0; i < units.length(); i++) {
            queries[i] = SupportTemplatesText.normalizedKey(
                units.substring(units.length() - i - 1)
            );
        }
        KeyMatch result = null;
        for (Entry entry : entries) {
            for (String key : entry.question.normalizedKeys) {
                final int length = key.length();
                if (length <= queries.length && queries[length - 1].equals(key)
                    && (result == null || result.key.length() <= length)) {
                    result = new KeyMatch(entry.question, key);
                }
            }
        }
        return result;
    }

    public Expansion expansion(String text, SupportTextRange selection) {
        if (!selection.fitsIn(text)) {
            return null;
        }
        if (selection.length > 0) {
            final KeyMatch match = matchExact(text.substring(selection.start, selection.end()));
            return match == null ? null : new Expansion(selection, match.question.value);
        }
        final int length = Math.min(selection.start, maxKeyLength);
        final KeyMatch match = matchFromEnd(
            text.substring(selection.start - length, selection.start)
        );
        if (match == null) {
            return null;
        }
        final int keyLength = match.key.length();
        return new Expansion(
            new SupportTextRange(selection.start - keyLength, keyLength),
            match.question.value
        );
    }
}
