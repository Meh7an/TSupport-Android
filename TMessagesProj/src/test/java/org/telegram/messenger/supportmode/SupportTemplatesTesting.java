package org.telegram.messenger.supportmode;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SupportTemplatesTesting {

    private SupportTemplatesTesting() {
    }

    static SupportTemplatesFile parse(String text) {
        return SupportTemplatesFile.parse(text.getBytes(StandardCharsets.UTF_8));
    }

    static String lines(String... lines) {
        return String.join("\n", lines);
    }

    static SupportTemplates templates(String name, SupportTemplatesFile file) {
        final Map<String, SupportTemplatesFile> files = new HashMap<>();
        files.put(name, file);
        return new SupportTemplates(files);
    }

    static List<String> questions(List<SupportTemplatesQuestion> results) {
        final List<String> questions = new ArrayList<>();
        for (SupportTemplatesQuestion result : results) {
            questions.add(result.question);
        }
        return questions;
    }
}
