package org.telegram.ui.supportmode;

import static org.telegram.messenger.LocaleController.getString;

import org.telegram.messenger.R;
import org.telegram.messenger.supportmode.SupportKeyCombo;
import org.telegram.messenger.supportmode.SupportKeyLabel;
import org.telegram.messenger.supportmode.SupportShortcutAction;

import java.util.List;

final class SupportShortcutTexts {

    private SupportShortcutTexts() {
    }

    static String title(SupportShortcutAction action) {
        switch (action) {
            case PREVIOUS_CHAT:
                return getString(R.string.SupportShortcutsPreviousChat);
            case NEXT_CHAT:
                return getString(R.string.SupportShortcutsNextChat);
            case PREVIOUS_OPENED_CHAT:
                return getString(R.string.SupportShortcutsPreviousOpenedChat);
            case NEXT_OPENED_CHAT:
                return getString(R.string.SupportShortcutsNextOpenedChat);
            case MUTE_CHAT:
                return getString(R.string.SupportShortcutsMuteChat);
            case SEND_AND_STAY:
                return getString(R.string.SupportShortcutsSendAndStay);
            case CLOSE_CHAT:
                return getString(R.string.SupportShortcutsCloseChat);
            case RELOAD_TEMPLATES:
                return getString(R.string.SupportTemplatesReload);
            case SHOW_CURRENT_CHAT:
                return getString(R.string.SupportShortcutsShowCurrentChat);
            default:
                return getString(R.string.SupportShortcutsOpenAbuseBot);
        }
    }

    static String combo(SupportKeyCombo combo) {
        return SupportKeyLabel.of(combo, escape(), space());
    }

    static String combos(List<SupportKeyCombo> combos) {
        if (combos.isEmpty()) {
            return getString(R.string.SupportShortcutsNone);
        }
        return SupportKeyLabel.of(combos, escape(), space());
    }

    private static String escape() {
        return getString(R.string.SupportShortcutsKeyEscape);
    }

    private static String space() {
        return getString(R.string.SupportShortcutsKeySpace);
    }
}
