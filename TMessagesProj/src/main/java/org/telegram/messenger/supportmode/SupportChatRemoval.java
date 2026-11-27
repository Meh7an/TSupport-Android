package org.telegram.messenger.supportmode;

import android.text.TextUtils;

import org.telegram.SQLite.SQLiteCursor;
import org.telegram.SQLite.SQLiteDatabase;
import org.telegram.messenger.ApplicationLoader;
import org.telegram.messenger.BaseController;

import java.util.ArrayList;
import java.util.HashSet;

final class SupportChatRemoval extends BaseController {

    private static final String[] DID_TABLES = {
        "dialogs",
        "channel_users_v2"
    };
    private static final String[] UID_TABLES = {
        "chat_pinned_v2",
        "chat_pinned_count",
        "messages_v2",
        "widget_state",
        "widget_heights",
        "messages_topics",
        "bot_keyboard",
        "bot_keyboard_topics",
        "media_counts_v2",
        "media_v4",
        "messages_holes",
        "media_holes_v2",
        "user_settings"
    };

    SupportChatRemoval(int accountNum) {
        super(accountNum);
    }

    HashSet<Long> unsentAmong(ArrayList<Long> dialogIds) throws Exception {
        final HashSet<Long> result = new HashSet<>();
        if (dialogIds.isEmpty()) {
            return result;
        }
        final SQLiteDatabase database = getMessagesStorage().getDatabase();
        final SQLiteCursor cursor = database.queryFinalized("SELECT DISTINCT uid FROM messages_v2"
            + " WHERE uid IN (" + TextUtils.join(",", dialogIds) + ") AND send_state != 0");
        try {
            while (cursor.next()) {
                result.add(cursor.longValue(0));
            }
        } finally {
            cursor.dispose();
        }
        return result;
    }

    void remove(ArrayList<Long> dialogIds) throws Exception {
        if (dialogIds.isEmpty()) {
            return;
        }
        final String ids = TextUtils.join(",", dialogIds);
        final SQLiteDatabase database = getMessagesStorage().getDatabase();
        database.beginTransaction();
        try {
            for (final String table : DID_TABLES) {
                database.executeFast("DELETE FROM " + table + " WHERE did IN (" + ids + ")")
                    .stepThis().dispose();
            }
            for (final String table : UID_TABLES) {
                database.executeFast("DELETE FROM " + table + " WHERE uid IN (" + ids + ")")
                    .stepThis().dispose();
            }
        } finally {
            database.commitTransaction();
        }
        for (int i = 0, size = dialogIds.size(); i < size; i++) {
            getMediaDataController().clearBotKeyboard(dialogIds.get(i));
        }
    }

    long databaseSize() {
        return getMessagesStorage().getDatabaseSize();
    }

    long freeSpace() {
        return ApplicationLoader.getFilesDirFixed().getUsableSpace();
    }

    void vacuum() throws Exception {
        final SQLiteDatabase database = getMessagesStorage().getDatabase();
        database.executeFast("PRAGMA temp_store = FILE").stepThis().dispose();
        try {
            database.executeFast("VACUUM").stepThis().dispose();
            database.executeFast("PRAGMA wal_checkpoint(TRUNCATE)").stepThis().dispose();
        } finally {
            database.executeFast("PRAGMA temp_store = MEMORY").stepThis().dispose();
        }
    }
}
