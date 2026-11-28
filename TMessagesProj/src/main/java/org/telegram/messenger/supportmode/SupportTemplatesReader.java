package org.telegram.messenger.supportmode;

import java.nio.charset.StandardCharsets;

public final class SupportTemplatesReader {

    public enum State {
        NONE,
        QUESTION,
        KEYS,
        VALUE,
        URL
    }

    public interface Lines {
        void stateChange(State previous);

        void line(State state, String text, boolean isStateChange);
    }

    private static final byte LINE_FEED = 0x0A;
    private static final char CARRIAGE_RETURN = 0x000D;
    private static final byte[] BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };

    private SupportTemplatesReader() {
    }

    public static void read(byte[] data, Lines lines) {
        State state = State.NONE;
        boolean hadKeys = false;
        boolean hadValue = false;
        int start = startsWithBom(data) ? BOM.length : 0;
        for (int i = start; i <= data.length; i++) {
            if (i < data.length && data[i] != LINE_FEED) {
                continue;
            }
            final String raw = new String(data, start, i - start, StandardCharsets.UTF_8);
            start = i + 1;
            final String text = SupportTemplatesText.trimmed(raw);
            final String token = token(text);
            if (token != null) {
                if (state == State.VALUE) {
                    hadKeys = false;
                    hadValue = false;
                }
                final State newState = tokenState(token, hadKeys, hadValue);
                lines.stateChange(state);
                state = newState;
                lines.line(state, text, true);
                continue;
            }
            if (!text.isEmpty()) {
                if (state == State.VALUE) {
                    hadValue = true;
                } else if (state == State.KEYS) {
                    hadKeys = true;
                }
            }
            if (state == State.VALUE && !text.isEmpty()) {
                lines.line(state, valueLineText(raw), false);
            } else {
                lines.line(state, text, false);
            }
        }
    }

    static String valueLineText(String line) {
        int end = line.length();
        if (end > 0 && line.charAt(end - 1) == CARRIAGE_RETURN) {
            end--;
        }
        int start = 0;
        while (start < end && SupportTemplatesText.isSpaceUnit(line.charAt(start))) {
            start++;
        }
        return line.substring(start, end);
    }

    private static boolean startsWithBom(byte[] data) {
        if (data.length < BOM.length) {
            return false;
        }
        for (int i = 0; i < BOM.length; i++) {
            if (data[i] != BOM[i]) {
                return false;
            }
        }
        return true;
    }

    private static String token(String line) {
        if (line.length() < 3 || line.charAt(0) != '{' || line.charAt(line.length() - 1) != '}') {
            return null;
        }
        final String name = line.substring(1, line.length() - 1);
        for (int i = 0; i < name.length(); i++) {
            final char unit = name.charAt(i);
            if (!((unit >= 'A' && unit <= 'Z') || unit == '_')) {
                return null;
            }
        }
        return name;
    }

    private static State tokenState(String token, boolean hadKeys, boolean hadValue) {
        switch (token) {
            case "VALUE":
                return hadValue ? State.NONE : State.VALUE;
            case "KEYS":
                return hadKeys ? State.NONE : State.KEYS;
            case "QUESTION":
                return State.QUESTION;
            case "URL":
                return State.URL;
            default:
                return State.NONE;
        }
    }
}
