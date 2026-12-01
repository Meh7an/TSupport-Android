package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;

public class SupportActiveChatsTest {

    @Test
    public void rowsListTheWholeHistoryNewestFirst() {
        final SupportChatHistory history = new SupportChatHistory();
        history.push(1);
        history.push(2);
        history.push(3);
        history.move(-2);
        final ArrayList<SupportActiveChats.Row> rows =
            SupportActiveChats.rows(history.dialogIds(), dialogId -> true);
        assertEquals(3, rows.size());
        assertEquals(3, rows.get(0).dialogId);
        assertEquals(2, rows.get(0).index);
        assertEquals(1, rows.get(2).dialogId);
        assertEquals(0, rows.get(2).index);
    }

    @Test
    public void unknownChatsAreSkippedButKeepTheirIndexes() {
        final ArrayList<SupportActiveChats.Row> rows =
            SupportActiveChats.rows(Arrays.asList(1L, 2L, 3L), dialogId -> dialogId != 2);
        assertEquals(2, rows.size());
        assertEquals(3, rows.get(0).dialogId);
        assertEquals(1, rows.get(1).dialogId);
        assertEquals(0, rows.get(1).index);
    }

    @Test
    public void anEmptyHistoryHasNoRows() {
        assertTrue(SupportActiveChats.rows(Collections.emptyList(), dialogId -> true).isEmpty());
    }

    @Test
    public void tappingARowSelectsItsEntryAndKeepsWhatIsAhead() {
        final SupportChatHistory history = new SupportChatHistory();
        history.push(1);
        history.push(2);
        history.push(3);
        final SupportActiveChats.Row oldest =
            SupportActiveChats.rows(history.dialogIds(), dialogId -> true).get(2);
        history.select(oldest.index, oldest.dialogId);
        assertEquals(0, history.position());
        assertEquals(Arrays.asList(1L, 2L, 3L), history.dialogIds());
        assertEquals(2, history.target(1));
    }
}
