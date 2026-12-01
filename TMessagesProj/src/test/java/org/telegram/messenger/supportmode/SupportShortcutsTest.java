package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.view.KeyEvent;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportShortcutsTest {

    private static final int CONTROL_SHIFT = SupportKeyCombo.CONTROL | SupportKeyCombo.SHIFT;
    private static final int META_SHIFT = SupportKeyCombo.META | SupportKeyCombo.SHIFT;
    private static final List<SupportShortcuts.KeyOverride> NONE = Collections.emptyList();
    private static final List<SupportKeyCombo> NONE_COMBOS = Collections.emptyList();

    private final SupportKeyCombo metaShiftM = new SupportKeyCombo("M", META_SHIFT);
    private final SupportKeyCombo controlShiftM = new SupportKeyCombo("M", CONTROL_SHIFT);

    private static SupportShortcuts.AssignmentKind kind(
        SupportKeyCombo combo,
        SupportShortcutAction action,
        List<SupportShortcuts.KeyOverride> overrides
    ) {
        return SupportShortcuts.assignment(combo, action, overrides).kind;
    }

    @Test
    public void everyActionHasOneOrTwoDefaults() {
        for (SupportShortcutAction action : SupportShortcutAction.values()) {
            assertTrue(action.id, action.defaultCombos.size() <= SupportShortcutAction.MAX_COMBOS);
            assertFalse(action.id, action.defaultCombos.isEmpty());
        }
    }

    @Test
    public void defaultsNeverCollideWithinAScope() {
        for (SupportShortcutAction action : SupportShortcutAction.values()) {
            for (SupportKeyCombo combo : action.defaultCombos) {
                for (SupportShortcutAction other : SupportShortcutAction.values()) {
                    if (other != action && other.scope.overlaps(action.scope)) {
                        assertFalse(action.id + " " + other.id, other.defaultCombos.contains(combo));
                    }
                }
            }
        }
    }

    @Test
    public void defaultsPassTheirOwnRules() {
        for (SupportShortcutAction action : SupportShortcutAction.values()) {
            for (SupportKeyCombo combo : action.defaultCombos) {
                assertTrue(combo.toString(), combo.standsAlone());
                assertFalse(combo.toString(), combo.isReservedByApp());
            }
        }
    }

    @Test
    public void defaultsUseControlWithoutTheIosCommandSecondKeys() {
        assertEquals(
            Collections.singletonList(new SupportKeyCombo("X", CONTROL_SHIFT)),
            SupportShortcutAction.PREVIOUS_OPENED_CHAT.defaultCombos
        );
        for (SupportShortcutAction action : SupportShortcutAction.values()) {
            for (SupportKeyCombo combo : action.defaultCombos) {
                assertEquals(combo.toString(), 0, combo.modifiers & SupportKeyCombo.META);
            }
        }
        assertEquals(
            Arrays.asList(new SupportKeyCombo("F5", 0), new SupportKeyCombo("R", CONTROL_SHIFT)),
            SupportShortcutAction.RELOAD_TEMPLATES.defaultCombos
        );
        assertEquals(
            Collections.singletonList(new SupportKeyCombo(SupportKeyCombo.UP, SupportKeyCombo.ALT)),
            SupportShortcutAction.PREVIOUS_CHAT.defaultCombos
        );
    }

    @Test
    public void scopesOverlapThroughEverywhereOnly() {
        final SupportShortcutAction.Scope chat = SupportShortcutAction.Scope.CHAT;
        final SupportShortcutAction.Scope list = SupportShortcutAction.Scope.CHAT_LIST;
        final SupportShortcutAction.Scope everywhere = SupportShortcutAction.Scope.EVERYWHERE;
        assertFalse(chat.overlaps(list));
        assertFalse(list.overlaps(chat));
        assertTrue(chat.overlaps(chat));
        assertTrue(chat.overlaps(everywhere));
        assertTrue(everywhere.overlaps(list));
    }

    @Test
    public void actionIdsMatchIos() {
        assertSame(SupportShortcutAction.MUTE_CHAT, SupportShortcutAction.fromId("muteChat"));
        assertSame(SupportShortcutAction.OPEN_ABUSE_BOT, SupportShortcutAction.fromId("openAbuseBot"));
        assertNull(SupportShortcutAction.fromId("unknown"));
    }

    @Test
    public void aPlainKeyNeedsAModifierButEscapeAndFunctionKeysDoNot() {
        final SupportShortcutAction mute = SupportShortcutAction.MUTE_CHAT;
        assertEquals(SupportShortcuts.AssignmentKind.NEEDS_MODIFIER,
            kind(new SupportKeyCombo("J", 0), mute, NONE));
        assertEquals(SupportShortcuts.AssignmentKind.NEEDS_MODIFIER,
            kind(new SupportKeyCombo("J", SupportKeyCombo.SHIFT), mute, NONE));
        assertEquals(SupportShortcuts.AssignmentKind.ASSIGNABLE,
            kind(new SupportKeyCombo("F7", 0), mute, NONE));
        assertEquals(SupportShortcuts.AssignmentKind.ASSIGNABLE,
            kind(new SupportKeyCombo("J", SupportKeyCombo.CONTROL), mute, NONE));
        assertEquals(SupportShortcuts.AssignmentKind.ASSIGNABLE,
            kind(new SupportKeyCombo("J", SupportKeyCombo.META), mute, NONE));
        assertFalse(new SupportKeyCombo("F", 0).isFunctionKey());
        assertFalse(new SupportKeyCombo("Fx", 0).isFunctionKey());
    }

    @Test
    public void theAppsOwnKeysAreRefusedButTheFormatKeysAreNot() {
        final SupportShortcutAction mute = SupportShortcutAction.MUTE_CHAT;
        assertEquals(SupportShortcuts.AssignmentKind.RESERVED_BY_APP,
            kind(new SupportKeyCombo("B", SupportKeyCombo.CONTROL), mute, NONE));
        assertEquals(SupportShortcuts.AssignmentKind.RESERVED_BY_APP,
            kind(new SupportKeyCombo(SupportKeyCombo.RETURN, SupportKeyCombo.CONTROL), mute, NONE));
        assertEquals(SupportShortcuts.AssignmentKind.RESERVED_BY_APP,
            kind(new SupportKeyCombo("P", CONTROL_SHIFT), mute, NONE));
        assertTrue(new SupportKeyCombo(SupportKeyCombo.TAB, 0).isReservedByApp());
        assertFalse(new SupportKeyCombo("B", SupportKeyCombo.META).isReservedByApp());
        assertTrue(controlShiftM.isFormatKey());
        assertFalse(controlShiftM.isReservedByApp());
        assertFalse(metaShiftM.isFormatKey());
    }

    @Test
    public void aKeyAnotherActionUsesIsReported() {
        final SupportShortcuts.Assignment other = SupportShortcuts.assignment(
            controlShiftM, SupportShortcutAction.SEND_AND_STAY, NONE
        );
        assertEquals(SupportShortcuts.AssignmentKind.USED_BY, other.kind);
        assertSame(SupportShortcutAction.MUTE_CHAT, other.usedBy);
        assertSame(SupportShortcutAction.MUTE_CHAT, SupportShortcuts.assignment(
            controlShiftM, SupportShortcutAction.MUTE_CHAT, NONE
        ).usedBy);
    }

    @Test
    public void aChatKeyAndAListKeyMayShareACombination() {
        final SupportKeyCombo combo = new SupportKeyCombo("A", CONTROL_SHIFT);
        assertEquals(SupportShortcuts.AssignmentKind.ASSIGNABLE,
            kind(combo, SupportShortcutAction.MUTE_CHAT, NONE));
        assertSame(SupportShortcutAction.OPEN_ABUSE_BOT, SupportShortcuts.assignment(
            combo, SupportShortcutAction.RELOAD_TEMPLATES, NONE
        ).usedBy);
    }

    @Test
    public void openedChatKeysAlsoConflictWithListKeys() {
        assertSame(SupportShortcutAction.OPEN_ABUSE_BOT, SupportShortcuts.assignment(
            new SupportKeyCombo("A", CONTROL_SHIFT), SupportShortcutAction.PREVIOUS_OPENED_CHAT, NONE
        ).usedBy);
        assertSame(SupportShortcutAction.PREVIOUS_OPENED_CHAT, SupportShortcuts.assignment(
            new SupportKeyCombo("X", CONTROL_SHIFT), SupportShortcutAction.OPEN_ABUSE_BOT, NONE
        ).usedBy);
    }

    @Test
    public void assigningReplacesASlotAndAddsASecond() {
        final SupportShortcutAction mute = SupportShortcutAction.MUTE_CHAT;
        final SupportKeyCombo combo = new SupportKeyCombo("J", SupportKeyCombo.CONTROL);
        List<SupportShortcuts.KeyOverride> overrides = SupportShortcuts.assigning(NONE, combo, 0, mute);
        assertEquals(Collections.singletonList(combo), SupportShortcuts.combos(mute, overrides));
        final SupportKeyCombo second = new SupportKeyCombo("K", SupportKeyCombo.META);
        overrides = SupportShortcuts.assigning(overrides, second, 1, mute);
        assertEquals(Arrays.asList(combo, second), SupportShortcuts.combos(mute, overrides));
        overrides = SupportShortcuts.assigning(overrides, null, 1, mute);
        assertEquals(Collections.singletonList(combo), SupportShortcuts.combos(mute, overrides));
    }

    @Test
    public void clearingTheFirstSlotMovesTheSecondUp() {
        final SupportShortcutAction reload = SupportShortcutAction.RELOAD_TEMPLATES;
        final List<SupportShortcuts.KeyOverride> overrides =
            SupportShortcuts.assigning(NONE, null, 0, reload);
        assertEquals(Collections.singletonList(new SupportKeyCombo("R", CONTROL_SHIFT)),
            SupportShortcuts.combos(reload, overrides));
    }

    @Test
    public void clearingEveryKeyIsKeptAndRestoringDefaultsDropsTheOverride() {
        final SupportShortcutAction close = SupportShortcutAction.CLOSE_CHAT;
        List<SupportShortcuts.KeyOverride> overrides = SupportShortcuts.assigning(NONE, null, 0, close);
        assertTrue(SupportShortcuts.combos(close, overrides).isEmpty());
        overrides = SupportShortcuts.assigning(
            overrides, new SupportKeyCombo(SupportKeyCombo.ESCAPE, 0), 0, close
        );
        assertTrue(overrides.isEmpty());
    }

    @Test
    public void movingAKeyFreesItFromTheOtherAction() {
        assertEquals(SupportShortcuts.AssignmentKind.USED_BY,
            kind(controlShiftM, SupportShortcutAction.SEND_AND_STAY, NONE));
        final List<SupportShortcuts.KeyOverride> overrides =
            SupportShortcuts.removing(NONE, controlShiftM, SupportShortcutAction.MUTE_CHAT);
        assertTrue(SupportShortcuts.combos(SupportShortcutAction.MUTE_CHAT, overrides).isEmpty());
        assertEquals(SupportShortcuts.AssignmentKind.ASSIGNABLE,
            kind(controlShiftM, SupportShortcutAction.SEND_AND_STAY, overrides));
    }

    @Test
    public void aComboFindsOnlyAnAvailableAction() {
        final List<SupportShortcutAction> chat = Arrays.asList(
            SupportShortcutAction.MUTE_CHAT, SupportShortcutAction.CLOSE_CHAT
        );
        assertSame(SupportShortcutAction.MUTE_CHAT, SupportShortcuts.action(controlShiftM, chat, NONE));
        assertNull(SupportShortcuts.action(metaShiftM, chat, NONE));
        assertNull(SupportShortcuts.action(new SupportKeyCombo("L", CONTROL_SHIFT), chat, NONE));
        final List<SupportShortcuts.KeyOverride> cleared =
            SupportShortcuts.assigning(NONE, null, 0, SupportShortcutAction.CLOSE_CHAT);
        assertNull(SupportShortcuts.action(new SupportKeyCombo(SupportKeyCombo.ESCAPE, 0), chat, cleared));
    }

    @Test
    public void androidKeysGetTheIosNames() {
        assertEquals("A", SupportKeyNames.key(KeyEvent.KEYCODE_A, 'a'));
        assertEquals("Z", SupportKeyNames.key(KeyEvent.KEYCODE_Z, 'z'));
        assertEquals("7", SupportKeyNames.key(KeyEvent.KEYCODE_7, '7'));
        assertEquals("7", SupportKeyNames.key(KeyEvent.KEYCODE_NUMPAD_7, '7'));
        assertEquals("F5", SupportKeyNames.key(KeyEvent.KEYCODE_F5, 0));
        assertEquals("F12", SupportKeyNames.key(KeyEvent.KEYCODE_F12, 0));
        assertEquals(SupportKeyCombo.RETURN, SupportKeyNames.key(KeyEvent.KEYCODE_ENTER, '\n'));
        assertEquals(SupportKeyCombo.RETURN, SupportKeyNames.key(KeyEvent.KEYCODE_NUMPAD_ENTER, '\n'));
        assertEquals(SupportKeyCombo.ESCAPE, SupportKeyNames.key(KeyEvent.KEYCODE_ESCAPE, 0));
        assertEquals(SupportKeyCombo.UP, SupportKeyNames.key(KeyEvent.KEYCODE_DPAD_UP, 0));
        assertEquals(SupportKeyCombo.SPACE, SupportKeyNames.key(KeyEvent.KEYCODE_SPACE, ' '));
        assertEquals("/", SupportKeyNames.key(KeyEvent.KEYCODE_SLASH, '/'));
        assertNull(SupportKeyNames.key(KeyEvent.KEYCODE_SHIFT_LEFT, 0));
        assertNull(SupportKeyNames.key(KeyEvent.KEYCODE_CTRL_RIGHT, 0));
        assertNull(SupportKeyNames.key(KeyEvent.KEYCODE_DEL, 0));
    }

    @Test
    public void metaStateBecomesIosModifierBits() {
        final int meta = KeyEvent.META_SHIFT_ON | KeyEvent.META_SHIFT_LEFT_ON
            | KeyEvent.META_CTRL_ON | KeyEvent.META_CAPS_LOCK_ON;
        assertEquals(CONTROL_SHIFT, SupportKeyNames.modifiers(meta));
        assertEquals(SupportKeyCombo.ALT, SupportKeyNames.modifiers(KeyEvent.META_ALT_ON));
        assertEquals(SupportKeyCombo.META, SupportKeyNames.modifiers(KeyEvent.META_META_ON));
        assertEquals(controlShiftM, SupportKeyNames.combo(KeyEvent.KEYCODE_M, meta, 'm'));
    }

    @Test
    public void labelsSpellOutModifiersInAFixedOrder() {
        final int all = SupportKeyCombo.ALL_MODIFIERS;
        assertEquals("Ctrl+Shift+M", SupportKeyLabel.of(controlShiftM, "Esc", "Space"));
        assertEquals("Ctrl+Alt+Shift+Meta+F5", SupportKeyLabel.of(new SupportKeyCombo("F5", all), "Esc", "Space"));
        assertEquals("Esc", SupportKeyLabel.of(new SupportKeyCombo(SupportKeyCombo.ESCAPE, 0), "Esc", "Space"));
        assertEquals("Ctrl+Space",
            SupportKeyLabel.of(new SupportKeyCombo(SupportKeyCombo.SPACE, SupportKeyCombo.CONTROL), "Esc", "Space"));
        assertEquals("Ctrl+Shift+Enter",
            SupportKeyLabel.of(new SupportKeyCombo(SupportKeyCombo.RETURN, CONTROL_SHIFT), "Esc", "Space"));
        assertEquals("Alt+" + new String(Character.toChars(0x2191)),
            SupportKeyLabel.of(new SupportKeyCombo(SupportKeyCombo.UP, SupportKeyCombo.ALT), "Esc", "Space"));
        assertEquals("F5, Ctrl+Shift+R",
            SupportKeyLabel.of(SupportShortcutAction.RELOAD_TEMPLATES.defaultCombos, "Esc", "Space"));
        assertEquals("", SupportKeyLabel.of(NONE_COMBOS, "Esc", "Space"));
    }
}
