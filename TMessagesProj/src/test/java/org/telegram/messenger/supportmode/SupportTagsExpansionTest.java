package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SupportTagsExpansionTest {

    private static SupportTagsExpansion.Item tagged(int id) {
        return new SupportTagsExpansion.Item(id, 0, true);
    }

    private static SupportTagsExpansion.Item plain(int id) {
        return new SupportTagsExpansion.Item(id, 0, false);
    }

    private static SupportTagsExpansion.Item album(int id, long groupId, boolean tagged) {
        return new SupportTagsExpansion.Item(id, groupId, tagged);
    }

    private static Set<Integer> ids(Integer... ids) {
        return new HashSet<>(Arrays.asList(ids));
    }

    private static List<SupportTagsExpansion.Item> newestFirst(SupportTagsExpansion.Item... items) {
        return new ArrayList<>(Arrays.asList(items));
    }

    @Test
    public void firstAndLastTaggedExpandWhenHistoryReachesBothEnds() {
        final List<SupportTagsExpansion.Item> items = newestFirst(plain(6), tagged(5), tagged(4), plain(3), tagged(2), plain(1));
        assertEquals(ids(2, 5), SupportTagsExpansion.expandedIds(items, -1, true, true, true));
    }

    @Test
    public void unreachedEndsKeepTheirMessagesCollapsed() {
        final List<SupportTagsExpansion.Item> items = newestFirst(tagged(5), tagged(4), tagged(2));
        assertEquals(ids(2), SupportTagsExpansion.expandedIds(items, -1, true, true, false));
        assertEquals(ids(5), SupportTagsExpansion.expandedIds(items, -1, true, false, true));
        assertEquals(ids(), SupportTagsExpansion.expandedIds(items, -1, true, false, false));
    }

    @Test
    public void firstTaggedAfterTheUnreadDividerExpands() {
        final List<SupportTagsExpansion.Item> items = newestFirst(tagged(7), tagged(6), plain(-1), tagged(4), tagged(3), tagged(2));
        assertEquals(ids(6), SupportTagsExpansion.expandedIds(items, 2, true, false, false));
    }

    @Test
    public void dividerWithNoTaggedMessageAfterItExpandsNothing() {
        final List<SupportTagsExpansion.Item> items = newestFirst(plain(5), plain(-1), tagged(3), tagged(2));
        assertEquals(ids(), SupportTagsExpansion.expandedIds(items, 1, true, false, false));
    }

    @Test
    public void collapseOffExpandsEveryTaggedMessage() {
        final List<SupportTagsExpansion.Item> items = newestFirst(tagged(5), plain(4), tagged(3), tagged(2));
        assertEquals(ids(2, 3, 5), SupportTagsExpansion.expandedIds(items, -1, false, false, false));
    }

    @Test
    public void albumFlagGoesToItsLastTaggedMessage() {
        final List<SupportTagsExpansion.Item> items = newestFirst(
            album(13, 9, false),
            album(12, 9, true),
            album(11, 9, true),
            album(10, 9, false),
            tagged(8)
        );
        assertEquals(ids(8, 12), SupportTagsExpansion.expandedIds(items, -1, true, true, true));
    }

    @Test
    public void albumCountsAsOneEntryForMiddleMessages() {
        final List<SupportTagsExpansion.Item> items = newestFirst(
            tagged(20),
            album(15, 9, true),
            album(14, 9, true),
            tagged(8)
        );
        assertEquals(ids(8, 20), SupportTagsExpansion.expandedIds(items, -1, true, true, true));
        assertEquals(ids(8, 15, 20), SupportTagsExpansion.expandedIds(items, -1, false, true, true));
    }

    @Test
    public void noTaggedMessagesExpandNothing() {
        final List<SupportTagsExpansion.Item> items = newestFirst(plain(3), plain(2));
        assertEquals(ids(), SupportTagsExpansion.expandedIds(items, -1, true, true, true));
    }
}
