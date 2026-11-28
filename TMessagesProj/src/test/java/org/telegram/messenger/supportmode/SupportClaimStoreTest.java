package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

import java.util.Random;

public class SupportClaimStoreTest {

    private static final class SequenceRandom extends Random {
        private final long[] values;
        private int index;

        SequenceRandom(long... values) {
            this.values = values;
        }

        @Override
        public long nextLong() {
            return values[index++];
        }
    }

    @Test
    public void tagIsCreatedOnceAndKept() {
        final MapStore store = new MapStore();
        final SupportClaimStore claims = new SupportClaimStore(store, new SequenceRandom(-5L, 7L));

        final long first = claims.installationTag();
        final long second = claims.installationTag();

        assertEquals(-5L, first);
        assertEquals(first, second);
        assertEquals("-5", store.values.get(SupportClaimStore.KEY_INSTALLATION_TAG));
    }

    @Test
    public void tagIsReadFromAnEarlierLaunch() {
        final MapStore store = new MapStore();
        store.values.put(SupportClaimStore.KEY_INSTALLATION_TAG, "123456789012");

        final SupportClaimStore claims = new SupportClaimStore(store, new SequenceRandom());

        assertEquals(123456789012L, claims.installationTag());
    }

    @Test
    public void tagIsRegeneratedUntilItsLow32BitsAreNonZero() {
        final SupportClaimStore claims = new SupportClaimStore(
            new MapStore(),
            new SequenceRandom(0L, 0x1234567800000000L, 0x1234567800000001L)
        );

        final long tag = claims.installationTag();

        assertEquals(0x1234567800000001L, tag);
        assertNotEquals(0L, SupportClaimText.ownTag(tag));
    }

    @Test
    public void unreadableTagIsReplaced() {
        final MapStore store = new MapStore();
        store.values.put(SupportClaimStore.KEY_INSTALLATION_TAG, "not a number");

        final SupportClaimStore claims = new SupportClaimStore(store, new SequenceRandom(9L));

        assertEquals(9L, claims.installationTag());
        assertEquals("9", store.values.get(SupportClaimStore.KEY_INSTALLATION_TAG));
    }
}
