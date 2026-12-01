package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class SupportShortcutCodec {

    private static final String ACTION = "action";
    private static final String COMBOS = "combos";
    private static final String KEY = "k";
    private static final String MODIFIERS = "m";

    private SupportShortcutCodec() {
    }

    public static String encode(List<SupportShortcuts.KeyOverride> overrides) {
        if (overrides.isEmpty()) {
            return "";
        }
        final StringBuilder out = new StringBuilder("[");
        for (int i = 0; i < overrides.size(); i++) {
            final SupportShortcuts.KeyOverride override = overrides.get(i);
            if (i > 0) {
                out.append(',');
            }
            out.append('{');
            appendString(out, ACTION);
            out.append(':');
            appendString(out, override.actionId);
            out.append(',');
            appendString(out, COMBOS);
            out.append(":[");
            for (int j = 0; j < override.combos.size(); j++) {
                final SupportKeyCombo combo = override.combos.get(j);
                if (j > 0) {
                    out.append(',');
                }
                out.append('{');
                appendString(out, KEY);
                out.append(':');
                appendString(out, combo.key);
                out.append(',');
                appendString(out, MODIFIERS);
                out.append(':').append(combo.modifiers).append('}');
            }
            out.append("]}");
        }
        return out.append(']').toString();
    }

    public static List<SupportShortcuts.KeyOverride> decode(String encoded) {
        if (encoded == null || encoded.trim().isEmpty()) {
            return Collections.emptyList();
        }
        try {
            final Parser parser = new Parser(encoded);
            final Object root = parser.value();
            parser.end();
            return overrides(root);
        } catch (IllegalArgumentException e) {
            return Collections.emptyList();
        }
    }

    private static List<SupportShortcuts.KeyOverride> overrides(Object root) {
        if (!(root instanceof List)) {
            return Collections.emptyList();
        }
        final ArrayList<SupportShortcuts.KeyOverride> result = new ArrayList<>();
        for (Object entry : (List<?>) root) {
            if (!(entry instanceof Map)) {
                continue;
            }
            final Map<?, ?> fields = (Map<?, ?>) entry;
            final Object actionId = fields.get(ACTION);
            final Object combos = fields.get(COMBOS);
            if (!(actionId instanceof String) || !(combos instanceof List)
                || SupportShortcutAction.fromId((String) actionId) == null
                || hasAction(result, (String) actionId)) {
                continue;
            }
            result.add(new SupportShortcuts.KeyOverride((String) actionId, combos((List<?>) combos)));
        }
        return Collections.unmodifiableList(result);
    }

    private static boolean hasAction(List<SupportShortcuts.KeyOverride> overrides, String actionId) {
        for (SupportShortcuts.KeyOverride override : overrides) {
            if (override.actionId.equals(actionId)) {
                return true;
            }
        }
        return false;
    }

    private static List<SupportKeyCombo> combos(List<?> entries) {
        final ArrayList<SupportKeyCombo> result = new ArrayList<>();
        for (Object entry : entries) {
            if (result.size() == SupportShortcutAction.MAX_COMBOS) {
                break;
            }
            if (!(entry instanceof Map)) {
                continue;
            }
            final Map<?, ?> fields = (Map<?, ?>) entry;
            final Object key = fields.get(KEY);
            final Object modifiers = fields.get(MODIFIERS);
            if (key instanceof String && !((String) key).isEmpty() && modifiers instanceof Long) {
                final SupportKeyCombo combo =
                    new SupportKeyCombo((String) key, ((Long) modifiers).intValue());
                if (!result.contains(combo)) {
                    result.add(combo);
                }
            }
        }
        return result;
    }

    private static void appendString(StringBuilder out, String value) {
        out.append('"');
        for (int i = 0; i < value.length(); i++) {
            final char c = value.charAt(i);
            switch (c) {
                case '"':
                    out.append('\\').append('"');
                    break;
                case '\\':
                    out.append('\\').append('\\');
                    break;
                case '\r':
                    out.append('\\').append('r');
                    break;
                case '\n':
                    out.append('\\').append('n');
                    break;
                case '\t':
                    out.append('\\').append('t');
                    break;
                default:
                    if (c < 0x20) {
                        out.append('\\').append('u').append(String.format(Locale.ROOT, "%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                    break;
            }
        }
        out.append('"');
    }

    private static final class Parser {

        private final String text;
        private int position;

        Parser(String text) {
            this.text = text;
        }

        Object value() {
            skipSpace();
            final char c = peek();
            switch (c) {
                case '[':
                    return array();
                case '{':
                    return object();
                case '"':
                    return string();
                case 't':
                    word("true");
                    return Boolean.TRUE;
                case 'f':
                    word("false");
                    return Boolean.FALSE;
                case 'n':
                    word("null");
                    return null;
                default:
                    return number();
            }
        }

        void end() {
            skipSpace();
            if (position != text.length()) {
                throw new IllegalArgumentException("trailing text at " + position);
            }
        }

        private List<Object> array() {
            expect('[');
            final ArrayList<Object> result = new ArrayList<>();
            skipSpace();
            if (peek() == ']') {
                position++;
                return result;
            }
            while (true) {
                result.add(value());
                skipSpace();
                if (next() == ']') {
                    return result;
                }
                back(',');
            }
        }

        private Map<String, Object> object() {
            expect('{');
            final LinkedHashMap<String, Object> result = new LinkedHashMap<>();
            skipSpace();
            if (peek() == '}') {
                position++;
                return result;
            }
            while (true) {
                skipSpace();
                final String name = string();
                skipSpace();
                expect(':');
                result.put(name, value());
                skipSpace();
                if (next() == '}') {
                    return result;
                }
                back(',');
            }
        }

        private String string() {
            expect('"');
            final StringBuilder out = new StringBuilder();
            while (true) {
                final char c = next();
                if (c == '"') {
                    return out.toString();
                }
                if (c != '\\') {
                    out.append(c);
                    continue;
                }
                final char escaped = next();
                switch (escaped) {
                    case 'r':
                        out.append('\r');
                        break;
                    case 'n':
                        out.append('\n');
                        break;
                    case 't':
                        out.append('\t');
                        break;
                    case 'b':
                        out.append('\b');
                        break;
                    case 'f':
                        out.append('\f');
                        break;
                    case 'u':
                        out.append(hex());
                        break;
                    case '"':
                    case '\\':
                    case '/':
                        out.append(escaped);
                        break;
                    default:
                        throw new IllegalArgumentException("bad escape at " + position);
                }
            }
        }

        private char hex() {
            if (position + 4 > text.length()) {
                throw new IllegalArgumentException("short escape at " + position);
            }
            int result = 0;
            for (int i = 0; i < 4; i++) {
                final int digit = Character.digit(text.charAt(position++), 16);
                if (digit < 0) {
                    throw new IllegalArgumentException("bad hex at " + position);
                }
                result = result * 16 + digit;
            }
            return (char) result;
        }

        private Object number() {
            final int start = position;
            if (position < text.length() && text.charAt(position) == '-') {
                position++;
            }
            while (position < text.length() && Character.isDigit(text.charAt(position))) {
                position++;
            }
            final boolean integer = position >= text.length()
                || ".eE".indexOf(text.charAt(position)) < 0;
            if (!integer) {
                while (position < text.length() && "+-.eE0123456789".indexOf(text.charAt(position)) >= 0) {
                    position++;
                }
            }
            final String digits = text.substring(start, position);
            try {
                return integer ? (Object) Long.parseLong(digits) : (Object) Double.parseDouble(digits);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("bad number at " + start);
            }
        }

        private void word(String expected) {
            if (!text.startsWith(expected, position)) {
                throw new IllegalArgumentException("bad word at " + position);
            }
            position += expected.length();
        }

        private void skipSpace() {
            while (position < text.length() && Character.isWhitespace(text.charAt(position))) {
                position++;
            }
        }

        private char peek() {
            if (position >= text.length()) {
                throw new IllegalArgumentException("unexpected end");
            }
            return text.charAt(position);
        }

        private char next() {
            final char c = peek();
            position++;
            return c;
        }

        private void expect(char expected) {
            if (next() != expected) {
                throw new IllegalArgumentException("expected " + expected + " at " + (position - 1));
            }
        }

        private void back(char expected) {
            if (text.charAt(position - 1) != expected) {
                throw new IllegalArgumentException("expected " + expected + " at " + (position - 1));
            }
        }
    }
}
