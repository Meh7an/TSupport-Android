package org.telegram.messenger.supportmode;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import org.telegram.messenger.ApplicationLoader;

import java.io.File;

final class SupportSettingsPreferences implements SupportSettings.Store {

    private static final String FILE_PREFIX = "supportconfig";

    private final SharedPreferences preferences;

    SupportSettingsPreferences(int account) {
        preferences = ApplicationLoader.applicationContext.getSharedPreferences(fileName(account), Context.MODE_PRIVATE);
    }

    static void delete(int account) {
        final Context context = ApplicationLoader.applicationContext;
        final String name = fileName(account);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            context.deleteSharedPreferences(name);
        } else if (new File(context.getApplicationInfo().dataDir, "shared_prefs/" + name + ".xml").exists()) {
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit();
        }
    }

    private static String fileName(int account) {
        return FILE_PREFIX + account;
    }

    void clear() {
        preferences.edit().clear().commit();
    }

    @Override
    public boolean getBoolean(String key, boolean defaultValue) {
        return preferences.getBoolean(key, defaultValue);
    }

    @Override
    public int getInt(String key, int defaultValue) {
        return preferences.getInt(key, defaultValue);
    }

    @Override
    public String getString(String key, String defaultValue) {
        return preferences.getString(key, defaultValue);
    }

    @Override
    public void putBoolean(String key, boolean value) {
        preferences.edit().putBoolean(key, value).apply();
    }

    @Override
    public void putInt(String key, int value) {
        preferences.edit().putInt(key, value).apply();
    }

    @Override
    public void putString(String key, String value) {
        preferences.edit().putString(key, value).apply();
    }
}
