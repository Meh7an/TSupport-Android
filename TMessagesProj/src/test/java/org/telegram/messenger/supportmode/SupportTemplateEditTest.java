package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

public class SupportTemplateEditTest {

    private static final SupportTemplatesQuestion ORIGINAL = SupportTemplatesEdits.question(
        "Hello", Arrays.asList("Hi", "hey"), "Answer"
    );

    private static String text(byte[] data) {
        return new String(data, StandardCharsets.UTF_8);
    }

    private static byte[] bytes(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    @Test
    public void anEditOfTheSameFieldsIsEmpty() {
        final SupportTemplateEdit edit = SupportTemplateEdit.of(
            ORIGINAL, " Hello ", Arrays.asList("hi", " HEY "), "Answer\r\n"
        );
        assertTrue(edit.isEmpty());
    }

    @Test
    public void anEditKeepsOnlyTheChangedParts() {
        final SupportTemplateEdit edit = SupportTemplateEdit.of(
            ORIGINAL, "Hello", Arrays.asList("hey", "new"), "Other"
        );
        assertEquals(new SupportTemplateEdit(
            null, "Other", Collections.singletonList("new"), Collections.singletonList("Hi"), false
        ), edit);
        assertEquals(
            SupportTemplatesEdits.question("Hello", Arrays.asList("hey", "new"), "Other"),
            edit.applied(ORIGINAL)
        );
    }

    @Test
    public void anAddedKeyAlreadyInTheFileIsNotAddedTwice() {
        final SupportTemplateEdit edit = new SupportTemplateEdit(
            null, null, Arrays.asList("HI", "x"), Collections.emptyList(), false
        );
        assertEquals(Arrays.asList("Hi", "hey", "x"), edit.applied(ORIGINAL).originalKeys);
    }

    @Test
    public void theRemovalIsNotEmpty() {
        assertFalse(SupportTemplateEdit.REMOVAL.isEmpty());
        assertTrue(SupportTemplateEdit.REMOVAL.isRemoved);
    }

    @Test
    public void anOldFullEditStillDecodes() {
        final Map<String, Map<String, SupportTemplateEdit>> edits =
            SupportTemplatesLocal.decodeEdits(bytes(
                "{\"f\":{\"q\":{\"question\":\"Q\",\"keys\":[\"k\"],\"value\":\"V\","
                    + "\"isRemoved\":false}}}"
            ));
        assertEquals(
            new SupportTemplateEdit(
                "Q", "V", Collections.emptyList(), Collections.emptyList(), false
            ),
            edits.get("f").get("q")
        );
    }

    @Test
    public void editsAreWrittenWithSortedKeysAndReadBack() {
        final Map<String, Map<String, SupportTemplateEdit>> edits = new TreeMap<>();
        final Map<String, SupportTemplateEdit> file = new TreeMap<>();
        file.put("b", SupportTemplateEdit.REMOVAL);
        file.put("a", new SupportTemplateEdit(
            null, "V", Collections.singletonList("<k>"), Collections.emptyList(), false
        ));
        edits.put("tl_one.txt", file);
        final byte[] data = SupportTemplatesLocal.encodeEdits(edits);
        assertEquals(
            "{\"tl_one.txt\":{\"a\":{\"addedKeys\":[\"<k>\"],\"isRemoved\":false,"
                + "\"removedKeys\":[],\"value\":\"V\"},\"b\":{\"addedKeys\":[],"
                + "\"isRemoved\":true,\"removedKeys\":[]}}}",
            text(data)
        );
        assertEquals(edits, SupportTemplatesLocal.decodeEdits(data));
    }

    @Test
    public void ownTemplatesAreWrittenInOrderAndReadBack() {
        final List<SupportOwnTemplate> own = Arrays.asList(
            new SupportOwnTemplate("2", "", Collections.singletonList("k"), "V"),
            new SupportOwnTemplate("1", "Q", Collections.emptyList(), "W")
        );
        final byte[] data = SupportTemplatesLocal.encodeOwn(own);
        assertEquals(
            "[{\"id\":\"2\",\"keys\":[\"k\"],\"question\":\"\",\"value\":\"V\"},"
                + "{\"id\":\"1\",\"keys\":[],\"question\":\"Q\",\"value\":\"W\"}]",
            text(data)
        );
        assertEquals(own, SupportTemplatesLocal.decodeOwn(data));
    }

    @Test(expected = RuntimeException.class)
    public void anOwnTemplateWithoutKeysIsRefused() {
        SupportTemplatesLocal.decodeOwn(
            bytes("[{\"id\":\"1\",\"question\":\"Q\",\"value\":\"V\"}]")
        );
    }

    @Test(expected = RuntimeException.class)
    public void brokenJsonIsRefused() {
        SupportTemplatesLocal.decodeEdits(bytes("{\"f\":"));
    }

    @Test
    public void aNewIdIsSixteenHexDigitsAndNeverZero() {
        final Random random = new Random() {
            private int calls;

            @Override
            public long nextLong() {
                return calls++ == 0 ? 0 : 0xABL;
            }
        };
        assertEquals("00000000000000ab", SupportOwnTemplate.newId(random));
        assertEquals(16, SupportOwnTemplate.newId(new Random(7)).length());
        assertTrue(SupportOwnTemplate.newId(new Random(7)).matches("[0-9a-f]{16}"));
    }

    @Test
    public void anOwnTemplateIsTrimmedAsAQuestion() {
        final SupportOwnTemplate template = new SupportOwnTemplate(
            "1", " Q ", Arrays.asList(" k ", " "), "V\n\n"
        );
        assertEquals(
            new SupportTemplatesQuestion("Q", Collections.singletonList("k"),
                Collections.singletonList("k"), "V"),
            template.asQuestion()
        );
    }
}
