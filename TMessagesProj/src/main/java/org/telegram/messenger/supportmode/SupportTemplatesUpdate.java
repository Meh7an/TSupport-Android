package org.telegram.messenger.supportmode;

import org.telegram.messenger.supportmode.SupportTemplatesReader.State;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public final class SupportTemplatesUpdate {

    public static final int NOTICE_PART_LIMIT = 4096;

    private static final char LINE_FEED = '\n';

    private SupportTemplatesUpdate() {
    }

    static SupportTemplatesFile keepingOwnData(
        SupportTemplatesFile downloaded,
        SupportTemplatesFile existing
    ) {
        final Map<String, SupportTemplatesQuestion> questions = new TreeMap<>(downloaded.questions);
        for (Map.Entry<String, SupportTemplatesQuestion> entry : downloaded.questions.entrySet()) {
            final SupportTemplatesQuestion own = existing.questions.get(entry.getKey());
            if (own == null) {
                continue;
            }
            final SupportTemplatesQuestion question = entry.getValue();
            questions.put(entry.getKey(), new SupportTemplatesQuestion(
                question.question,
                own.originalKeys,
                own.normalizedKeys,
                question.value
            ));
        }
        return new SupportTemplatesFile(existing.url, questions);
    }

    static SupportTemplatesDelta delta(SupportTemplatesFile was, SupportTemplatesFile now) {
        final SupportTemplatesDelta result = new SupportTemplatesDelta();
        for (Map.Entry<String, SupportTemplatesQuestion> entry : now.questions.entrySet()) {
            final SupportTemplatesQuestion existing = was.questions.get(entry.getKey());
            if (existing == null) {
                result.added.add(entry.getValue());
                continue;
            }
            result.keys.put(entry.getKey(), existing.originalKeys);
            if (!existing.value.equals(entry.getValue().value)) {
                result.changed.add(entry.getValue());
            }
        }
        for (Map.Entry<String, SupportTemplatesQuestion> entry : was.questions.entrySet()) {
            if (!result.keys.containsKey(entry.getKey())) {
                result.removed.add(entry.getValue());
            }
        }
        return result;
    }

    static byte[] rewrittenFile(byte[] downloaded, String url, Map<String, List<String>> ownKeys) {
        final Rewriter rewriter = new Rewriter(url, ownKeys);
        SupportTemplatesReader.read(downloaded, rewriter);
        rewriter.flush();
        return rewriter.output.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static List<String> noticeParts(String text, int limit) {
        final List<String> result = new ArrayList<>();
        int start = 0;
        while (start < text.length()) {
            int end = start + Math.min(limit, text.length() - start);
            if (end < text.length()) {
                final int newline = text.lastIndexOf(LINE_FEED, end - 1);
                if (newline > start) {
                    end = newline + 1;
                } else if (Character.isHighSurrogate(text.charAt(end - 1)) && end - 1 > start) {
                    end--;
                }
            }
            final String part = SupportTemplatesText.trimmed(text.substring(start, end));
            if (!part.isEmpty()) {
                result.add(part);
            }
            start = end;
        }
        return result;
    }

    private static final class Section {
        final SupportTemplatesReader.State state;
        final List<String> lines = new ArrayList<>();

        Section(SupportTemplatesReader.State state, String line) {
            this.state = state;
            lines.add(line);
        }
    }

    private static final class Rewriter implements SupportTemplatesReader.Lines {
        private static final String KEYS_TOKEN = "{KEYS}";

        final StringBuilder output = new StringBuilder();
        private final Map<String, List<String>> ownKeys;
        private final List<Section> block = new ArrayList<>();
        private String question = "";

        Rewriter(String url, Map<String, List<String>> ownKeys) {
            this.ownKeys = ownKeys;
            if (!url.isEmpty()) {
                output.append("{URL}\n").append(url).append("\n\n");
            }
        }

        @Override
        public void stateChange(SupportTemplatesReader.State previous) {
            if (previous == SupportTemplatesReader.State.VALUE) {
                flush();
            }
        }

        @Override
        public void line(SupportTemplatesReader.State state, String text, boolean isStateChange) {
            if (state == State.NONE || state == State.URL) {
                return;
            }
            if (isStateChange) {
                block.add(new Section(state, text));
            } else if (!block.isEmpty()) {
                block.get(block.size() - 1).lines.add(text);
                if (state == State.QUESTION && question.isEmpty()) {
                    question = text;
                }
            }
        }

        void flush() {
            final String normalized = SupportTemplatesText.normalizedQuestion(question);
            final List<String> own = normalized.isEmpty() ? null : ownKeys.get(normalized);
            boolean didWriteOwnKeys = false;
            for (Section section : block) {
                if (own != null) {
                    if (section.state == State.KEYS) {
                        if (!didWriteOwnKeys) {
                            writeKeys(own);
                            didWriteOwnKeys = true;
                        }
                        continue;
                    } else if (section.state == State.VALUE && !didWriteOwnKeys) {
                        if (!own.isEmpty()) {
                            writeKeys(own);
                        }
                        didWriteOwnKeys = true;
                    }
                }
                write(section.lines);
            }
            block.clear();
            question = "";
        }

        private void writeKeys(List<String> keys) {
            output.append(KEYS_TOKEN).append(LINE_FEED);
            write(keys);
        }

        private void write(List<String> lines) {
            for (String line : lines) {
                output.append(line).append(LINE_FEED);
            }
        }
    }
}
