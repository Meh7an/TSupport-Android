package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportFocusSkipTest {

    @Test
    public void skipIsTakenOnceWithinItsWindow() {
        final SupportFocusSkip skip = new SupportFocusSkip();
        skip.skip(42, 1000);
        assertTrue(skip.take(42, 1000 + SupportFocusSkip.VALID_MS - 1));
        assertFalse(skip.take(42, 1001));
    }

    @Test
    public void expiredSkipIsConsumedButNotHonoured() {
        final SupportFocusSkip skip = new SupportFocusSkip();
        skip.skip(42, 1000);
        assertFalse(skip.take(42, 1000 + SupportFocusSkip.VALID_MS));
        assertFalse(skip.take(42, 1001));
        skip.skip(7, 5000);
        assertTrue(skip.take(7, 5001));
    }

    @Test
    public void skipForAnotherChatIsLeftUntouched() {
        final SupportFocusSkip skip = new SupportFocusSkip();
        skip.skip(42, 1000);
        assertFalse(skip.take(7, 1001));
        assertTrue(skip.take(42, 1002));
    }

    @Test
    public void newSkipReplacesTheOld() {
        final SupportFocusSkip skip = new SupportFocusSkip();
        skip.skip(42, 1000);
        skip.skip(7, 1500);
        assertFalse(skip.take(42, 1600));
        assertTrue(skip.take(7, 1600));
    }

    @Test
    public void clearDropsTheSkip() {
        final SupportFocusSkip skip = new SupportFocusSkip();
        skip.skip(42, 1000);
        skip.clear();
        assertFalse(skip.take(42, 1001));
    }

    @Test
    public void nothingStoredTakesNothing() {
        assertFalse(new SupportFocusSkip().take(0, 0));
    }
}
