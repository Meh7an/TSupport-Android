package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SupportShortcuts {

    public static final class KeyOverride {

        public final String actionId;
        public final List<SupportKeyCombo> combos;

        public KeyOverride(String actionId, List<SupportKeyCombo> combos) {
            this.actionId = actionId;
            this.combos = Collections.unmodifiableList(new ArrayList<>(combos));
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof KeyOverride)) {
                return false;
            }
            final KeyOverride override = (KeyOverride) other;
            return actionId.equals(override.actionId) && combos.equals(override.combos);
        }

        @Override
        public int hashCode() {
            return actionId.hashCode() * 31 + combos.hashCode();
        }
    }

    public enum AssignmentKind {
        ASSIGNABLE,
        NEEDS_MODIFIER,
        RESERVED_BY_APP,
        USED_BY
    }

    public static final class Assignment {

        public final AssignmentKind kind;
        public final SupportShortcutAction usedBy;

        Assignment(AssignmentKind kind, SupportShortcutAction usedBy) {
            this.kind = kind;
            this.usedBy = usedBy;
        }
    }

    private SupportShortcuts() {
    }

    public static List<SupportKeyCombo> combos(
        SupportShortcutAction action,
        List<KeyOverride> overrides
    ) {
        for (KeyOverride override : overrides) {
            if (override.actionId.equals(action.id)) {
                return override.combos;
            }
        }
        return action.defaultCombos;
    }

    public static List<KeyOverride> setting(
        List<KeyOverride> overrides,
        List<SupportKeyCombo> combos,
        SupportShortcutAction action
    ) {
        final ArrayList<KeyOverride> result = new ArrayList<>();
        for (KeyOverride override : overrides) {
            if (!override.actionId.equals(action.id)) {
                result.add(override);
            }
        }
        if (!combos.equals(action.defaultCombos)) {
            final int count = Math.min(combos.size(), SupportShortcutAction.MAX_COMBOS);
            result.add(new KeyOverride(action.id, combos.subList(0, count)));
        }
        return result;
    }

    public static List<KeyOverride> assigning(
        List<KeyOverride> overrides,
        SupportKeyCombo combo,
        int slot,
        SupportShortcutAction action
    ) {
        final ArrayList<SupportKeyCombo> combos = new ArrayList<>(combos(action, overrides));
        if (combo != null) {
            if (slot < combos.size()) {
                combos.set(slot, combo);
            } else {
                combos.add(combo);
            }
        } else if (slot < combos.size()) {
            combos.remove(slot);
        }
        return setting(overrides, combos, action);
    }

    public static List<KeyOverride> removing(
        List<KeyOverride> overrides,
        SupportKeyCombo combo,
        SupportShortcutAction action
    ) {
        final ArrayList<SupportKeyCombo> combos = new ArrayList<>(combos(action, overrides));
        combos.remove(combo);
        return setting(overrides, combos, action);
    }

    public static Assignment assignment(
        SupportKeyCombo combo,
        SupportShortcutAction action,
        List<KeyOverride> overrides
    ) {
        if (!combo.standsAlone()) {
            return new Assignment(AssignmentKind.NEEDS_MODIFIER, null);
        }
        if (combo.isReservedByApp()) {
            return new Assignment(AssignmentKind.RESERVED_BY_APP, null);
        }
        for (SupportShortcutAction other : SupportShortcutAction.values()) {
            if (other.scope.overlaps(action.scope) && combos(other, overrides).contains(combo)) {
                return new Assignment(AssignmentKind.USED_BY, other);
            }
        }
        return new Assignment(AssignmentKind.ASSIGNABLE, null);
    }

    public static SupportShortcutAction action(
        SupportKeyCombo combo,
        List<SupportShortcutAction> available,
        List<KeyOverride> overrides
    ) {
        for (SupportShortcutAction action : available) {
            if (combos(action, overrides).contains(combo)) {
                return action;
            }
        }
        return null;
    }
}
