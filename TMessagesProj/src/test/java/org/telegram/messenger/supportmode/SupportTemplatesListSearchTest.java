package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportTemplatesListSearchTest {

    private static final char E_ACUTE = 0x00E9;
    private static final char COMBINING_ACUTE = 0x0301;

    private static SupportTemplatesListEntry entry(
        String id,
        String question,
        List<String> keys,
        String value
    ) {
        final SupportTemplatesQuestion template =
            SupportTemplatesEdits.question(question, keys, value);
        return new SupportTemplatesListEntry(
            id, template, template, SupportTemplatesListEntry.Status.ORIGINAL
        );
    }

    private static List<String> ids(List<SupportTemplatesListEntry> entries) {
        final List<String> result = new ArrayList<>();
        for (SupportTemplatesListEntry entry : entries) {
            result.add(entry.id);
        }
        return result;
    }

    private static String repeated(char unit, int count) {
        final char[] units = new char[count];
        Arrays.fill(units, unit);
        return new String(units);
    }

    private final SupportTemplatesListSearch search = new SupportTemplatesListSearch(Arrays.asList(
        entry("a", "Caf" + E_ACUTE + " hours", Collections.singletonList("open"), "From nine"),
        entry("b", "Refund", Arrays.asList("money", "back"), "Write to billing"),
        entry("c", "", Collections.singletonList("key"), "Full" + (char) 0xFF37 + "idth")
    ));

    @Test
    public void anEmptyQueryListsEverything() {
        assertEquals(Arrays.asList("a", "b", "c"), ids(search.matches(" \n")));
    }

    @Test
    public void everyWordMustBeInTheQuestionKeysOrAnswer() {
        assertEquals(Collections.singletonList("b"), ids(search.matches("BACK billing")));
        assertEquals(Collections.emptyList(), ids(search.matches("back nine")));
        assertEquals(Collections.singletonList("a"), ids(search.matches("ope nin")));
    }

    @Test
    public void accentsCaseAndWidthAreFolded() {
        assertEquals(Collections.singletonList("a"), ids(search.matches("CAFE")));
        assertEquals(Collections.singletonList("c"), ids(search.matches("fullwidth")));
    }

    @Test
    public void wordsSplitOnAnySpace() {
        assertEquals(
            Arrays.asList("a", "b"),
            SupportTemplatesListSearch.words("A" + (char) 0x00A0 + "\tB ")
        );
    }

    @Test
    public void aRowShowsTheQuestionOrTheKeys() {
        final SupportTemplatesListEntry withKeys =
            entry("1", "", Arrays.asList("k1", "k2"), "Line one\nLine two");
        assertEquals("k1, k2", withKeys.title());
        assertEquals("k1, k2 " + (char) 0x00B7 + " Line one Line two", withKeys.detail());
        final SupportTemplatesListEntry withoutKeys =
            entry("2", "Q", Collections.emptyList(), "V");
        assertEquals("Q", withoutKeys.title());
        assertEquals("V", withoutKeys.detail());
    }

    @Test
    public void theDetailHasTheFirstTwoHundredCharacters() {
        final String accented = "e" + COMBINING_ACUTE;
        final SupportTemplatesListEntry entry = entry(
            "1", "Q", Collections.emptyList(), repeated('a', 199) + accented + "tail"
        );
        assertEquals(repeated('a', 199) + accented, entry.detail());
        assertFalse(entry.detail().contains("t"));
        assertTrue(entry("2", "Q", Collections.emptyList(), "").detail().isEmpty());
    }
}
