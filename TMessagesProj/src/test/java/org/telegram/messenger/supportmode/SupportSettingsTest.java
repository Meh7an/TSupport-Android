package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class SupportSettingsTest {

    @Test
    public void emptyStoreGivesIosDefaults() {
        final SupportSettings settings = new SupportSettings(new MapStore(), null);

        assertEquals(SupportSettings.SwitchBehavior.NEXT, settings.getSwitchBehavior());
        assertFalse(settings.isSendAllSilently());
        assertTrue(settings.isHideKeyboardOnSwitch());
        assertFalse(settings.isSwipeToNextChat());
        assertTrue(settings.isFixChatsOrder());
        assertFalse(settings.isHideChatsWithoutIncomingMessages());
        assertFalse(settings.isAutomaticMediaDownload());
        assertFalse(settings.isHideProfilePhotos());
        assertFalse(settings.isInAppNotifications());
        assertTrue(settings.isTrailingTags());
        assertTrue(settings.isCollapseMiddleTags());
        assertEquals(SupportSettings.ChatListBeside.OFF, settings.getChatListBeside());
        assertEquals(604800, settings.getChatLoadPeriod());
        assertEquals("", settings.getShortcutOverrides());
        assertTrue(settings.isTemplatesAutocomplete());
        assertFalse(settings.isAllSearchResults());
    }

    @Test
    public void storedKeysUseIosNames() {
        final MapStore store = new MapStore();
        final SupportSettings settings = new SupportSettings(store, null);

        settings.setSendAllSilently(true);
        settings.setSwitchBehavior(SupportSettings.SwitchBehavior.PREVIOUS);
        settings.setChatListBeside(SupportSettings.ChatListBeside.LANDSCAPE);
        settings.setChatLoadPeriod(SupportSettings.ALL_CHATS_LOAD_PERIOD);

        assertEquals(true, store.values.get("sendAllSilently"));
        assertEquals(2, store.values.get("switchBehavior"));
        assertEquals(1, store.values.get("chatListBeside"));
        assertEquals(0, store.values.get("chatLoadPeriod"));
    }

    @Test
    public void missingKeysFallBackWhileOthersAreRead() {
        final MapStore store = new MapStore();
        store.values.put("sendAllSilently", true);
        store.values.put("chatLoadPeriod", 86400);
        final SupportSettings settings = new SupportSettings(store, null);

        assertTrue(settings.isSendAllSilently());
        assertEquals(86400, settings.getChatLoadPeriod());
        assertTrue(settings.isFixChatsOrder());
        assertEquals(SupportSettings.SwitchBehavior.NEXT, settings.getSwitchBehavior());
    }

    @Test
    public void unknownEnumValuesFallBackToDefaults() {
        final MapStore store = new MapStore();
        store.values.put("switchBehavior", 7);
        store.values.put("chatListBeside", -1);
        final SupportSettings settings = new SupportSettings(store, null);

        assertEquals(SupportSettings.SwitchBehavior.NEXT, settings.getSwitchBehavior());
        assertEquals(SupportSettings.ChatListBeside.OFF, settings.getChatListBeside());
    }

    @Test
    public void wronglyTypedValuesFallBackToDefaults() {
        final MapStore store = new MapStore();
        store.values.put("sendAllSilently", "yes");
        store.values.put("chatLoadPeriod", true);
        store.values.put("shortcutOverrides", 3);
        final SupportSettings settings = new SupportSettings(store, null);

        assertFalse(settings.isSendAllSilently());
        assertEquals(604800, settings.getChatLoadPeriod());
        assertEquals("", settings.getShortcutOverrides());
    }

    @Test
    public void everyWriteNotifiesWithItsKey() {
        final List<String> changed = new ArrayList<>();
        final SupportSettings settings = new SupportSettings(new MapStore(), changed::add);

        settings.setSendAllSilently(true);
        settings.setSwitchBehavior(SupportSettings.SwitchBehavior.NONE);

        assertEquals(2, changed.size());
        assertEquals("sendAllSilently", changed.get(0));
        assertEquals("switchBehavior", changed.get(1));
    }
}
