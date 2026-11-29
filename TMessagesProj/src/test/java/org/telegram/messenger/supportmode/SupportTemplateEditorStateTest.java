package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SupportTemplateEditorStateTest {

    @Test
    public void keysLoadedFromAFileAreDeduplicated() {
        final SupportTemplateEditorState state = new SupportTemplateEditorState(
            "Q", Arrays.asList("Key", "key", " KEY ", "other"), "V"
        );
        assertEquals(Arrays.asList("Key", "other"), state.keys());
    }

    @Test
    public void anEmptyOrPresentKeyIsIgnored() {
        final SupportTemplateEditorState state = SupportTemplateEditorState.empty();
        state.pendingKey = "abc";
        assertTrue(state.addKey("abc"));
        assertEquals("", state.pendingKey);
        assertFalse(state.addKey("ABC"));
        assertFalse(state.addKey("  "));
        assertEquals(Collections.singletonList("abc"), state.keys());
        state.removeKey("abc");
        assertEquals(Collections.emptyList(), state.keys());
    }

    @Test
    public void theTypedKeyCountsOnDone() {
        final SupportTemplateEditorState state = SupportTemplateEditorState.empty();
        state.value = "Answer";
        assertFalse(state.canSave());
        state.pendingKey = "  typed ";
        assertTrue(state.canSave());
        assertEquals(Collections.singletonList("typed"), state.keyList());
        assertEquals(Collections.emptyList(), state.keys());
    }

    @Test
    public void doneNeedsAnAnswerAndAQuestionOrAKey() {
        final SupportTemplateEditorState state = SupportTemplateEditorState.empty();
        state.question = "Question";
        state.value = " \r\n\r\n";
        assertFalse(state.canSave());
        state.value = "Answer\n";
        assertTrue(state.canSave());
        state.question = "  ";
        assertFalse(state.canSave());
        state.addKey("k");
        assertTrue(state.canSave());
    }
}
