package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class SupportTemplateEditorState {

    public String question;
    public String pendingKey = "";
    public String value;
    private final List<String> keys;

    public SupportTemplateEditorState(String question, List<String> keys, String value) {
        this.question = question;
        this.keys = deduplicated(keys);
        this.value = value;
    }

    public static SupportTemplateEditorState empty() {
        return new SupportTemplateEditorState("", Collections.emptyList(), "");
    }

    public List<String> keys() {
        return Collections.unmodifiableList(keys);
    }

    public boolean addKey(String key) {
        final List<String> added = adding(key, keys);
        pendingKey = "";
        if (added.size() == keys.size()) {
            return false;
        }
        keys.clear();
        keys.addAll(added);
        return true;
    }

    public void removeKey(String key) {
        keys.remove(key);
    }

    public List<String> keyList() {
        final String pending = SupportTemplatesText.trimmed(pendingKey);
        return pending.isEmpty() ? keys() : adding(pending, keys);
    }

    public boolean canSave() {
        final boolean hasQuestion = !SupportTemplatesText.trimmed(question).isEmpty();
        final boolean hasValue = !SupportTemplatesText.trimmed(
            SupportTemplatesEdits.valueDroppingTrailingNewlines(value)
        ).isEmpty();
        return hasValue && (hasQuestion || !keyList().isEmpty());
    }

    static List<String> adding(String key, List<String> keys) {
        final List<String> result = new ArrayList<>(keys);
        final String normalized = SupportTemplatesText.normalizedKey(key);
        if (normalized.isEmpty()) {
            return result;
        }
        for (String existing : keys) {
            if (SupportTemplatesText.normalizedKey(existing).equals(normalized)) {
                return result;
            }
        }
        result.add(key);
        return result;
    }

    static List<String> deduplicated(List<String> keys) {
        List<String> result = new ArrayList<>();
        for (String key : keys) {
            result = adding(key, result);
        }
        return result;
    }
}
