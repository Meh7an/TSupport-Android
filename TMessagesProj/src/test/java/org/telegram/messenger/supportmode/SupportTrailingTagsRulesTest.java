package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class SupportTrailingTagsRulesTest {

    private static final Pattern HASHTAG = Pattern.compile("#\\w+", Pattern.UNICODE_CHARACTER_CLASS);

    private static List<SupportTrailingTagsRules.Entity> hashtags(String text) {
        final List<SupportTrailingTagsRules.Entity> result = new ArrayList<>();
        final Matcher matcher = HASHTAG.matcher(text);
        while (matcher.find()) {
            result.add(new SupportTrailingTagsRules.Entity(matcher.start(), matcher.end(), SupportTrailingTagsRules.Kind.HASHTAG));
        }
        return result;
    }

    private static String block(String text) {
        final SupportTrailingTagsRules.Block range = SupportTrailingTagsRules.blockRange(text, hashtags(text));
        return range == null ? null : text.substring(range.start, range.end);
    }

    private static SupportTrailingTagsRules.Footer footer(String text, boolean isCaption) {
        return SupportTrailingTagsRules.footer(text, hashtags(text), isCaption);
    }

    private static Set<Integer> expanded(List<Integer> tagged, Integer divider, boolean collapses, boolean reachesStart, boolean reachesEnd) {
        return SupportTrailingTagsRules.expandedPositions(tagged, divider, collapses, reachesStart, reachesEnd);
    }

    private static Set<Integer> set(Integer... values) {
        return new HashSet<>(Arrays.asList(values));
    }

    @Test
    public void findsATrailingBlockAfterTheMessage() {
        assertEquals("#one | #two (#three)\n(word, #four #five) | #six", block("Hello there\n\n#one | #two (#three)\n(word, #four #five) | #six"));
    }

    @Test
    public void findsASingleLineBlock() {
        assertEquals("#one | #two | #three", block("Hello there\n#one | #two | #three"));
    }

    @Test
    public void ignoresTrailingBlankLines() {
        assertEquals("#one #two #three", block("Hello\n#one #two #three\n\n"));
    }

    @Test
    public void aFewHashtagsAreLeftAlone() {
        assertNull(block("Hello there\n#one #two"));
    }

    @Test
    public void aWholeMessageOfHashtagsIsABlock() {
        assertEquals("#one #two #three", block("#one #two #three"));
    }

    @Test
    public void hashtagsInsideASentenceAreLeftAlone() {
        assertNull(block("I saw #one and #two and #three in a long sentence about something else"));
    }

    @Test
    public void stopsAtTheFirstLineOfProse() {
        assertEquals("#one #two #three", block("#a #b #c\nThis line is only ordinary words\n#one #two #three"));
    }

    @Test
    public void aBlankLineEndsTheBlock() {
        assertEquals("#one #two #three", block("#a\n\n#one #two #three"));
    }

    @Test
    public void noHashtagsNoBlock() {
        assertNull(block("Hello there"));
        assertNull(block(""));
    }

    @Test
    public void aQuoteOverTheBlockIsLeftAlone() {
        final String text = "Hello\n#one #two #three";
        final List<SupportTrailingTagsRules.Entity> entities = hashtags(text);
        entities.add(new SupportTrailingTagsRules.Entity(6, text.length(), SupportTrailingTagsRules.Kind.BLOCK_QUOTE));
        assertNull(SupportTrailingTagsRules.blockRange(text, entities));
    }

    @Test
    public void footerListsItsTagsAndWhereTheTextEnds() {
        final SupportTrailingTagsRules.Footer footer = footer("Hello there\n\n#one | #two (word, #three)", false);
        assertNotNull(footer);
        assertEquals(11, footer.textEnd);
        assertEquals(Arrays.asList("#one", "#two", "#three"), footer.hashtags);
    }

    @Test
    public void footerIgnoresTagsInTheText() {
        final SupportTrailingTagsRules.Footer footer = footer("See #zero here please\n#one #two #three", false);
        assertNotNull(footer);
        assertEquals(Arrays.asList("#one", "#two", "#three"), footer.hashtags);
    }

    @Test
    public void aMessageOfOnlyHashtagsHasNoFooter() {
        assertNull(footer("#one #two #three", false));
    }

    @Test
    public void aCaptionOfOnlyHashtagsIsAllFooter() {
        final SupportTrailingTagsRules.Footer footer = footer("#one #two #three", true);
        assertNotNull(footer);
        assertEquals(0, footer.textEnd);
        assertEquals(Arrays.asList("#one", "#two", "#three"), footer.hashtags);
    }

    @Test
    public void aCaptionWithTextKeepsItsTextEnd() {
        final SupportTrailingTagsRules.Footer footer = footer("Hello there\n#one #two #three", true);
        assertNotNull(footer);
        assertEquals(11, footer.textEnd);
    }

    @Test
    public void offsetsCountEmojiAsUtf16() {
        final String smile = new String(Character.toChars(0x1F600));
        final String text = smile + smile + "\n#one #two #three";
        final SupportTrailingTagsRules.Block range = SupportTrailingTagsRules.blockRange(text, hashtags(text));
        assertNotNull(range);
        assertEquals(5, range.start);
        assertEquals(text.length(), range.end);
    }

    @Test
    public void collapsingExpandsTheFirstAndTheLastTaggedMessages() {
        assertEquals(set(2, 9), expanded(Arrays.asList(2, 5, 7, 9), null, true, true, true));
    }

    @Test
    public void collapsingExpandsTheFirstTaggedMessageAfterTheUnreadDivider() {
        assertEquals(set(2, 7, 9), expanded(Arrays.asList(2, 5, 7, 9), 6, true, true, true));
    }

    @Test
    public void anUnreadDividerAfterEveryTaggedMessageExpandsNothingMore() {
        assertEquals(set(2, 5), expanded(Arrays.asList(2, 5), 6, true, true, true));
    }

    @Test
    public void aLoadedWindowDoesNotPassItsEdgesOffAsTheFirstOrTheLastMessage() {
        assertEquals(set(9), expanded(Arrays.asList(2, 5, 9), null, true, false, true));
        assertEquals(set(2), expanded(Arrays.asList(2, 5, 9), null, true, true, false));
        assertEquals(set(), expanded(Arrays.asList(2, 5, 9), null, true, false, false));
    }

    @Test
    public void withoutCollapsingEveryTaggedMessageIsExpanded() {
        assertEquals(set(2, 5, 9), expanded(Arrays.asList(2, 5, 9), null, false, false, false));
    }

    @Test
    public void noTaggedMessagesExpandNothing() {
        assertEquals(set(), expanded(Collections.emptyList(), 3, true, true, true));
    }

    @Test
    public void crLfAndUnicodeLineBreaksSeparateLines() {
        assertEquals("#one #two #three", block("Hello there\r\n#one #two #three\r\n"));
        final String lineSeparator = String.valueOf((char) 0x2028);
        assertEquals("#one #two #three", block("Hello there" + lineSeparator + "#one #two #three"));
        assertEquals("#one #two #three", block("#a #b #c\r\n\r\n#one #two #three"));
    }

    @Test
    public void codeOrPreOverTheBlockIsLeftAlone() {
        final String text = "Hello\n#one #two #three";
        final List<SupportTrailingTagsRules.Entity> code = hashtags(text);
        code.add(new SupportTrailingTagsRules.Entity(7, 10, SupportTrailingTagsRules.Kind.CODE));
        assertNull(SupportTrailingTagsRules.blockRange(text, code));
        final List<SupportTrailingTagsRules.Entity> pre = hashtags(text);
        pre.add(new SupportTrailingTagsRules.Entity(0, 5, SupportTrailingTagsRules.Kind.PRE));
        assertNotNull(SupportTrailingTagsRules.blockRange(text, pre));
    }

    @Test
    public void footerKeepsCopyAndSelectionText() {
        final String text = "Hello there\n\nword #one #two\n#three";
        final SupportTrailingTagsRules.Footer footer = footer(text, false);
        assertNotNull(footer);
        assertEquals("word #one #two\n#three", footer.copyText);
        assertEquals("\n\nword #one #two\n#three", footer.selectionText);
        assertArrayEquals(new int[]{18, 23, 28}, footer.hashtagStarts);
        assertEquals("#one", footer.selectionText.substring(footer.selectionStart(0), footer.selectionStart(0) + 4));
    }

    private static final float CONTENT = 100;
    private static final float SPACING = 4;
    private static final SupportTrailingTagsRules.PillWidth TOGGLE_WIDTH = label -> 20;

    @Test
    public void collapsedRowKeepsRoomForTheMoreTag() {
        final SupportTrailingTagsRules.Layout layout = SupportTrailingTagsRules.layout(new float[]{30, 30, 30, 30}, false, CONTENT, SPACING, TOGGLE_WIDTH);
        assertEquals(2, layout.hiddenCount);
        assertEquals(1, layout.rowCount);
        assertEquals(3, layout.pills.size());
        final SupportTrailingTagsRules.Pill toggle = layout.pills.get(2);
        assertTrue(toggle.isToggle());
        assertEquals("+2", toggle.label);
        assertEquals(68, toggle.x, 0);
    }

    @Test
    public void collapsedRowWithEveryTagFittingHasNoMoreTag() {
        final SupportTrailingTagsRules.Layout layout = SupportTrailingTagsRules.layout(new float[]{30, 30, 30}, false, CONTENT, SPACING, TOGGLE_WIDTH);
        assertEquals(0, layout.hiddenCount);
        assertEquals(3, layout.pills.size());
        assertEquals(1, layout.rowCount);
    }

    @Test
    public void collapsedRowAlwaysShowsOneTag() {
        final SupportTrailingTagsRules.Layout layout = SupportTrailingTagsRules.layout(new float[]{100, 30, 30}, false, CONTENT, SPACING, TOGGLE_WIDTH);
        assertEquals(2, layout.hiddenCount);
        assertEquals(0, layout.pills.get(0).index);
        assertTrue(layout.pills.get(1).isToggle());
        assertEquals(1, layout.pills.get(1).row);
    }

    @Test
    public void expandedTagsWrapAndEndInTheFewerTag() {
        final SupportTrailingTagsRules.Layout layout = SupportTrailingTagsRules.layout(new float[]{30, 30, 30, 30}, true, CONTENT, SPACING, TOGGLE_WIDTH);
        assertEquals(0, layout.hiddenCount);
        assertEquals(2, layout.rowCount);
        assertEquals(5, layout.pills.size());
        assertEquals(1, layout.pills.get(3).row);
        assertEquals(0, layout.pills.get(3).x, 0);
        final SupportTrailingTagsRules.Pill toggle = layout.pills.get(4);
        assertTrue(toggle.isToggle());
        assertEquals(String.valueOf((char) 0x2212), toggle.label);
        assertEquals(34, toggle.x, 0);
    }

    @Test
    public void expandedSingleRowHasNoFewerTag() {
        final SupportTrailingTagsRules.Layout layout = SupportTrailingTagsRules.layout(new float[]{30, 30, 30}, true, CONTENT, SPACING, TOGGLE_WIDTH);
        assertEquals(3, layout.pills.size());
        assertEquals(1, layout.rowCount);
    }
}
