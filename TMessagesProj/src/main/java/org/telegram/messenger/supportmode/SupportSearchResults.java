package org.telegram.messenger.supportmode;

import java.lang.ref.WeakReference;

public final class SupportSearchResults {

    public interface Source {
        long[] resultChats();
    }

    private WeakReference<Source> owner;

    void set(Source source) {
        owner = new WeakReference<>(source);
    }

    void clear(Source source) {
        if (owner != null && owner.get() == source) {
            owner = null;
        }
    }

    void reset() {
        owner = null;
    }

    long[] chats() {
        final Source source = owner == null ? null : owner.get();
        return source == null ? null : source.resultChats();
    }
}
