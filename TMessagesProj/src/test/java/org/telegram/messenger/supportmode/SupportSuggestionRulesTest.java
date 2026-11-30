package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

public class SupportSuggestionRulesTest {

    private static final String[] KEPT = {
        "VALIDATE_PASSWORD", "SETUP_PASSWORD", "SETUP_LOGIN_EMAIL", "SETUP_LOGIN_EMAIL_NOSKIP"
    };

    private static final String[] DROPPED = {
        "VALIDATE_PHONE_NUMBER", "AUTOARCHIVE_POPULAR", "NEWCOMER_TICKS", "PREMIUM_UPGRADE", "PREMIUM_ANNUAL",
        "PREMIUM_RESTORE", "PREMIUM_CHRISTMAS", "BIRTHDAY_SETUP", "BIRTHDAY_CONTACTS_TODAY", "PREMIUM_GRACE",
        "STARS_SUBSCRIPTION_LOW_BALANCE", "USERPIC_SETUP", "SETUP_PASSKEY", "WALLET_FIRST_INCOMING_TRANSFER"
    };

    @Test
    public void passwordAndLoginEmailSuggestionsAreKept() {
        for (String suggestion : KEPT) {
            assertTrue(suggestion, SupportSuggestionRules.keeps(suggestion));
        }
    }

    @Test
    public void everyOtherKnownSuggestionIsDropped() {
        for (String suggestion : DROPPED) {
            assertFalse(suggestion, SupportSuggestionRules.keeps(suggestion));
        }
    }

    @Test
    public void unknownLowercaseAndNullSuggestionsAreDropped() {
        assertFalse(SupportSuggestionRules.keeps("SOMETHING_NEW"));
        assertFalse(SupportSuggestionRules.keeps("validate_password"));
        assertFalse(SupportSuggestionRules.keeps(""));
        assertFalse(SupportSuggestionRules.keeps(null));
    }

    @Test
    public void trimLeavesOnlyKeptSuggestions() {
        final Set<String> suggestions = new HashSet<>(Arrays.asList(DROPPED));
        suggestions.addAll(Arrays.asList(KEPT));
        assertTrue(SupportSuggestionRules.trim(suggestions));
        assertEquals(new HashSet<>(Arrays.asList(KEPT)), suggestions);
    }

    @Test
    public void trimReportsNoChangeWhenNothingIsDropped() {
        final Set<String> suggestions = new HashSet<>(Arrays.asList("VALIDATE_PASSWORD", "SETUP_LOGIN_EMAIL"));
        assertFalse(SupportSuggestionRules.trim(suggestions));
        assertEquals(2, suggestions.size());
        assertFalse(SupportSuggestionRules.trim(new HashSet<>()));
        assertFalse(SupportSuggestionRules.trim(null));
    }
}
