package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToLongFunction;

public final class SupportSearchRules {

    public static final int NARROWED_HASHTAG_LIMIT = 5;

    private static final String HASH = "#";

    private SupportSearchRules() {
    }

    public static <T> ArrayList<T> onePerChat(
        List<T> rows,
        ToLongFunction<T> chatOf,
        Predicate<T> removed,
        Set<Long> shownChats
    ) {
        final ArrayList<T> result = new ArrayList<>();
        for (int i = 0, n = rows.size(); i < n; i++) {
            final T row = rows.get(i);
            if (!removed.test(row) && shownChats.add(chatOf.applyAsLong(row))) {
                result.add(row);
            }
        }
        return result;
    }

    public static long[] distinctChats(List<Long> chats) {
        final LinkedHashSet<Long> distinct = new LinkedHashSet<>(chats);
        final long[] result = new long[distinct.size()];
        int i = 0;
        for (Long chat : distinct) {
            result[i++] = chat;
        }
        return result;
    }

    public static long rowChat(long dialogId, long migratedToChannelId) {
        return migratedToChannelId != 0 ? -migratedToChannelId : dialogId;
    }

    public static String searchedHashtag(String text) {
        if (text == null) {
            return null;
        }
        final String hashtag = trim(text);
        if (hashtag.length() <= 1 || !hashtag.startsWith(HASH) || hasWhitespace(hashtag)) {
            return null;
        }
        return hashtag;
    }

    public static ArrayList<String> recentHashtags(List<String> history, String query) {
        final ArrayList<String> result = new ArrayList<>();
        if (query == null) {
            return result;
        }
        final String prefix = trim(query).toLowerCase(Locale.ROOT);
        if (!prefix.startsWith(HASH) || hasWhitespace(prefix)) {
            return result;
        }
        final boolean everything = prefix.equals(HASH);
        for (int i = 0, n = history.size(); i < n; i++) {
            final String hashtag = history.get(i);
            if (!hashtag.startsWith(HASH)) {
                continue;
            }
            final String value = hashtag.toLowerCase(Locale.ROOT);
            if (everything || value.startsWith(prefix) && !value.equals(prefix)) {
                result.add(hashtag);
                if (!everything && result.size() == NARROWED_HASHTAG_LIMIT) {
                    break;
                }
            }
        }
        return result;
    }

    private static String trim(String text) {
        int start = 0;
        int end = text.length();
        while (start < end && isWhitespace(text.codePointAt(start))) {
            start += Character.charCount(text.codePointAt(start));
        }
        while (end > start && isWhitespace(text.codePointBefore(end))) {
            end -= Character.charCount(text.codePointBefore(end));
        }
        return text.substring(start, end);
    }

    private static boolean hasWhitespace(String text) {
        for (int i = 0, n = text.length(); i < n; ) {
            final int codePoint = text.codePointAt(i);
            if (isWhitespace(codePoint)) {
                return true;
            }
            i += Character.charCount(codePoint);
        }
        return false;
    }

    private static boolean isWhitespace(int codePoint) {
        return Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint);
    }
}
