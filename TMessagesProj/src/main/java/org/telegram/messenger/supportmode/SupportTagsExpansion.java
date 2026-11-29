package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SupportTagsExpansion {

    public static final class Item {
        public final int id;
        public final long groupId;
        public final boolean tagged;

        public Item(int id, long groupId, boolean tagged) {
            this.id = id;
            this.groupId = groupId;
            this.tagged = tagged;
        }
    }

    private SupportTagsExpansion() {
    }

    public static Set<Integer> expandedIds(
        List<Item> newestFirst,
        int dividerIndex,
        boolean collapsesMiddle,
        boolean reachesStart,
        boolean reachesEnd
    ) {
        final List<Integer> positions = new ArrayList<>();
        final List<Integer> flaggedIds = new ArrayList<>();
        final Map<Long, Integer> groupSlots = new HashMap<>();
        Integer dividerPosition = null;
        for (int i = newestFirst.size() - 1, position = 0; i >= 0; i--, position++) {
            final Item item = newestFirst.get(i);
            if (i == dividerIndex) {
                dividerPosition = position;
            }
            if (!item.tagged) {
                continue;
            }
            if (item.groupId != 0) {
                final Integer slot = groupSlots.get(item.groupId);
                if (slot != null) {
                    flaggedIds.set(slot, item.id);
                    continue;
                }
                groupSlots.put(item.groupId, flaggedIds.size());
            }
            positions.add(position);
            flaggedIds.add(item.id);
        }
        final Set<Integer> expanded = SupportTrailingTagsRules.expandedPositions(
            positions,
            dividerPosition,
            collapsesMiddle,
            reachesStart,
            reachesEnd
        );
        final Set<Integer> result = new HashSet<>();
        for (int i = 0; i < positions.size(); i++) {
            if (expanded.contains(positions.get(i))) {
                result.add(flaggedIds.get(i));
            }
        }
        return result;
    }
}
