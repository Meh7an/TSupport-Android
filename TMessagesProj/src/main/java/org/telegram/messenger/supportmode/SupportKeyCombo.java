package org.telegram.messenger.supportmode;

import java.util.Arrays;
import java.util.List;

public final class SupportKeyCombo {

    public static final int SHIFT = 1;
    public static final int CONTROL = 1 << 1;
    public static final int ALT = 1 << 2;
    public static final int META = 1 << 3;
    public static final int ALL_MODIFIERS = SHIFT | CONTROL | ALT | META;

    public static final String RETURN = "\r";
    public static final String TAB = "\t";
    public static final String ESCAPE = "Escape";
    public static final String SPACE = " ";
    public static final String UP = "Up";
    public static final String DOWN = "Down";
    public static final String LEFT = "Left";
    public static final String RIGHT = "Right";

    private static final int HOLDING_MODIFIERS = CONTROL | ALT | META;
    private static final List<String> CONTROL_RESERVED = Arrays.asList(
        "A", "B", "C", "E", "I", "K", "U", "V", "X", "Z", RETURN
    );
    private static final List<String> CONTROL_SHIFT_RESERVED = Arrays.asList("P", "S", "V", "Z");

    public final String key;
    public final int modifiers;

    public SupportKeyCombo(String key, int modifiers) {
        this.key = key;
        this.modifiers = modifiers & ALL_MODIFIERS;
    }

    public boolean isFunctionKey() {
        if (key.length() < 2 || key.charAt(0) != 'F') {
            return false;
        }
        for (int i = 1; i < key.length(); i++) {
            if (key.charAt(i) < '0' || key.charAt(i) > '9') {
                return false;
            }
        }
        return true;
    }

    public boolean standsAlone() {
        return ESCAPE.equals(key) || isFunctionKey() || (modifiers & HOLDING_MODIFIERS) != 0;
    }

    public boolean isReservedByApp() {
        switch (modifiers) {
            case 0:
                return TAB.equals(key) || RETURN.equals(key);
            case CONTROL:
                return CONTROL_RESERVED.contains(key);
            case CONTROL | SHIFT:
                return CONTROL_SHIFT_RESERVED.contains(key);
            default:
                return false;
        }
    }

    public boolean isFormatKey() {
        return modifiers == (CONTROL | SHIFT) && ("X".equals(key) || "M".equals(key));
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof SupportKeyCombo)) {
            return false;
        }
        final SupportKeyCombo combo = (SupportKeyCombo) other;
        return modifiers == combo.modifiers && key.equals(combo.key);
    }

    @Override
    public int hashCode() {
        return key.hashCode() * 31 + modifiers;
    }

    @Override
    public String toString() {
        return modifiers + "+" + key;
    }
}
