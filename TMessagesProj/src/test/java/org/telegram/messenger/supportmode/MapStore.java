package org.telegram.messenger.supportmode;

import java.util.HashMap;
import java.util.Map;

final class MapStore implements SupportSettings.Store {

    final Map<String, Object> values = new HashMap<>();

    @Override
    public boolean getBoolean(String key, boolean defaultValue) {
        final Boolean value = (Boolean) values.get(key);
        return value == null ? defaultValue : value;
    }

    @Override
    public int getInt(String key, int defaultValue) {
        final Integer value = (Integer) values.get(key);
        return value == null ? defaultValue : value;
    }

    @Override
    public String getString(String key, String defaultValue) {
        final String value = (String) values.get(key);
        return value == null ? defaultValue : value;
    }

    @Override
    public void putBoolean(String key, boolean value) {
        values.put(key, value);
    }

    @Override
    public void putInt(String key, int value) {
        values.put(key, value);
    }

    @Override
    public void putString(String key, String value) {
        values.put(key, value);
    }
}
