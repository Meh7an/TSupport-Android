package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.lines;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.parse;
import static org.telegram.messenger.supportmode.SupportTemplatesTesting.questions;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class SupportTemplatesUpdateTest {

    static final String EXISTING_FILE = lines(
        "{URL}",
        "https://example.com/tl_main.txt",
        "",
        "{QUESTION}",
        "Reset password",
        "{KEYS}",
        "own reset",
        "Own Pass",
        "{VALUE}",
        "Open Settings.",
        "",
        "{QUESTION}",
        "Refund",
        "{KEYS}",
        "own refund",
        "{VALUE}",
        "Write to billing.",
        "",
        "{QUESTION}",
        "Old question",
        "{KEYS}",
        "own old",
        "{VALUE}",
        "Old answer."
    );

    static final String DOWNLOADED_FILE = lines(
        "{URL}",
        "https://attacker.example/other.txt",
        "",
        "{QUESTION}",
        "Reset password",
        "{KEYS}",
        "remote reset",
        "{VALUE}",
        "Open Settings, then Reset.",
        "",
        "{QUESTION}",
        "Refund",
        "{KEYS}",
        "remote refund",
        "{VALUE}",
        "Write to billing.",
        "",
        "{QUESTION}",
        "New question",
        "{KEYS}",
        "remote new",
        "{VALUE}",
        "New answer."
    );

    private static final SupportTemplatesNoticeText.Texts ENGLISH =
        new SupportTemplatesNoticeText.Texts() {
            @Override
            public String title(String name) {
                return "Template file '" + name + "' updated!";
            }

            @Override
            public String added() {
                return "-------- Added --------";
            }

            @Override
            public String modified() {
                return "-------- Modified --------";
            }

            @Override
            public String removed() {
                return "-------- Removed --------";
            }

            @Override
            public String question(String question) {
                return "Q: " + question;
            }

            @Override
            public String keys(String keys) {
                return "K: " + keys;
            }

            @Override
            public String answer(String answer) {
                return "A: " + answer;
            }

            @Override
            public String oldFile(String name) {
                return "(old file saved at '" + name + ".old')";
            }
        };

    private static SupportTemplatesDelta mainDelta() {
        final SupportTemplatesFile existing = parse(EXISTING_FILE);
        final SupportTemplatesFile merged =
            SupportTemplatesUpdate.keepingOwnData(parse(DOWNLOADED_FILE), existing);
        return SupportTemplatesUpdate.delta(existing, merged);
    }

    private static final class Rewritten {
        final String text;
        final SupportTemplatesFile parsed;
        final SupportTemplatesFile merged;

        Rewritten(String text, SupportTemplatesFile parsed, SupportTemplatesFile merged) {
            this.text = text;
            this.parsed = parsed;
            this.merged = merged;
        }
    }

    private static Rewritten rewritten(String downloaded, String existing) {
        final SupportTemplatesFile was = parse(existing);
        final SupportTemplatesFile merged =
            SupportTemplatesUpdate.keepingOwnData(parse(downloaded), was);
        final SupportTemplatesDelta delta = SupportTemplatesUpdate.delta(was, merged);
        final byte[] data = SupportTemplatesUpdate.rewrittenFile(
            downloaded.getBytes(StandardCharsets.UTF_8), was.url, delta.keys
        );
        return new Rewritten(
            new String(data, StandardCharsets.UTF_8),
            SupportTemplatesFile.parse(data),
            merged
        );
    }

    private static List<String> trimmedValues(List<SupportTemplatesQuestion> results) {
        final List<String> values = new ArrayList<>();
        for (SupportTemplatesQuestion result : results) {
            values.add(SupportTemplatesText.trimmed(result.value));
        }
        return values;
    }

    @Test
    public void deltaListsAddedChangedAndRemovedByQuestion() {
        final SupportTemplatesDelta delta = mainDelta();
        assertEquals(Collections.singletonList("New question"), questions(delta.added));
        assertEquals(Collections.singletonList("Reset password"), questions(delta.changed));
        assertEquals(Collections.singletonList("Old question"), questions(delta.removed));
        assertEquals(Arrays.asList("own reset", "Own Pass"), delta.keys.get("resetpassword"));
    }

    @Test
    public void onlyRemoteKeysChangingIsNoUpdate() {
        final SupportTemplatesFile existing = parse("{QUESTION}\nA\n{KEYS}\nown\n{VALUE}\nB");
        final SupportTemplatesFile merged = SupportTemplatesUpdate.keepingOwnData(
            parse("{QUESTION}\nA\n{KEYS}\nremote\n{VALUE}\nB"), existing
        );
        assertTrue(SupportTemplatesUpdate.delta(existing, merged).isEmpty());
    }

    @Test
    public void ownKeysAndUrlSurviveAndNewQuestionsKeepRemoteKeys() {
        final SupportTemplatesFile merged = SupportTemplatesUpdate.keepingOwnData(
            parse(DOWNLOADED_FILE), parse(EXISTING_FILE)
        );
        assertEquals("https://example.com/tl_main.txt", merged.url);
        final SupportTemplatesQuestion reset = merged.questions.get("resetpassword");
        assertEquals(Arrays.asList("own reset", "Own Pass"), reset.originalKeys);
        assertEquals(Arrays.asList("own reset", "own pass"), reset.normalizedKeys);
        assertEquals("Open Settings, then Reset.", reset.value);
        assertEquals(
            Collections.singletonList("remote new"),
            merged.questions.get("newquestion").originalKeys
        );
    }

    @Test
    public void deltaListsAddedModifiedAndRemovedQuestions() {
        final SupportTemplatesDelta delta = mainDelta();
        assertEquals(Collections.singletonList("New question"), questions(delta.added));
        assertEquals(
            Collections.singletonList(Collections.singletonList("remote new")),
            Collections.singletonList(delta.added.get(0).originalKeys)
        );
        assertEquals(Collections.singletonList("New answer."), trimmedValues(delta.added));
        assertEquals(Collections.singletonList("Reset password"), questions(delta.changed));
        assertEquals(
            Collections.singletonList("Open Settings, then Reset."),
            trimmedValues(delta.changed)
        );
        assertEquals(Collections.singletonList("Old question"), questions(delta.removed));
    }

    @Test
    public void noticePartsCutAtNewlinesWithinTheLimit() {
        assertEquals(
            Arrays.asList("aaaa", "bbbb", "cccc"),
            SupportTemplatesUpdate.noticeParts("aaaa\nbbbb\ncccc", 6)
        );
        assertEquals(
            Collections.singletonList("short"),
            SupportTemplatesUpdate.noticeParts("short", SupportTemplatesUpdate.NOTICE_PART_LIMIT)
        );
    }

    @Test
    public void noticePartsKeepASurrogatePairWhole() {
        final String text = "abc😀def";
        final List<String> parts = SupportTemplatesUpdate.noticeParts(text, 4);
        assertEquals(text, String.join("", parts));
        for (String part : parts) {
            assertFalse(Character.isHighSurrogate(part.charAt(part.length() - 1)));
        }
    }

    @Test
    public void noticeTextListsEverySection() {
        assertEquals(
            lines(
                "Template file 'tl_main.txt' updated!",
                "",
                "-------- Added --------",
                "",
                "Q: New question",
                "K: remote new",
                "A: New answer.",
                "",
                "-------- Modified --------",
                "",
                "Q: Reset password",
                "A: Open Settings, then Reset.",
                "",
                "-------- Removed --------",
                "",
                "Q: Old question",
                "",
                "(old file saved at 'tl_main.txt.old')"
            ),
            SupportTemplatesNoticeText.build(ENGLISH, "tl_main.txt", mainDelta())
        );
    }

    @Test
    public void rewriteHasOwnUrlAndKeysAndTheRemoteValues() {
        final Rewritten result = rewritten(DOWNLOADED_FILE, EXISTING_FILE);
        assertEquals(result.merged, result.parsed);
        assertFalse(result.text.contains("attacker.example"));
        assertFalse(result.text.contains("remote reset"));
        assertTrue(result.text.startsWith(
            "{URL}\nhttps://example.com/tl_main.txt\n\n{QUESTION}\n"
        ));
    }

    @Test
    public void ownKeysSurviveARemoteBlockWithoutKeys() {
        final Rewritten result = rewritten(
            "{QUESTION}\nA\n{VALUE}\nNew",
            "{URL}\nu\n{QUESTION}\nA\n{KEYS}\nown\n{VALUE}\nOld"
        );
        assertEquals(
            Collections.singletonList("own"),
            result.parsed.questions.get("a").originalKeys
        );
        assertEquals("New", result.parsed.questions.get("a").value);
    }

    @Test
    public void ownKeysSurviveKeysBeforeTheQuestion() {
        final Rewritten result = rewritten(
            "{KEYS}\nremote\n{QUESTION}\nA\n{VALUE}\nNew",
            "{URL}\nu\n{QUESTION}\nA\n{KEYS}\nown\n{VALUE}\nOld"
        );
        assertEquals(
            Collections.singletonList("own"),
            result.parsed.questions.get("a").originalKeys
        );
        assertFalse(result.text.contains("remote"));
    }

    @Test
    public void emptyOwnKeysStayEmpty() {
        final Rewritten result = rewritten(
            "{QUESTION}\nA\n{KEYS}\nremote\n{VALUE}\nNew",
            "{URL}\nu\n{QUESTION}\nA\n{VALUE}\nOld"
        );
        assertEquals(Collections.emptyList(), result.parsed.questions.get("a").originalKeys);
        assertEquals(result.merged, result.parsed);
    }

    @Test
    public void newQuestionWritesRemoteKeysAndMultilineValueSurvives() {
        final Rewritten result = rewritten(
            "{QUESTION}\nB\n{KEYS}\nremote\n{VALUE}\nLine one\n\nLine two",
            "{URL}\nu\n{QUESTION}\nA\n{VALUE}\nOld"
        );
        assertEquals(
            Collections.singletonList("remote"),
            result.parsed.questions.get("b").originalKeys
        );
        assertEquals("Line one\n\nLine two", result.parsed.questions.get("b").value);
    }

    @Test
    public void leadingByteOrderMarkIsSkipped() {
        final byte[] text = "{URL}\nhttps://example.com/a.txt\n{QUESTION}\nA\n{VALUE}\nB"
            .getBytes(StandardCharsets.UTF_8);
        final byte[] data = new byte[text.length + 3];
        data[0] = (byte) 0xEF;
        data[1] = (byte) 0xBB;
        data[2] = (byte) 0xBF;
        System.arraycopy(text, 0, data, 3, text.length);
        final SupportTemplatesFile file = SupportTemplatesFile.parse(data);
        assertEquals("https://example.com/a.txt", file.url);
        assertEquals("B", file.questions.get("a").value);
    }
}
