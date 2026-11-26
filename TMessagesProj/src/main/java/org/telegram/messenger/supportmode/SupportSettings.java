package org.telegram.messenger.supportmode;

public final class SupportSettings {

    public interface Store {
        boolean getBoolean(String key, boolean defaultValue);

        int getInt(String key, int defaultValue);

        String getString(String key, String defaultValue);

        void putBoolean(String key, boolean value);

        void putInt(String key, int value);

        void putString(String key, String value);
    }

    public interface Listener {
        void onChanged(String key);
    }

    public enum SwitchBehavior {
        NONE(0),
        NEXT(1),
        PREVIOUS(2);

        public final int value;

        SwitchBehavior(int value) {
            this.value = value;
        }

        static SwitchBehavior fromValue(int value, SwitchBehavior fallback) {
            for (SwitchBehavior behavior : values()) {
                if (behavior.value == value) {
                    return behavior;
                }
            }
            return fallback;
        }
    }

    public enum ChatListBeside {
        OFF(0),
        LANDSCAPE(1),
        EVERYWHERE(2);

        public final int value;

        ChatListBeside(int value) {
            this.value = value;
        }

        static ChatListBeside fromValue(int value, ChatListBeside fallback) {
            for (ChatListBeside beside : values()) {
                if (beside.value == value) {
                    return beside;
                }
            }
            return fallback;
        }
    }

    public static final String KEY_SWITCH_BEHAVIOR = "switchBehavior";
    public static final String KEY_FIX_CHATS_ORDER = "fixChatsOrder";
    public static final String KEY_TEMPLATES_AUTOCOMPLETE = "templatesAutocomplete";
    public static final String KEY_CHAT_LOAD_PERIOD = "chatLoadPeriod";
    public static final String KEY_ALL_SEARCH_RESULTS = "allSearchResults";
    public static final String KEY_SEND_ALL_SILENTLY = "sendAllSilently";
    public static final String KEY_AUTOMATIC_MEDIA_DOWNLOAD = "automaticMediaDownload";
    public static final String KEY_IN_APP_NOTIFICATIONS = "inAppNotifications";
    public static final String KEY_CHAT_LIST_BESIDE = "chatListBeside";
    public static final String KEY_SHORTCUT_OVERRIDES = "shortcutOverrides";
    public static final String KEY_TRAILING_TAGS = "trailingTags";
    public static final String KEY_COLLAPSE_MIDDLE_TAGS = "collapseMiddleTags";
    public static final String KEY_HIDE_PROFILE_PHOTOS = "hideProfilePhotos";
    public static final String KEY_HIDE_KEYBOARD_ON_SWITCH = "hideKeyboardOnSwitch";
    public static final String KEY_SWIPE_TO_NEXT_CHAT = "swipeToNextChat";
    public static final String KEY_HIDE_CHATS_WITHOUT_INCOMING_MESSAGES = "hideChatsWithoutIncomingMessages";

    public static final int ALL_CHATS_LOAD_PERIOD = 0;

    public static final SwitchBehavior DEFAULT_SWITCH_BEHAVIOR = SwitchBehavior.NEXT;
    public static final boolean DEFAULT_FIX_CHATS_ORDER = true;
    public static final boolean DEFAULT_TEMPLATES_AUTOCOMPLETE = true;
    public static final int DEFAULT_CHAT_LOAD_PERIOD = 7 * 24 * 60 * 60;
    public static final boolean DEFAULT_ALL_SEARCH_RESULTS = false;
    public static final boolean DEFAULT_SEND_ALL_SILENTLY = false;
    public static final boolean DEFAULT_AUTOMATIC_MEDIA_DOWNLOAD = false;
    public static final boolean DEFAULT_IN_APP_NOTIFICATIONS = false;
    public static final ChatListBeside DEFAULT_CHAT_LIST_BESIDE = ChatListBeside.OFF;
    public static final String DEFAULT_SHORTCUT_OVERRIDES = "";
    public static final boolean DEFAULT_TRAILING_TAGS = true;
    public static final boolean DEFAULT_COLLAPSE_MIDDLE_TAGS = true;
    public static final boolean DEFAULT_HIDE_PROFILE_PHOTOS = false;
    public static final boolean DEFAULT_HIDE_KEYBOARD_ON_SWITCH = true;
    public static final boolean DEFAULT_SWIPE_TO_NEXT_CHAT = false;
    public static final boolean DEFAULT_HIDE_CHATS_WITHOUT_INCOMING_MESSAGES = false;

    private final Store store;
    private final Listener listener;

    public SupportSettings(Store store, Listener listener) {
        this.store = store;
        this.listener = listener;
    }

    public SwitchBehavior getSwitchBehavior() {
        return SwitchBehavior.fromValue(readInt(KEY_SWITCH_BEHAVIOR, DEFAULT_SWITCH_BEHAVIOR.value), DEFAULT_SWITCH_BEHAVIOR);
    }

    public void setSwitchBehavior(SwitchBehavior value) {
        writeInt(KEY_SWITCH_BEHAVIOR, value.value);
    }

    public boolean isFixChatsOrder() {
        return readBoolean(KEY_FIX_CHATS_ORDER, DEFAULT_FIX_CHATS_ORDER);
    }

    public void setFixChatsOrder(boolean value) {
        writeBoolean(KEY_FIX_CHATS_ORDER, value);
    }

    public boolean isTemplatesAutocomplete() {
        return readBoolean(KEY_TEMPLATES_AUTOCOMPLETE, DEFAULT_TEMPLATES_AUTOCOMPLETE);
    }

    public void setTemplatesAutocomplete(boolean value) {
        writeBoolean(KEY_TEMPLATES_AUTOCOMPLETE, value);
    }

