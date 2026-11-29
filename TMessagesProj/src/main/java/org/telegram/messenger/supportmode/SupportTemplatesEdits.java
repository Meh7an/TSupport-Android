package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class SupportTemplatesEdits {

    public static final String OWN_FILE_NAME = "My Templates";

    private SupportTemplatesEdits() {
    }

    public static SupportTemplatesQuestion question(
        String question,
        List<String> keys,
        String value
    ) {
        final List<String> originalKeys = new ArrayList<>();
        for (String key : keys) {
            final String trimmed = SupportTemplatesText.trimmed(key);
            if (!trimmed.isEmpty()) {
                originalKeys.add(trimmed);
            }
        }
        final List<String> normalizedKeys = new ArrayList<>();
        for (String key : originalKeys) {
            final String normalized = SupportTemplatesText.normalizedKey(key);
            if (!normalized.isEmpty()) {
                normalizedKeys.add(normalized);
            }
        }
        return new SupportTemplatesQuestion(
            SupportTemplatesText.trimmed(question),
            originalKeys,
            normalizedKeys,
            valueDroppingTrailingNewlines(value)
        );
    }

    public static String valueDroppingTrailingNewlines(String value) {
        int end = value.length();
        while (end > 0 && (value.charAt(end - 1) == '\n' || value.charAt(end - 1) == '\r')) {
            end--;
        }
        return value.substring(0, end);
    }

    public static SupportTemplatesFile applying(
        SupportTemplatesFile file,
        Map<String, SupportTemplateEdit> edits
    ) {
        final Map<String, SupportTemplatesQuestion> questions = new TreeMap<>(file.questions);
        for (Map.Entry<String, SupportTemplateEdit> entry : edits.entrySet()) {
            final SupportTemplatesQuestion original = questions.get(entry.getKey());
            if (original == null) {
                continue;
            }
            if (entry.getValue().isRemoved) {
                questions.remove(entry.getKey());
            } else {
                questions.put(entry.getKey(), entry.getValue().applied(original));
            }
        }
        return new SupportTemplatesFile(file.url, questions);
    }

    public static SupportTemplatesFile ownFile(List<SupportOwnTemplate> templates) {
        final Map<String, SupportTemplatesQuestion> questions = new LinkedHashMap<>();
        for (SupportOwnTemplate template : templates) {
            questions.put(template.id, template.asQuestion());
        }
        return new SupportTemplatesFile("", questions);
    }

    public static List<SupportTemplatesListEntry> listEntries(
        SupportTemplatesFile file,
        Map<String, SupportTemplateEdit> edits
    ) {
        final List<SupportTemplatesListEntry> changed = new ArrayList<>();
        final List<SupportTemplatesListEntry> unchanged = new ArrayList<>();
        for (Map.Entry<String, SupportTemplatesQuestion> entry : file.questions.entrySet()) {
            final String id = entry.getKey();
            final SupportTemplatesQuestion question = entry.getValue();
            final SupportTemplateEdit edit = edits.get(id);
            if (edit == null) {
                unchanged.add(new SupportTemplatesListEntry(
                    id, question, question, SupportTemplatesListEntry.Status.ORIGINAL
                ));
            } else if (edit.isRemoved) {
                changed.add(new SupportTemplatesListEntry(
                    id, question, question, SupportTemplatesListEntry.Status.REMOVED
                ));
            } else {
                changed.add(new SupportTemplatesListEntry(
                    id, edit.applied(question), question, SupportTemplatesListEntry.Status.EDITED
                ));
            }
        }
        changed.addAll(unchanged);
        return changed;
    }

    public static List<SupportTemplatesListEntry> ownEntries(List<SupportOwnTemplate> templates) {
        final List<SupportTemplatesListEntry> result = new ArrayList<>();
        for (SupportOwnTemplate template : templates) {
            result.add(new SupportTemplatesListEntry(
                template.id, template.asQuestion(), null, SupportTemplatesListEntry.Status.ORIGINAL
            ));
        }
        return result;
    }

    public static String exportText(List<SupportTemplatesListEntry> entries) {
        final StringBuilder result = new StringBuilder();
        for (SupportTemplatesListEntry entry : entries) {
            if (entry.status == SupportTemplatesListEntry.Status.REMOVED) {
                continue;
            }
            final SupportTemplatesQuestion template = entry.template;
            result.append("{QUESTION}\n").append(template.question).append('\n');
            if (!template.originalKeys.isEmpty()) {
                result.append("{KEYS}\n").append(String.join("\n", template.originalKeys))
                    .append('\n');
            }
            result.append("{VALUE}\n").append(template.value).append("\n\n");
        }
        return result.toString();
    }

    public static int editCount(SupportTemplatesFile file, Map<String, SupportTemplateEdit> edits) {
        if (edits == null) {
            return 0;
        }
        int count = 0;
        for (String id : edits.keySet()) {
            if (file.questions.containsKey(id)) {
                count++;
            }
        }
        return count;
    }
}
