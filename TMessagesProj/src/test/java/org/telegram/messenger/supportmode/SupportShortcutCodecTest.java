package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportShortcutCodecTest {

    private static final int CONTROL_SHIFT = SupportKeyCombo.CONTROL | SupportKeyCombo.SHIFT;
    private static final List<SupportShortcuts.KeyOverride> NONE = Collections.emptyList();

    private static SupportShortcuts.KeyOverride override(String actionId, SupportKeyCombo... combos) {
        return new SupportShortcuts.KeyOverride(actionId, Arrays.asList(combos));
    }

    @Test
    public void noOverridesIsTheEmptyDefault() {
        assertEquals("", SupportShortcutCodec.encode(NONE));
        assertTrue(SupportShortcutCodec.decode("").isEmpty());
        assertTrue(SupportShortcutCodec.decode(null).isEmpty());
        assertTrue(SupportShortcutCodec.decode("[]").isEmpty());
    }

    @Test
    public void encodingKeepsTheIosShape() {
        final List<SupportShortcuts.KeyOverride> overrides = Arrays.asList(
            override("muteChat", new SupportKeyCombo("J", SupportKeyCombo.CONTROL)),
            override("closeChat")
        );
        assertEquals(
            "[{\"action\":\"muteChat\",\"combos\":[{\"k\":\"J\",\"m\":2}]},"
                + "{\"action\":\"closeChat\",\"combos\":[]}]",
            SupportShortcutCodec.encode(overrides)
        );
    }

    @Test
    public void specialKeysRoundTrip() {
        final List<SupportShortcuts.KeyOverride> overrides = Arrays.asList(
            override("sendAndStay",
                new SupportKeyCombo(SupportKeyCombo.RETURN, CONTROL_SHIFT),
                new SupportKeyCombo(SupportKeyCombo.TAB, SupportKeyCombo.ALT)),
            override("reloadTemplates",
                new SupportKeyCombo("\"", SupportKeyCombo.CONTROL),
                new SupportKeyCombo("\\", SupportKeyCombo.META)),
            override("previousChat", new SupportKeyCombo(String.valueOf((char) 1), SupportKeyCombo.CONTROL)),
            override("nextChat", new SupportKeyCombo(new String(Character.toChars(0x00C9)), SupportKeyCombo.ALT)),
            override("closeChat")
        );
        final String encoded = SupportShortcutCodec.encode(overrides);
        assertTrue(encoded, encoded.contains("\"k\":\"\\r\""));
        assertEquals(overrides, SupportShortcutCodec.decode(encoded));
    }

    @Test
    public void iosOutputWithSpacesAndOtherOrderDecodes() {
        final String tabEscape = "\\" + "u0009";
        final String ios = " [ { \"combos\" : [ { \"m\" : 9, \"k\" : \"X\" }, {\"k\":\"" + tabEscape + "\",\"m\":4} ],"
            + " \"action\" : \"previousOpenedChat\" } ] ";
        assertEquals(
            Collections.singletonList(override("previousOpenedChat",
                new SupportKeyCombo("X", SupportKeyCombo.META | SupportKeyCombo.SHIFT),
                new SupportKeyCombo(SupportKeyCombo.TAB, SupportKeyCombo.ALT))),
            SupportShortcutCodec.decode(ios)
        );
    }

    @Test
    public void brokenTextReadsAsNoOverrides() {
        final String[] broken = {
            "[", "{}", "[{\"action\":\"muteChat\",\"combos\":[}]", "[1,]", "nonsense",
            "[{\"action\":\"muteChat\",\"combos\":[]}] x", "[\"\\q\"]", "\"text\""
        };
        for (String text : broken) {
            assertTrue(text, SupportShortcutCodec.decode(text).isEmpty());
        }
    }

    @Test
    public void unknownActionsAndBadCombosAreSkipped() {
        final String text = "[{\"action\":\"flyAway\",\"combos\":[]},"
            + "{\"action\":\"muteChat\",\"combos\":[{\"k\":\"J\",\"m\":\"2\"},{\"k\":\"\",\"m\":2},"
            + "{\"m\":2},{\"k\":\"K\",\"m\":2.5},{\"k\":\"L\",\"m\":2},{\"k\":\"L\",\"m\":2}],\"extra\":true},"
            + "{\"action\":\"muteChat\",\"combos\":[]},"
            + "{\"action\":7,\"combos\":[]},"
            + "{\"action\":\"closeChat\",\"combos\":null}]";
        assertEquals(
            Collections.singletonList(override("muteChat", new SupportKeyCombo("L", SupportKeyCombo.CONTROL))),
            SupportShortcutCodec.decode(text)
        );
    }

    @Test
    public void atMostTwoCombosAreKept() {
        final String text = "[{\"action\":\"muteChat\",\"combos\":["
            + "{\"k\":\"J\",\"m\":2},{\"k\":\"K\",\"m\":2},{\"k\":\"L\",\"m\":2}]}]";
        assertEquals(
            Collections.singletonList(override("muteChat",
                new SupportKeyCombo("J", SupportKeyCombo.CONTROL),
                new SupportKeyCombo("K", SupportKeyCombo.CONTROL))),
            SupportShortcutCodec.decode(text)
        );
    }

    @Test
    public void decodedOverridesDriveTheActionLookup() {
        final SupportKeyCombo combo = new SupportKeyCombo("J", SupportKeyCombo.CONTROL);
        final List<SupportShortcuts.KeyOverride> overrides = SupportShortcutCodec.decode(
            SupportShortcutCodec.encode(SupportShortcuts.assigning(NONE, combo, 0, SupportShortcutAction.MUTE_CHAT))
        );
        final List<SupportShortcutAction> chat = Collections.singletonList(SupportShortcutAction.MUTE_CHAT);
        assertEquals(SupportShortcutAction.MUTE_CHAT, SupportShortcuts.action(combo, chat, overrides));
        assertEquals(null, SupportShortcuts.action(new SupportKeyCombo("M", CONTROL_SHIFT), chat, overrides));
    }
}
