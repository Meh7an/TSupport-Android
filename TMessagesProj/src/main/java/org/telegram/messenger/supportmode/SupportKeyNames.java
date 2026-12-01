package org.telegram.messenger.supportmode;

import android.view.KeyEvent;

import java.util.Locale;

public final class SupportKeyNames {

    private SupportKeyNames() {
    }

    public static int modifiers(int metaState) {
        int result = 0;
        if ((metaState & KeyEvent.META_SHIFT_ON) != 0) {
            result |= SupportKeyCombo.SHIFT;
        }
        if ((metaState & KeyEvent.META_CTRL_ON) != 0) {
            result |= SupportKeyCombo.CONTROL;
        }
        if ((metaState & KeyEvent.META_ALT_ON) != 0) {
            result |= SupportKeyCombo.ALT;
        }
        if ((metaState & KeyEvent.META_META_ON) != 0) {
            result |= SupportKeyCombo.META;
        }
        return result;
    }

    public static SupportKeyCombo combo(int keyCode, int metaState, int plainChar) {
        final String key = key(keyCode, plainChar);
        return key == null ? null : new SupportKeyCombo(key, modifiers(metaState));
    }

    static String key(int keyCode, int plainChar) {
        if (keyCode >= KeyEvent.KEYCODE_A && keyCode <= KeyEvent.KEYCODE_Z) {
            return String.valueOf((char) ('A' + keyCode - KeyEvent.KEYCODE_A));
        }
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            return String.valueOf((char) ('0' + keyCode - KeyEvent.KEYCODE_0));
        }
        if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
            return String.valueOf((char) ('0' + keyCode - KeyEvent.KEYCODE_NUMPAD_0));
        }
        if (keyCode >= KeyEvent.KEYCODE_F1 && keyCode <= KeyEvent.KEYCODE_F12) {
            return "F" + (1 + keyCode - KeyEvent.KEYCODE_F1);
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
                return SupportKeyCombo.RETURN;
            case KeyEvent.KEYCODE_ESCAPE:
                return SupportKeyCombo.ESCAPE;
            case KeyEvent.KEYCODE_TAB:
                return SupportKeyCombo.TAB;
            case KeyEvent.KEYCODE_SPACE:
                return SupportKeyCombo.SPACE;
            case KeyEvent.KEYCODE_DPAD_UP:
                return SupportKeyCombo.UP;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                return SupportKeyCombo.DOWN;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                return SupportKeyCombo.LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                return SupportKeyCombo.RIGHT;
            case KeyEvent.KEYCODE_SHIFT_LEFT:
            case KeyEvent.KEYCODE_SHIFT_RIGHT:
            case KeyEvent.KEYCODE_CTRL_LEFT:
            case KeyEvent.KEYCODE_CTRL_RIGHT:
            case KeyEvent.KEYCODE_ALT_LEFT:
            case KeyEvent.KEYCODE_ALT_RIGHT:
            case KeyEvent.KEYCODE_META_LEFT:
            case KeyEvent.KEYCODE_META_RIGHT:
            case KeyEvent.KEYCODE_CAPS_LOCK:
            case KeyEvent.KEYCODE_NUM_LOCK:
            case KeyEvent.KEYCODE_SCROLL_LOCK:
            case KeyEvent.KEYCODE_FUNCTION:
            case KeyEvent.KEYCODE_SYM:
                return null;
            default:
                break;
        }
        if (plainChar <= 0 || !Character.isValidCodePoint(plainChar)
            || Character.isISOControl(plainChar)) {
            return null;
        }
        return new String(Character.toChars(plainChar)).toUpperCase(Locale.ROOT);
    }
}
