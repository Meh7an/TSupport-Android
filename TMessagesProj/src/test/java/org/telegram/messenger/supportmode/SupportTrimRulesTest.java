package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class SupportTrimRulesTest {

    @Test
    public void walletStarsTonGiftAndAskAQuestionRowsAreHidden() {
        for (int id : new int[]{12, 13, 16, 17, 25}) {
            assertTrue(String.valueOf(id), SupportTrimRules.hidesSettingsRow(id));
        }
    }

    @Test
    public void otherSettingsRowsStay() {
        for (int id : new int[]{1, 2, 3, 5, 6, 7, 8, 9, 10, 11, 15, 18, 19, 23, 28}) {
            assertFalse(String.valueOf(id), SupportTrimRules.hidesSettingsRow(id));
        }
    }

    @Test
    public void profileEditCallsContactJoinedDataItemsAndAskAQuestionLeaveSearch() {
        for (int guid : new int[]{500, 501, 5, 8, 113, 115, 116, 117, 118, 119, 402}) {
            assertTrue(String.valueOf(guid), SupportTrimRules.hidesSearchResult(guid));
        }
    }

    @Test
    public void inAppNotificationsAndAutoDownloadLeaveSearch() {
        for (int guid : new int[]{7, 207, 208, 209, 210, 211}) {
            assertTrue(String.valueOf(guid), SupportTrimRules.hidesSearchResult(guid));
        }
    }

    @Test
    public void addAccountPrivacyCallsDataCallItemsAndSupportResultsStayInSearch() {
        for (int guid : new int[]{502, 1, 106, 122, 121, 217, 218, 219, 111, 403, 404, 4240, 4253, 4254, 4255, 206, 212}) {
            assertFalse(String.valueOf(guid), SupportTrimRules.hidesSearchResult(guid));
        }
    }

    @Test
    public void supportNumberInYLandShowsSupportCountryName() {
        assertTrue(SupportTrimRules.showsSupportCountryName("YL", "42", "41234"));
        assertTrue(SupportTrimRules.showsSupportCountryName("YL", "42", "4"));
        assertTrue(SupportTrimRules.showsSupportCountryName("YL", "424", ""));
    }

    @Test
    public void spacesAndOtherFormattingInTheNumberAreIgnored() {
        assertTrue(SupportTrimRules.showsSupportCountryName("YL", "+42", " 4 12-34"));
    }

    @Test
    public void otherNumbersOrCountriesKeepTheirName() {
        assertFalse(SupportTrimRules.showsSupportCountryName("YL", "42", "01234"));
        assertFalse(SupportTrimRules.showsSupportCountryName("YL", "42", ""));
        assertFalse(SupportTrimRules.showsSupportCountryName("YL", "42", null));
        assertFalse(SupportTrimRules.showsSupportCountryName("YL", null, null));
        assertFalse(SupportTrimRules.showsSupportCountryName("US", "42", "41234"));
        assertFalse(SupportTrimRules.showsSupportCountryName(null, "42", "41234"));
    }

    @Test
    public void dropRowsRemovesHiddenRowsAndTheGapsTheyLeaveDoubled() {
        final List<String> rows = new ArrayList<>(Arrays.asList(
            "top", "header", "account", "-", "wallet", "-", "chat", "-", "wallet", "-", "premium", "stars", "-", "help", "ask", "faq", "version"
        ));
        SupportTrimRules.dropRows(rows, r -> r.equals("wallet") || r.equals("stars") || r.equals("ask"), r -> r.equals("-") || r.equals("top") || r.equals("version"));
        assertEquals(Arrays.asList("top", "header", "account", "-", "chat", "-", "premium", "-", "help", "faq", "version"), rows);
    }

    @Test
    public void dropRowsRemovesAGapLeftRightAfterTheTopView() {
        final List<String> rows = new ArrayList<>(Arrays.asList("top", "wallet", "-", "chat", "version"));
        SupportTrimRules.dropRows(rows, r -> r.equals("wallet"), r -> r.equals("-") || r.equals("top") || r.equals("version"));
        assertEquals(Arrays.asList("top", "chat", "version"), rows);
    }

    @Test
    public void dropRowsKeepsAListWithNothingHidden() {
        final List<String> rows = new ArrayList<>(Arrays.asList("top", "chat", "-", "faq", "version"));
        SupportTrimRules.dropRows(rows, r -> false, r -> r.equals("-") || r.equals("top") || r.equals("version"));
        assertEquals(Arrays.asList("top", "chat", "-", "faq", "version"), rows);
    }
}
