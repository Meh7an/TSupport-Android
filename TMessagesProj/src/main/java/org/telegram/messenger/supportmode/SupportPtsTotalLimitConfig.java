package org.telegram.messenger.supportmode;

import android.content.SharedPreferences;

import org.telegram.messenger.MessagesController;
import org.telegram.tgnet.TLRPC;

import java.util.Objects;

final class SupportPtsTotalLimitConfig {

    private static final String KEY = "pts_total_limit";

    private SupportPtsTotalLimitConfig() {
    }

    static void store(int account, TLRPC.TL_jsonObject object) {
        final Double value = rawValue(object);
        final SharedPreferences preferences = MessagesController.getMainSettings(account);
        if (Objects.equals(value, load(preferences))) {
            return;
        }
        final SharedPreferences.Editor editor = preferences.edit();
        if (value == null) {
            editor.remove(KEY);
        } else {
            editor.putLong(KEY, Double.doubleToLongBits(value));
        }
        editor.apply();
    }

    static int configuredLimit(int account) {
        return SupportPtsTotalLimit.configured(load(MessagesController.getMainSettings(account)));
    }

    private static Double load(SharedPreferences preferences) {
        if (!preferences.contains(KEY)) {
            return null;
        }
        return Double.longBitsToDouble(preferences.getLong(KEY, 0));
    }

    private static Double rawValue(TLRPC.TL_jsonObject object) {
        if (object == null) {
            return null;
        }
        for (int i = 0, size = object.value.size(); i < size; i++) {
            final TLRPC.TL_jsonObjectValue entry = object.value.get(i);
            if (KEY.equals(entry.key)) {
                if (entry.value instanceof TLRPC.TL_jsonNumber) {
                    return ((TLRPC.TL_jsonNumber) entry.value).value;
                }
                return null;
            }
        }
        return null;
    }
}