    public int getChatLoadPeriod() {
        return readInt(KEY_CHAT_LOAD_PERIOD, DEFAULT_CHAT_LOAD_PERIOD);
    }

    public void setChatLoadPeriod(int seconds) {
        writeInt(KEY_CHAT_LOAD_PERIOD, seconds);
    }

    public boolean isAllSearchResults() {
        return readBoolean(KEY_ALL_SEARCH_RESULTS, DEFAULT_ALL_SEARCH_RESULTS);
    }

    public void setAllSearchResults(boolean value) {
        writeBoolean(KEY_ALL_SEARCH_RESULTS, value);
    }

    public boolean isSendAllSilently() {
        return readBoolean(KEY_SEND_ALL_SILENTLY, DEFAULT_SEND_ALL_SILENTLY);
    }

    public void setSendAllSilently(boolean value) {
        writeBoolean(KEY_SEND_ALL_SILENTLY, value);
    }

    public boolean isAutomaticMediaDownload() {
        return readBoolean(KEY_AUTOMATIC_MEDIA_DOWNLOAD, DEFAULT_AUTOMATIC_MEDIA_DOWNLOAD);
    }

    public void setAutomaticMediaDownload(boolean value) {
        writeBoolean(KEY_AUTOMATIC_MEDIA_DOWNLOAD, value);
    }

    public boolean isInAppNotifications() {
        return readBoolean(KEY_IN_APP_NOTIFICATIONS, DEFAULT_IN_APP_NOTIFICATIONS);
    }

    public void setInAppNotifications(boolean value) {
        writeBoolean(KEY_IN_APP_NOTIFICATIONS, value);
    }

    public ChatListBeside getChatListBeside() {
        return ChatListBeside.fromValue(readInt(KEY_CHAT_LIST_BESIDE, DEFAULT_CHAT_LIST_BESIDE.value), DEFAULT_CHAT_LIST_BESIDE);
    }

    public void setChatListBeside(ChatListBeside value) {
        writeInt(KEY_CHAT_LIST_BESIDE, value.value);
    }

    public String getShortcutOverrides() {
        return readString(KEY_SHORTCUT_OVERRIDES, DEFAULT_SHORTCUT_OVERRIDES);
    }

    public void setShortcutOverrides(String encoded) {
        writeString(KEY_SHORTCUT_OVERRIDES, encoded == null ? DEFAULT_SHORTCUT_OVERRIDES : encoded);
    }

    public boolean isTrailingTags() {
        return readBoolean(KEY_TRAILING_TAGS, DEFAULT_TRAILING_TAGS);
    }

    public void setTrailingTags(boolean value) {
        writeBoolean(KEY_TRAILING_TAGS, value);
    }

    public boolean isCollapseMiddleTags() {
        return readBoolean(KEY_COLLAPSE_MIDDLE_TAGS, DEFAULT_COLLAPSE_MIDDLE_TAGS);
    }

    public void setCollapseMiddleTags(boolean value) {
        writeBoolean(KEY_COLLAPSE_MIDDLE_TAGS, value);
    }

    public boolean isHideProfilePhotos() {
        return readBoolean(KEY_HIDE_PROFILE_PHOTOS, DEFAULT_HIDE_PROFILE_PHOTOS);
    }

    public void setHideProfilePhotos(boolean value) {
        writeBoolean(KEY_HIDE_PROFILE_PHOTOS, value);
    }

    public boolean isHideKeyboardOnSwitch() {
        return readBoolean(KEY_HIDE_KEYBOARD_ON_SWITCH, DEFAULT_HIDE_KEYBOARD_ON_SWITCH);
    }

    public void setHideKeyboardOnSwitch(boolean value) {
        writeBoolean(KEY_HIDE_KEYBOARD_ON_SWITCH, value);
    }

    public boolean isSwipeToNextChat() {
        return readBoolean(KEY_SWIPE_TO_NEXT_CHAT, DEFAULT_SWIPE_TO_NEXT_CHAT);
    }

    public void setSwipeToNextChat(boolean value) {
        writeBoolean(KEY_SWIPE_TO_NEXT_CHAT, value);
    }

    public boolean isHideChatsWithoutIncomingMessages() {
        return readBoolean(KEY_HIDE_CHATS_WITHOUT_INCOMING_MESSAGES, DEFAULT_HIDE_CHATS_WITHOUT_INCOMING_MESSAGES);
    }

    public void setHideChatsWithoutIncomingMessages(boolean value) {
        writeBoolean(KEY_HIDE_CHATS_WITHOUT_INCOMING_MESSAGES, value);
    }

    private boolean readBoolean(String key, boolean defaultValue) {
        try {
            return store.getBoolean(key, defaultValue);
        } catch (ClassCastException e) {
            return defaultValue;
        }
    }

    private int readInt(String key, int defaultValue) {
        try {
            return store.getInt(key, defaultValue);
        } catch (ClassCastException e) {
            return defaultValue;
        }
    }

    private String readString(String key, String defaultValue) {
        try {
            final String value = store.getString(key, defaultValue);
            return value == null ? defaultValue : value;
        } catch (ClassCastException e) {
            return defaultValue;
        }
    }

    private void writeBoolean(String key, boolean value) {
        store.putBoolean(key, value);
        notifyChanged(key);
    }

    private void writeInt(String key, int value) {
        store.putInt(key, value);
        notifyChanged(key);
    }

    private void writeString(String key, String value) {
        store.putString(key, value);
        notifyChanged(key);
    }

    private void notifyChanged(String key) {
        if (listener != null) {
            listener.onChanged(key);
        }
    }
}
