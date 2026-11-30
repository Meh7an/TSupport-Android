package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.telegram.messenger.supportmode.SupportCommonGroupsRules.Kind;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;

public class SupportCommonGroupsRulesTest {

    private static final long CURRENT = 1;
    private static final long OTHER = 2;

    @Test
    public void groupWithBanRightIsListed() {
        assertTrue(SupportCommonGroupsRules.canModerate(Kind.SUPERGROUP, OTHER, CURRENT, false, true));
    }

    @Test
    public void groupTheAccountCreatedIsListed() {
        assertTrue(SupportCommonGroupsRules.canModerate(Kind.SUPERGROUP, OTHER, CURRENT, true, false));
    }

    @Test
    public void currentGroupIsNotListed() {
        assertFalse(SupportCommonGroupsRules.canModerate(Kind.SUPERGROUP, CURRENT, CURRENT, true, true));
    }

    @Test
    public void groupWithoutBanRightIsNotListed() {
        assertFalse(SupportCommonGroupsRules.canModerate(Kind.SUPERGROUP, OTHER, CURRENT, false, false));
    }

    @Test
    public void broadcastChannelIsNotListed() {
        assertFalse(SupportCommonGroupsRules.canModerate(Kind.BROADCAST, OTHER, CURRENT, true, true));
    }

    @Test
    public void basicGroupIsNotListed() {
        assertFalse(SupportCommonGroupsRules.canModerate(Kind.BASIC_GROUP, OTHER, CURRENT, true, true));
    }

    @Test
    public void otherChatKindIsNotListed() {
        assertFalse(SupportCommonGroupsRules.canModerate(Kind.OTHER, OTHER, CURRENT, true, true));
    }

    @Test
    public void appliesToOneUserOnSupportWithBanOffered() {
        assertTrue(SupportCommonGroupsRules.applies(true, 1, true, false, true));
    }

    @Test
    public void doesNotApplyOutsideThoseConditions() {
        assertFalse(SupportCommonGroupsRules.applies(false, 1, true, false, true));
        assertFalse(SupportCommonGroupsRules.applies(true, 2, true, false, true));
        assertFalse(SupportCommonGroupsRules.applies(true, 0, true, false, true));
        assertFalse(SupportCommonGroupsRules.applies(true, 1, false, false, true));
        assertFalse(SupportCommonGroupsRules.applies(true, 1, true, true, true));
        assertFalse(SupportCommonGroupsRules.applies(true, 1, true, false, false));
    }

    @Test
    public void checkedGroupsAreBannedInServerOrder() {
        final List<Long> groups = Arrays.asList(30L, 10L, 20L);
        final ArrayList<Long> result = SupportCommonGroupsRules.chatsToBan(
            groups, Long::longValue, new HashSet<>(Arrays.asList(20L, 30L)), true);
        assertEquals(Arrays.asList(30L, 20L), result);
    }

    @Test
    public void nothingIsBannedWhileBanIsOff() {
        final List<Long> groups = Arrays.asList(30L, 10L);
        assertTrue(SupportCommonGroupsRules.chatsToBan(
            groups, Long::longValue, new HashSet<>(groups), false).isEmpty());
    }

    @Test
    public void nothingIsCheckedByDefault() {
        final List<Long> groups = Arrays.asList(30L, 10L);
        assertTrue(SupportCommonGroupsRules.chatsToBan(
            groups, Long::longValue, Collections.emptySet(), true).isEmpty());
    }

    @Test
    public void checkedIdOutsideTheListIsIgnored() {
        final List<Long> groups = Collections.singletonList(10L);
        final ArrayList<Long> result = SupportCommonGroupsRules.chatsToBan(
            groups, Long::longValue, new HashSet<>(Arrays.asList(10L, 99L)), true);
        assertEquals(Collections.singletonList(10L), result);
    }

    @Test
    public void fetchLimitMatchesIos() {
        assertEquals(100, SupportCommonGroupsRules.LIMIT);
    }
}
