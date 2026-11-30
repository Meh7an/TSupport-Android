package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SupportTagsSelectionRulesTest {

    private static final String TEXT = "Hello world\n\n#one #two #three";

    private static SupportTrailingTagsRules.Footer footer() {
        final List<SupportTrailingTagsRules.Entity> entities = Arrays.asList(
            new SupportTrailingTagsRules.Entity(13, 17, SupportTrailingTagsRules.Kind.HASHTAG),
            new SupportTrailingTagsRules.Entity(18, 22, SupportTrailingTagsRules.Kind.HASHTAG),
            new SupportTrailingTagsRules.Entity(23, 29, SupportTrailingTagsRules.Kind.HASHTAG)
        );
        return SupportTrailingTagsRules.footer(TEXT, entities, false);
    }

    private static List<SupportTagsSelectionRules.Target> targets(SupportTrailingTagsRules.Footer footer, int... visible) {
        final List<SupportTagsSelectionRules.Target> result = new ArrayList<>();
        for (int i = 0; i < visible.length; i++) {
            final int index = visible[i];
            final int start = footer.textEnd + footer.selectionStart(index);
            final float left = i * 60f;
            result.add(new SupportTagsSelectionRules.Target(start, start + footer.hashtags.get(index).length(), left, 100f, left + 50f, 120f));
        }
        return result;
    }

    private static String copied(int start, int end, SupportTrailingTagsRules.Footer footer) {
        final SupportTagsSelectionRules.Split split = SupportTagsSelectionRules.split(start, end, footer.textEnd, footer.blockEnd);
        return TEXT.substring(split.bodyStart, split.bodyEnd) + TEXT.substring(split.tagsStart, split.tagsEnd);
    }

    @Test
    public void tagOffsetsStartAfterTheBodyEnd() {
        final SupportTrailingTagsRules.Footer footer = footer();
        assertEquals(11, footer.textEnd);
        assertFalse(SupportTagsSelectionRules.isTagsOffset(11, footer.textEnd));
        assertTrue(SupportTagsSelectionRules.isTagsOffset(13, footer.textEnd));
        assertEquals(13, targets(footer, 0, 1, 2).get(0).start);
        assertEquals(29, targets(footer, 0, 1, 2).get(2).end);
    }

    @Test
    public void regionStartsFourPointsAboveTheHighestPill() {
        final List<SupportTagsSelectionRules.Target> targets = targets(footer(), 0, 1, 2);
        assertTrue(SupportTagsSelectionRules.inRegion(targets, 96f, SupportTagsSelectionRules.REGION_SLOP));
        assertTrue(SupportTagsSelectionRules.inRegion(targets, 300f, SupportTagsSelectionRules.REGION_SLOP));
        assertFalse(SupportTagsSelectionRules.inRegion(targets, 95f, SupportTagsSelectionRules.REGION_SLOP));
        assertFalse(SupportTagsSelectionRules.inRegion(new ArrayList<>(), 300f, SupportTagsSelectionRules.REGION_SLOP));
    }

    @Test
    public void pressOnAPillLandsInsideItsHashtag() {
        final List<SupportTagsSelectionRules.Target> targets = targets(footer(), 0, 1, 2);
        assertEquals(19, SupportTagsSelectionRules.pressOffset(targets, 61f, 110f, SupportTagsSelectionRules.PRESS_SLOP));
        assertEquals(14, SupportTagsSelectionRules.pressOffset(targets, -2f, 98f, SupportTagsSelectionRules.PRESS_SLOP));
        assertEquals(-1, SupportTagsSelectionRules.pressOffset(targets, 55f, 110f, SupportTagsSelectionRules.PRESS_SLOP));
        assertEquals(-1, SupportTagsSelectionRules.pressOffset(targets, 10f, 130f, SupportTagsSelectionRules.PRESS_SLOP));
    }

    @Test
    public void pressOnAOneCharacterTargetStaysAtItsStart() {
        final List<SupportTagsSelectionRules.Target> targets = new ArrayList<>();
        targets.add(new SupportTagsSelectionRules.Target(5, 6, 0f, 0f, 10f, 10f));
        assertEquals(5, SupportTagsSelectionRules.pressOffset(targets, 5f, 5f, 0f));
    }

    @Test
    public void dragSnapsToTheNearestPillBoundary() {
        final List<SupportTagsSelectionRules.Target> targets = targets(footer(), 0, 1, 2);
        assertEquals(18, SupportTagsSelectionRules.nearestOffset(targets, 70f, 110f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
        assertEquals(22, SupportTagsSelectionRules.nearestOffset(targets, 90f, 110f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
        assertEquals(29, SupportTagsSelectionRules.nearestOffset(targets, 500f, 400f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
        assertEquals(13, SupportTagsSelectionRules.nearestOffset(targets, -40f, 110f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
        assertEquals(-1, SupportTagsSelectionRules.nearestOffset(new ArrayList<>(), 0f, 0f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
    }

    @Test
    public void verticalDistanceWeighsFourTimesTheHorizontal() {
        final List<SupportTagsSelectionRules.Target> targets = new ArrayList<>();
        targets.add(new SupportTagsSelectionRules.Target(10, 14, 0f, 0f, 50f, 20f));
        targets.add(new SupportTagsSelectionRules.Target(20, 24, 100f, 40f, 150f, 60f));
        assertEquals(14, SupportTagsSelectionRules.nearestOffset(targets, 80f, 25f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
        assertEquals(20, SupportTagsSelectionRules.nearestOffset(targets, 80f, 38f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
    }

    @Test
    public void initialSelectionGrowsToWholeHashtags() {
        final List<SupportTagsSelectionRules.Target> targets = targets(footer(), 0, 1, 2);
        final SupportTagsSelectionRules.Range word = SupportTagsSelectionRules.expanded(19, 22, targets);
        assertEquals(18, word.start);
        assertEquals(22, word.end);
        final SupportTagsSelectionRules.Range across = SupportTagsSelectionRules.expanded(6, 20, targets);
        assertEquals(6, across.start);
        assertEquals(22, across.end);
        final SupportTagsSelectionRules.Range body = SupportTagsSelectionRules.expanded(0, 5, targets);
        assertEquals(0, body.start);
        assertEquals(5, body.end);
    }

    @Test
    public void movedHandleSwapsWhenItCrossesTheOther() {
        SupportTagsSelectionRules.Range range = SupportTagsSelectionRules.moved(6, 11, false, 22);
        assertEquals(6, range.start);
        assertEquals(22, range.end);
        assertFalse(range.movingStart);
        range = SupportTagsSelectionRules.moved(6, 22, true, 29);
        assertEquals(22, range.start);
        assertEquals(29, range.end);
        assertFalse(range.movingStart);
        range = SupportTagsSelectionRules.moved(18, 22, false, 13);
        assertEquals(13, range.start);
        assertEquals(18, range.end);
        assertTrue(range.movingStart);
    }

    @Test
    public void movesInTagsWhenEitherEndOfTheMoveIsThere() {
        assertTrue(SupportTagsSelectionRules.movesInTags(0, 5, false, 22, 11));
        assertTrue(SupportTagsSelectionRules.movesInTags(0, 22, false, 5, 11));
        assertFalse(SupportTagsSelectionRules.movesInTags(0, 22, true, 3, 11));
        assertFalse(SupportTagsSelectionRules.movesInTags(0, 5, false, 9, 11));
    }

    @Test
    public void handlesSitOnTheOuterOverlappingPills() {
        final List<SupportTagsSelectionRules.Target> targets = targets(footer(), 0, 1, 2);
        assertEquals(1, SupportTagsSelectionRules.handleTarget(targets, 6, 22, 22));
        assertEquals(1, SupportTagsSelectionRules.handleTarget(targets, 18, 29, 18));
        assertEquals(2, SupportTagsSelectionRules.handleTarget(targets, 18, 29, 29));
        assertEquals(2, SupportTagsSelectionRules.handleTarget(targets, 0, 31, 31));
        assertTrue(SupportTagsSelectionRules.leftEdge(targets.get(1), 18));
        assertFalse(SupportTagsSelectionRules.leftEdge(targets.get(1), 22));
    }

    @Test
    public void collapsedRowPutsHandlesOnVisiblePillsOnly() {
        final SupportTrailingTagsRules.Footer footer = footer();
        final List<SupportTagsSelectionRules.Target> targets = targets(footer, 0, 2);
        assertEquals(13, SupportTagsSelectionRules.nearestOffset(targets, 10f, 110f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
        assertEquals(29, SupportTagsSelectionRules.nearestOffset(targets, 100f, 110f, SupportTagsSelectionRules.VERTICAL_WEIGHT));
        assertEquals(1, SupportTagsSelectionRules.handleTarget(targets, 13, 29, 29));
    }

    @Test
    public void copyIsTheBodyPlusTheTextUpToTheBlockEnd() {
        final SupportTrailingTagsRules.Footer footer = footer();
        assertEquals("world\n\n#one #two", copied(6, 22, footer));
        assertEquals("#two #three", copied(18, 29, footer));
        assertEquals("Hello", copied(0, 5, footer));
        assertEquals("Hello world" + footer.selectionText, copied(0, TEXT.length(), footer));
    }

    @Test
    public void copyAcrossACollapsedRowKeepsTheHiddenTags() {
        assertEquals("world\n\n#one #two #three", copied(6, 29, footer()));
    }

    @Test
    public void copyStopsAtTheBlockEnd() {
        final String text = TEXT + "\n\n";
        final List<SupportTrailingTagsRules.Entity> entities = Arrays.asList(
            new SupportTrailingTagsRules.Entity(13, 17, SupportTrailingTagsRules.Kind.HASHTAG),
            new SupportTrailingTagsRules.Entity(18, 22, SupportTrailingTagsRules.Kind.HASHTAG),
            new SupportTrailingTagsRules.Entity(23, 29, SupportTrailingTagsRules.Kind.HASHTAG)
        );
        final SupportTrailingTagsRules.Footer footer = SupportTrailingTagsRules.footer(text, entities, false);
        final SupportTagsSelectionRules.Split split = SupportTagsSelectionRules.split(0, text.length(), footer.textEnd, footer.blockEnd);
        assertEquals(29, split.tagsEnd);
        assertEquals(11, split.bodyEnd);
        assertEquals(11, split.tagsStart);
    }
}
