package org.telegram.messenger.supportmode;

import java.util.List;
import java.util.function.Predicate;

public final class SupportTrimRules {

    public static final String SUPPORT_COUNTRY = "YL";

    private static final int SETTINGS_STARS = 12;
    private static final int SETTINGS_TON = 13;
    private static final int SETTINGS_SEND_GIFT = 16;
    private static final int SETTINGS_ASK_QUESTION = 17;
    private static final int SETTINGS_WALLET = 25;

    private static final int SEARCH_CALL_SETTINGS = 5;
    private static final int SEARCH_IN_APP_NOTIFICATIONS = 7;
    private static final int SEARCH_CONTACT_JOINED = 8;
    private static final int SEARCH_CLEAR_PAYMENT_INFO = 113;
    private static final int SEARCH_DELETE_SYNCED_CONTACTS = 115;
    private static final int SEARCH_SYNC_CONTACTS = 116;
    private static final int SEARCH_SUGGEST_CONTACTS = 117;
    private static final int SEARCH_MAP_PREVIEW_PROVIDER = 118;
    private static final int SEARCH_SECRET_LINK_PREVIEWS = 119;
    private static final int SEARCH_AUTO_DOWNLOAD = 207;
    private static final int SEARCH_AUTO_DOWNLOAD_MOBILE = 208;
    private static final int SEARCH_AUTO_DOWNLOAD_WIFI = 209;
    private static final int SEARCH_AUTO_DOWNLOAD_ROAMING = 210;
    private static final int SEARCH_AUTO_DOWNLOAD_RESET = 211;
    private static final int SEARCH_ASK_QUESTION = 402;
    private static final int SEARCH_EDIT_NAME = 500;
    private static final int SEARCH_CHANGE_PHONE_NUMBER = 501;

    private static final int[] HIDDEN_SETTINGS_ROWS = {
        SETTINGS_STARS, SETTINGS_TON, SETTINGS_SEND_GIFT, SETTINGS_ASK_QUESTION, SETTINGS_WALLET
    };

    private static final int[] HIDDEN_SEARCH_RESULTS = {
        SEARCH_CALL_SETTINGS, SEARCH_CONTACT_JOINED, SEARCH_CLEAR_PAYMENT_INFO, SEARCH_DELETE_SYNCED_CONTACTS,
        SEARCH_SYNC_CONTACTS, SEARCH_SUGGEST_CONTACTS, SEARCH_MAP_PREVIEW_PROVIDER, SEARCH_SECRET_LINK_PREVIEWS,
        SEARCH_ASK_QUESTION, SEARCH_EDIT_NAME, SEARCH_CHANGE_PHONE_NUMBER, SEARCH_IN_APP_NOTIFICATIONS,
        SEARCH_AUTO_DOWNLOAD, SEARCH_AUTO_DOWNLOAD_MOBILE, SEARCH_AUTO_DOWNLOAD_WIFI, SEARCH_AUTO_DOWNLOAD_ROAMING,
        SEARCH_AUTO_DOWNLOAD_RESET
    };

    private SupportTrimRules() {
    }

    public static boolean hidesSettingsRow(int id) {
        return contains(HIDDEN_SETTINGS_ROWS, id);
    }

    public static boolean hidesSearchResult(int guid) {
        return contains(HIDDEN_SEARCH_RESULTS, guid);
    }

    public static boolean showsSupportCountryName(String countryShortName, CharSequence code, CharSequence number) {
        if (!SUPPORT_COUNTRY.equals(countryShortName)) {
            return false;
        }
        final StringBuilder digits = new StringBuilder();
        appendDigits(digits, code);
        appendDigits(digits, number);
        return SupportPhone.isSupportPhone(digits.toString());
    }

    public static <T> void dropRows(List<T> rows, Predicate<T> hidden, Predicate<T> isGap) {
        rows.removeIf(hidden);
        for (int i = rows.size() - 1; i > 0; i--) {
            if (isGap.test(rows.get(i)) && isGap.test(rows.get(i - 1))) {
                rows.remove(i);
            }
        }
    }

    private static void appendDigits(StringBuilder digits, CharSequence text) {
        if (text == null) {
            return;
        }
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            if (c >= '0' && c <= '9') {
                digits.append(c);
            }
        }
    }

    private static boolean contains(int[] values, int value) {
        for (int candidate : values) {
            if (candidate == value) {
                return true;
            }
        }
        return false;
    }
}
