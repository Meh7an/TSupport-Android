package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportMainTabsTest {

    private static final int[] ALL_TABS = {
        SupportMainTabs.TAB_CHATS, SupportMainTabs.TAB_NEWS, SupportMainTabs.TAB_CONTACTS,
        SupportMainTabs.TAB_SETTINGS, SupportMainTabs.TAB_CALLS, SupportMainTabs.TAB_PROFILE
    };

    private static final boolean[] BOTH = {false, true};

    @Test
    public void tabIdsMatchTheMainTabsIndices() {
        assertEquals(0, SupportMainTabs.TAB_CHATS);
        assertEquals(1, SupportMainTabs.TAB_NEWS);
        assertEquals(2, SupportMainTabs.TAB_CONTACTS);
        assertEquals(3, SupportMainTabs.TAB_SETTINGS);
        assertEquals(4, SupportMainTabs.TAB_CALLS);
        assertEquals(5, SupportMainTabs.TAB_PROFILE);
    }

    @Test
    public void ordinaryAccountKeepsFourPagesWithStockPositions() {
        assertEquals(4, SupportMainTabs.pageCount(false));
        for (int position = 0; position < 4; position++) {
            assertEquals(position, SupportMainTabs.stockPosition(false, position));
            assertEquals(position, SupportMainTabs.pagerPosition(false, position));
        }
    }

    @Test
    public void ordinaryAccountShowsSettingsOrCallsByTheCallsTabSetting() {
        for (boolean showNewsTab : BOTH) {
            assertTrue(SupportMainTabs.showsTab(false, showNewsTab, false, SupportMainTabs.TAB_SETTINGS));
            assertFalse(SupportMainTabs.showsTab(false, showNewsTab, false, SupportMainTabs.TAB_CALLS));
            assertFalse(SupportMainTabs.showsTab(false, showNewsTab, true, SupportMainTabs.TAB_SETTINGS));
            assertTrue(SupportMainTabs.showsTab(false, showNewsTab, true, SupportMainTabs.TAB_CALLS));
        }
        assertFalse(SupportMainTabs.showsCallsPage(false, false));
        assertTrue(SupportMainTabs.showsCallsPage(false, true));
    }

    @Test
    public void ordinaryAccountShowsNewsOrContacts() {
        for (boolean showCallsTab : BOTH) {
            assertFalse(SupportMainTabs.showsTab(false, false, showCallsTab, SupportMainTabs.TAB_NEWS));
            assertTrue(SupportMainTabs.showsTab(false, false, showCallsTab, SupportMainTabs.TAB_CONTACTS));
            assertTrue(SupportMainTabs.showsTab(false, true, showCallsTab, SupportMainTabs.TAB_NEWS));
            assertFalse(SupportMainTabs.showsTab(false, true, showCallsTab, SupportMainTabs.TAB_CONTACTS));
        }
    }

    @Test
    public void ordinaryAccountAlwaysShowsChatsAndProfile() {
        for (boolean showNewsTab : BOTH) {
            for (boolean showCallsTab : BOTH) {
                assertTrue(SupportMainTabs.showsTab(false, showNewsTab, showCallsTab, SupportMainTabs.TAB_CHATS));
                assertTrue(SupportMainTabs.showsTab(false, showNewsTab, showCallsTab, SupportMainTabs.TAB_PROFILE));
            }
        }
    }

    @Test
    public void supportAccountHasChatsThenSettingsOnly() {
        assertEquals(2, SupportMainTabs.pageCount(true));
        assertEquals(0, SupportMainTabs.stockPosition(true, 0));
        assertEquals(2, SupportMainTabs.stockPosition(true, 1));
    }

    @Test
    public void supportPagerCannotReachPagesPastSettings() {
        assertEquals(SupportMainTabs.NO_POSITION, SupportMainTabs.stockPosition(true, -1));
        assertEquals(SupportMainTabs.NO_POSITION, SupportMainTabs.stockPosition(true, 2));
        assertEquals(SupportMainTabs.NO_POSITION, SupportMainTabs.stockPosition(true, 3));
    }

    @Test
    public void supportMapsStockPositionsOfHiddenPagesToNoPosition() {
        assertEquals(0, SupportMainTabs.pagerPosition(true, 0));
        assertEquals(SupportMainTabs.NO_POSITION, SupportMainTabs.pagerPosition(true, 1));
        assertEquals(1, SupportMainTabs.pagerPosition(true, 2));
        assertEquals(SupportMainTabs.NO_POSITION, SupportMainTabs.pagerPosition(true, 3));
        assertEquals(SupportMainTabs.NO_POSITION, SupportMainTabs.pagerPosition(true, SupportMainTabs.NO_POSITION));
    }

    @Test
    public void supportPagerAndStockPositionsRoundTrip() {
        for (int position = 0; position < SupportMainTabs.pageCount(true); position++) {
            assertEquals(position, SupportMainTabs.pagerPosition(true, SupportMainTabs.stockPosition(true, position)));
        }
    }

    @Test
    public void supportForcesChatsAndSettingsWhateverTheOtherTabs() {
        for (boolean showNewsTab : BOTH) {
            for (boolean showCallsTab : BOTH) {
                assertFalse(SupportMainTabs.showsCallsPage(true, showCallsTab));
                assertTrue(SupportMainTabs.showsTab(true, showNewsTab, showCallsTab, SupportMainTabs.TAB_CHATS));
                assertTrue(SupportMainTabs.showsTab(true, showNewsTab, showCallsTab, SupportMainTabs.TAB_SETTINGS));
                assertFalse(SupportMainTabs.showsTab(true, showNewsTab, showCallsTab, SupportMainTabs.TAB_NEWS));
                assertFalse(SupportMainTabs.showsTab(true, showNewsTab, showCallsTab, SupportMainTabs.TAB_CONTACTS));
                assertFalse(SupportMainTabs.showsTab(true, showNewsTab, showCallsTab, SupportMainTabs.TAB_CALLS));
                assertFalse(SupportMainTabs.showsTab(true, showNewsTab, showCallsTab, SupportMainTabs.TAB_PROFILE));
            }
        }
    }

    @Test
    public void exactlyTwoTabsShowOnSupport() {
        for (boolean showNewsTab : BOTH) {
            for (boolean showCallsTab : BOTH) {
                int shown = 0;
                for (int tab : ALL_TABS) {
                    if (SupportMainTabs.showsTab(true, showNewsTab, showCallsTab, tab)) {
                        shown++;
                    }
                }
                assertEquals(SupportMainTabs.pageCount(true), shown);
            }
        }
    }

    @Test
    public void unknownTabIsHidden() {
        assertFalse(SupportMainTabs.showsTab(false, false, false, 6));
        assertFalse(SupportMainTabs.showsTab(true, false, false, -1));
    }
}
