package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class SupportTemplateEdit {

    public static final SupportTemplateEdit REMOVAL = new SupportTemplateEdit(
        null, null, Collections.emptyList(), Collections.emptyList(), true
    );

    public final String question;
    public final String value;
    public final List<String> addedKeys;
    public final List<String> removedKeys;
    public final boolean isRemoved;

    public SupportTemplateEdit(
        String question,
        String value,
        List<String> addedKeys,
        List<String> removedKeys,
        boolean isRemoved
    ) {
        this.question = question;
        this.value = value;
        this.addedKeys = Collections.unmodifiableList(new ArrayList<>(addedKeys));
        this.removedKeys = Collections.unmodifiableList(new ArrayList<>(removedKeys));
        this.isRemoved = isRemoved;
    }

    public static SupportTemplateEdit of(
        SupportTemplatesQuestion original,
        String question,
        List<String> keys,
        String value
    ) {
        final SupportTemplatesQuestion edited =
            SupportTemplatesEdits.question(question, keys, value);
        final Set<String> originalKeys = normalizedSet(original.originalKeys);
        final Set<String> editedKeys = normalizedSet(edited.originalKeys);
        final List<String> added = new ArrayList<>();
        for (String key : edited.originalKeys) {
            if (!originalKeys.contains(SupportTemplatesText.normalizedKey(key))) {
                added.add(key);
            }
        }
        final List<String> removed = new ArrayList<>();
        for (String key : original.originalKeys) {
            if (!editedKeys.contains(SupportTemplatesText.normalizedKey(key))) {
                removed.add(key);
            }
        }
        return new SupportTemplateEdit(
            edited.question.equals(original.question) ? null : edited.question,
            edited.value.equals(original.value) ? null : edited.value,
            added,
            removed,
            false
        );
    }

    public boolean isEmpty() {
        return !isRemoved && question == null && value == null
            && addedKeys.isEmpty() && removedKeys.isEmpty();
    }

    public SupportTemplatesQuestion applied(SupportTemplatesQuestion original) {
        final Set<String> removed = normalizedSet(removedKeys);
        final List<String> keys = new ArrayList<>();
        final Set<String> present = new HashSet<>();
        for (String key : original.originalKeys) {
            final String normalized = SupportTemplatesText.normalizedKey(key);
            if (!removed.contains(normalized)) {
                keys.add(key);
                present.add(normalized);
            }
        }
        for (String key : addedKeys) {
            if (present.add(SupportTemplatesText.normalizedKey(key))) {
                keys.add(key);
            }
        }
        return SupportTemplatesEdits.question(
            question != null ? question : original.question,
            keys,
            value != null ? value : original.value
        );
    }

    private static Set<String> normalizedSet(List<String> keys) {
        final Set<String> result = new HashSet<>();
        for (String key : keys) {
            result.add(SupportTemplatesText.normalizedKey(key));
        }
        return result;
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof SupportTemplateEdit)) {
            return false;
        }
        final SupportTemplateEdit edit = (SupportTemplateEdit) other;
        return Objects.equals(question, edit.question) && Objects.equals(value, edit.value)
            && addedKeys.equals(edit.addedKeys) && removedKeys.equals(edit.removedKeys)
            && isRemoved == edit.isRemoved;
    }

    @Override
    public int hashCode() {
        return Objects.hash(question, value, addedKeys, removedKeys, isRemoved);
    }

    @Override
    public String toString() {
        return "SupportTemplateEdit(" + question + ", " + value + ", +" + addedKeys + ", -"
            + removedKeys + (isRemoved ? ", removed)" : ")");
    }
}
