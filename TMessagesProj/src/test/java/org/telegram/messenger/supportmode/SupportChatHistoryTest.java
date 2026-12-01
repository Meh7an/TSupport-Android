package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SupportChatHistoryTest {

    private static final long NONE = SupportChatHistory.NO_TARGET;

    private static SupportChatHistory pushed(long... dialogIds) {
        final SupportChatHistory history = new SupportChatHistory();
        for (long dialogId : dialogIds) {
            history.push(dialogId);
        }
        return history;
    }

    @Test
    public void anEmptyHistoryHasNoTarget() {
        final SupportChatHistory history = new SupportChatHistory();
        assertEquals(NONE, history.target(-1));
        assertEquals(NONE, history.target(0));
        assertEquals(NONE, history.target(1));
    }

    @Test
    public void backAndForwardWalkTheChats() {
        final SupportChatHistory history = pushed(1, 2, 3);
        assertEquals(NONE, history.target(1));
        assertEquals(2, history.target(-1));
        history.move(-1);
        assertEquals(1, history.target(-1));
        assertEquals(3, history.target(1));
        history.move(-1);
        assertEquals(NONE, history.target(-1));
        history.move(1);
        history.move(1);
        assertEquals(NONE, history.target(1));
    }

    @Test
    public void aChatOutsideTheHistoryStepsFromTheCurrentEntry() {
        final SupportChatHistory history = pushed(1, 2, 3);
        history.move(-1);
        assertEquals(-1, history.steps(-1, 2));
        assertEquals(1, history.steps(1, 2));
        assertEquals(2, history.target(history.steps(-1, 9)));
        assertEquals(3, history.target(history.steps(1, 9)));
        final SupportChatHistory empty = new SupportChatHistory();
        assertEquals(NONE, empty.target(empty.steps(-1, 9)));
    }

    @Test
    public void movingPastAnEndChangesNothing() {
        final SupportChatHistory history = pushed(1);
        history.move(-1);
        history.move(1);
        assertEquals(0, history.position());
    }

    @Test
    public void theCurrentChatIsNotPushedTwice() {
        assertEquals(Collections.singletonList(1L), pushed(1, 1).dialogIds());
    }

    @Test
    public void landingOnAnEntryKeepsWhatIsAhead() {
        final SupportChatHistory history = pushed(1, 2);
        history.move(-1);
        history.push(1);
        assertEquals(2, history.target(1));
    }

    @Test
    public void sendingInANewChatDropsWhatIsAhead() {
        final SupportChatHistory history = pushed(1, 2, 3);
        history.move(-2);
        history.push(4);
        assertEquals(Arrays.asList(1L, 4L), history.dialogIds());
        assertEquals(NONE, history.target(1));
    }

    @Test
    public void aRevisitedChatMovesToTheNewestEntry() {
        final SupportChatHistory history = pushed(1, 2, 3, 1);
        assertEquals(Arrays.asList(2L, 3L, 1L), history.dialogIds());
        assertEquals(2, history.position());
        assertEquals(3, history.target(-1));
    }

    @Test
    public void aRevisitedChatBehindThePositionMovesToTheNewestEntry() {
        final SupportChatHistory history = pushed(1, 2, 3);
        history.move(-1);
        history.push(1);
        assertEquals(Arrays.asList(2L, 1L), history.dialogIds());
        assertEquals(1, history.position());
        assertEquals(NONE, history.target(1));
    }

    @Test
    public void theOldestEntryGoesPastTheLimit() {
        final SupportChatHistory history = new SupportChatHistory();
        for (long value = 1; value <= SupportChatHistory.LIMIT + 1; value++) {
            history.push(value);
        }
        assertEquals(SupportChatHistory.LIMIT, history.dialogIds().size());
        assertEquals(Long.valueOf(2), history.dialogIds().get(0));
        assertEquals(SupportChatHistory.LIMIT - 1, history.position());
        assertEquals(SupportChatHistory.LIMIT, history.target(-1));
    }

    @Test
    public void selectingAnEntryKeepsTheEntriesAhead() {
        final SupportChatHistory history = pushed(1, 2, 3);
        history.select(0, 1);
        assertEquals(0, history.position());
        assertEquals(2, history.target(1));
        history.select(1, 3);
        history.select(7, 1);
        assertEquals(0, history.position());
    }
}
