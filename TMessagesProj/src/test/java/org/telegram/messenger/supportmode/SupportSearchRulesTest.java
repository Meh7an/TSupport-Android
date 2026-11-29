package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SupportSearchRulesTest {

    private static final String NO_BREAK_SPACE = String.valueOf((char) 0x00A0);

    private static List<Integer> rows(long[] chats, Set<Long> shown, Set<Integer> removed) {
        final ArrayList<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < chats.length; i++) {
            indexes.add(i);
        }
        return SupportSearchRules.onePerChat(
            indexes,
            index -> chats[index],
            removed::contains,
            shown
        );
    }

    private static List<Integer> rows(long[] chats, Set<Long> shown) {
        return rows(chats, shown, Collections.emptySet());
    }

    private static ArrayList<String> tags(int count) {
        final ArrayList<String> history = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            history.add("#tag" + i);
        }
        return history;
    }

    @Test
    public void keepsTheFirstRowOfEachChatInOrder() {
        assertEquals(
            Arrays.asList(0, 1, 3),
            rows(new long[]{1, 2, 1, 3, 2, 1}, new HashSet<>())
        );
    }

    @Test
    public void dropsAChatShownAsAChatResult() {
        final Set<Long> shown = new HashSet<>(Collections.singletonList(2L));
        assertEquals(Arrays.asList(0, 2), rows(new long[]{1, 2, 3}, shown));
    }

    @Test
    public void aRemovedMessageDoesNotUseUpItsChat() {
        final Set<Integer> removed = new HashSet<>(Collections.singletonList(0));
        assertEquals(
            Arrays.asList(1, 2),
            rows(new long[]{1, 1, 2}, new HashSet<>(), removed)
        );
    }

    @Test
    public void aChatIsNotRepeatedAcrossPages() {
        final Set<Long> shown = new HashSet<>();
        assertEquals(Arrays.asList(0, 1), rows(new long[]{1, 2}, shown));
        assertEquals(Collections.singletonList(1), rows(new long[]{2, 3}, shown));
    }

    @Test
    public void aMigratedGroupCountsAsItsSupergroup() {
        assertEquals(-500, SupportSearchRules.rowChat(-100, 500));
        assertEquals(-100, SupportSearchRules.rowChat(-100, 0));
    }

    @Test
    public void walkChatsKeepTheFirstPlaceOfEachChat() {
        assertArrayEquals(
            new long[]{5, -7, 9},
            SupportSearchRules.distinctChats(Arrays.asList(5L, -7L, 5L, 9L, -7L))
        );
    }

    @Test
    public void aBareHashShowsEveryRecentHashtag() {
        assertEquals(
            Arrays.asList("#order", "#refund", "#otp"),
            SupportSearchRules.recentHashtags(Arrays.asList("#order", "#refund", "#otp"), "#")
        );
    }

    @Test
    public void aBareHashIsNotCapped() {
        assertEquals(8, SupportSearchRules.recentHashtags(tags(8), "#").size());
    }

    @Test
    public void aBareHashSkipsCashtags() {
        assertEquals(
            Collections.singletonList("#order"),
            SupportSearchRules.recentHashtags(Arrays.asList("$usd", "#order"), "#")
        );
    }

    @Test
    public void typingNarrowsRecentHashtagsByPrefixIgnoringCase() {
        assertEquals(
            Arrays.asList("#Order", "#orders"),
            SupportSearchRules.recentHashtags(Arrays.asList("#Order", "#refund", "#orders"), "#or")
        );
    }

    @Test
    public void theTypedHashtagItselfIsNotSuggested() {
        assertEquals(
            Collections.singletonList("#orders"),
            SupportSearchRules.recentHashtags(Arrays.asList("#order", "#orders"), "#ORDER")
        );
    }

    @Test
    public void narrowedRecentHashtagsAreCapped() {
        assertEquals(
            Arrays.asList("#tag0", "#tag1", "#tag2", "#tag3", "#tag4"),
            SupportSearchRules.recentHashtags(tags(8), "#tag")
        );
    }

    @Test
    public void recentHashtagsNeedAHashtagQuery() {
        final List<String> history = Collections.singletonList("#order");
        assertEquals(Collections.emptyList(), SupportSearchRules.recentHashtags(history, "order"));
        assertEquals(Collections.emptyList(), SupportSearchRules.recentHashtags(history, "#or der"));
        assertEquals(Collections.emptyList(), SupportSearchRules.recentHashtags(history, null));
    }

    @Test
    public void recentHashtagsIgnoreSurroundingWhitespace() {
        assertEquals(
            Collections.singletonList("#order"),
            SupportSearchRules.recentHashtags(Collections.singletonList("#order"), "  #or\n")
        );
    }

    @Test
    public void onlyASingleHashtagIsSavedAsASearch() {
        assertEquals("#order", SupportSearchRules.searchedHashtag(" #order "));
        assertEquals("#Order", SupportSearchRules.searchedHashtag("#Order"));
        assertNull(SupportSearchRules.searchedHashtag("#"));
        assertNull(SupportSearchRules.searchedHashtag("order"));
        assertNull(SupportSearchRules.searchedHashtag("#order now"));
        assertNull(SupportSearchRules.searchedHashtag("#order" + NO_BREAK_SPACE + "now"));
        assertNull(SupportSearchRules.searchedHashtag(null));
    }

    @Test
    public void oneRowPerChatIsTheDefault() {
        assertFalse(SupportSettings.DEFAULT_ALL_SEARCH_RESULTS);
    }
}
