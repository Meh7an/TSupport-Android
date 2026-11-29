package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class SupportNoteStoreTest {

    private static final long USER = 1001;
    private static final long OTHER_USER = 1002;

    private final List<Long> changed = new ArrayList<>();
    private final SupportNoteStore<String, String> store = new SupportNoteStore<>(changed::add);

    private static final class PendingSender implements SupportNoteStore.Sender<String, String> {
        final List<String> sent = new ArrayList<>();
        final List<SupportNoteStore.Reply<String>> replies = new ArrayList<>();
        final List<Boolean> cancelled = new ArrayList<>();

        @Override
        public SupportNoteStore.Request send(String content, SupportNoteStore.Reply<String> reply) {
            final int index = sent.size();
            sent.add(content);
            replies.add(reply);
            cancelled.add(false);
            return () -> cancelled.set(index, true);
        }
    }

    private static SupportNoteStore.Sender<String, String> answering(boolean ok, String note) {
        return (content, reply) -> {
            reply.done(ok, note);
            return () -> {
            };
        };
    }

    @Test
    public void applyStoresAndRemoves() {
        store.apply(USER, "note");
        assertEquals("note", store.get(USER));
        store.apply(USER, "note");
        store.apply(OTHER_USER, "other");
        store.apply(USER, null);
        assertNull(store.get(USER));
        assertEquals("other", store.get(OTHER_USER));
        assertEquals(Arrays.asList(USER, OTHER_USER, USER), changed);
    }

    @Test
    public void saveAppliesTheResult() {
        final List<Boolean> results = new ArrayList<>();
        store.save(USER, "note", answering(true, "stored note"), results::add);
        assertEquals(Arrays.asList(true), results);
        assertEquals("stored note", store.get(USER));
    }

    @Test
    public void sameTextWhileSavingJoinsTheSave() {
        final PendingSender sender = new PendingSender();
        final List<Boolean> results = new ArrayList<>();
        store.save(USER, "note", sender, results::add);
        store.save(USER, "note", sender, results::add);
        assertEquals(1, sender.sent.size());
        assertTrue(results.isEmpty());
        sender.replies.get(0).done(true, "note");
        assertEquals(Arrays.asList(true, true), results);
        assertEquals("note", store.get(USER));
    }

    @Test
    public void differentTextReplacesTheSave() {
        final PendingSender sender = new PendingSender();
        final List<Boolean> first = new ArrayList<>();
        final List<Boolean> second = new ArrayList<>();
        store.save(USER, "old", sender, first::add);
        store.save(USER, "new", sender, second::add);
        assertEquals(Arrays.asList("old", "new"), sender.sent);
        assertTrue(sender.cancelled.get(0));
        assertEquals(Arrays.asList(true), first);
        sender.replies.get(0).done(true, "old");
        assertNull(store.get(USER));
        sender.replies.get(1).done(true, "new");
        assertEquals(Arrays.asList(true), second);
        assertEquals("new", store.get(USER));
    }

    @Test
    public void failureIsReportedAndKeepsTheNote() {
        store.apply(USER, "note");
        final List<Boolean> results = new ArrayList<>();
        store.save(USER, "new", answering(false, null), results::add);
        assertEquals(Arrays.asList(false), results);
        assertEquals("note", store.get(USER));
    }

    @Test
    public void sameTextAfterAFinishedSaveSendsAgain() {
        final PendingSender sender = new PendingSender();
        store.save(USER, "note", sender, saved -> {
        });
        sender.replies.get(0).done(true, "note");
        store.save(USER, "note", sender, saved -> {
        });
        assertEquals(2, sender.sent.size());
    }

    @Test
    public void emptyAnswerRemovesTheNote() {
        store.apply(USER, "note");
        store.save(USER, "", answering(true, null), saved -> {
        });
        assertNull(store.get(USER));
    }

    @Test
    public void clearDropsNotesAndCancelsSaves() {
        final PendingSender sender = new PendingSender();
        final List<Boolean> results = new ArrayList<>();
        store.apply(USER, "note");
        store.save(OTHER_USER, "new", sender, results::add);
        store.clear();
        assertNull(store.get(USER));
        assertTrue(sender.cancelled.get(0));
        sender.replies.get(0).done(true, "new");
        assertNull(store.get(OTHER_USER));
        assertFalse(results.contains(true));
    }
}
