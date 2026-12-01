package org.telegram.messenger.supportmode;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public enum SupportShortcutAction {

    PREVIOUS_CHAT("previousChat", Scope.EVERYWHERE,
        combo(SupportKeyCombo.UP, SupportKeyCombo.ALT)),
    NEXT_CHAT("nextChat", Scope.EVERYWHERE,
        combo(SupportKeyCombo.DOWN, SupportKeyCombo.ALT)),
    PREVIOUS_OPENED_CHAT("previousOpenedChat", Scope.EVERYWHERE,
        controlShift("X")),
    NEXT_OPENED_CHAT("nextOpenedChat", Scope.EVERYWHERE,
        controlShift("C")),
    MUTE_CHAT("muteChat", Scope.CHAT,
        controlShift("M")),
    SEND_AND_STAY("sendAndStay", Scope.CHAT,
        controlShift(SupportKeyCombo.RETURN)),
    CLOSE_CHAT("closeChat", Scope.CHAT,
        combo(SupportKeyCombo.ESCAPE, 0)),
    RELOAD_TEMPLATES("reloadTemplates", Scope.EVERYWHERE,
        combo("F5", 0), controlShift("R")),
    SHOW_CURRENT_CHAT("showCurrentChat", Scope.CHAT_LIST,
        controlShift("L")),
    OPEN_ABUSE_BOT("openAbuseBot", Scope.CHAT_LIST,
        controlShift("A"));

    public static final int MAX_COMBOS = 2;

    public enum Scope {
        CHAT,
        CHAT_LIST,
        EVERYWHERE;

        public boolean overlaps(Scope other) {
            return this == EVERYWHERE || other == EVERYWHERE || this == other;
        }
    }

    public final String id;
    public final Scope scope;
    public final List<SupportKeyCombo> defaultCombos;

    SupportShortcutAction(String id, Scope scope, SupportKeyCombo... defaults) {
        this.id = id;
        this.scope = scope;
        this.defaultCombos = Collections.unmodifiableList(Arrays.asList(defaults));
    }

    public static SupportShortcutAction fromId(String id) {
        for (SupportShortcutAction action : values()) {
            if (action.id.equals(id)) {
                return action;
            }
        }
        return null;
    }

    private static SupportKeyCombo combo(String key, int modifiers) {
        return new SupportKeyCombo(key, modifiers);
    }

    private static SupportKeyCombo controlShift(String key) {
        return new SupportKeyCombo(key, SupportKeyCombo.CONTROL | SupportKeyCombo.SHIFT);
    }
}
