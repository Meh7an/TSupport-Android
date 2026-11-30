package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.ToLongFunction;

public final class SupportCommonGroupsRules {

    public static final int LIMIT = 100;

    public enum Kind {
        SUPERGROUP,
        BROADCAST,
        BASIC_GROUP,
        OTHER
    }

    private SupportCommonGroupsRules() {
    }

    public static boolean applies(boolean active, int participantCount, boolean firstIsUser,
                                  boolean monoforum, boolean banOffered) {
        return active && participantCount == 1 && firstIsUser && !monoforum && banOffered;
    }

    public static boolean canModerate(Kind kind, long chatId, long currentChatId,
                                      boolean creator, boolean canBanUsers) {
        if (kind != Kind.SUPERGROUP || chatId == currentChatId) {
            return false;
        }
        return creator || canBanUsers;
    }

    public static <T> ArrayList<T> chatsToBan(List<T> groups, ToLongFunction<T> id,
                                              Set<Long> checkedIds, boolean banSelected) {
        final ArrayList<T> result = new ArrayList<>();
        if (!banSelected) {
            return result;
        }
        for (T group : groups) {
            if (checkedIds.contains(id.applyAsLong(group))) {
                result.add(group);
            }
        }
        return result;
    }
}
