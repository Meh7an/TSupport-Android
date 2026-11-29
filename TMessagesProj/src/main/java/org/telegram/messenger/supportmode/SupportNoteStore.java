package org.telegram.messenger.supportmode;

import java.util.ArrayList;
import java.util.HashMap;

public final class SupportNoteStore<N, C> {

    public interface Request {
        void cancel();
    }

    public interface Reply<N> {
        void done(boolean ok, N note);
    }

    public interface Sender<N, C> {
        Request send(C content, Reply<N> reply);
    }

    public interface Changes {
        void onChanged(long userId);
    }

    public interface Done {
        void onDone(boolean saved);
    }

    private final class Save {
        final C content;
        final ArrayList<Done> callers = new ArrayList<>();
        Request request;
        boolean finished;

        Save(C content) {
            this.content = content;
        }
    }

    private final HashMap<Long, N> notes = new HashMap<>();
    private final HashMap<Long, Save> saves = new HashMap<>();
    private final Changes changes;

    public SupportNoteStore(Changes changes) {
        this.changes = changes;
    }

    public N get(long userId) {
        return notes.get(userId);
    }

    public void apply(long userId, N note) {
        final N current = notes.get(userId);
        if (current == null ? note == null : current.equals(note)) {
            return;
        }
        if (note == null) {
            notes.remove(userId);
        } else {
            notes.put(userId, note);
        }
        changes.onChanged(userId);
    }

    public void save(long userId, C content, Sender<N, C> sender, Done done) {
        final Save existing = saves.get(userId);
        if (existing != null && existing.content.equals(content)) {
            existing.callers.add(done);
            return;
        }
        final Save save = new Save(content);
        save.callers.add(done);
        saves.put(userId, save);
        if (existing != null) {
            if (existing.request != null) {
                existing.request.cancel();
            }
            finish(existing, true);
        }
        save.request = sender.send(content, (ok, note) -> {
            if (save.finished) {
                return;
            }
            if (saves.get(userId) == save) {
                saves.remove(userId);
            }
            if (ok) {
                apply(userId, note);
            }
            finish(save, ok);
        });
    }

    public void clear() {
        for (Save save : saves.values()) {
            if (save.request != null) {
                save.request.cancel();
            }
            save.finished = true;
        }
        saves.clear();
        notes.clear();
    }

    private void finish(Save save, boolean saved) {
        if (save.finished) {
            return;
        }
        save.finished = true;
        for (Done done : save.callers) {
            done.onDone(saved);
        }
    }
}
