package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportDonePressTest {

    @Test
    public void releaseBeforeTheLimitIsDone() {
        final SupportDonePress press = new SupportDonePress();
        press.down();
        assertEquals(SupportDonePress.Action.DONE, press.up());
        assertEquals(SupportDonePress.Action.NONE, press.holdDue());
    }

    @Test
    public void reachingTheLimitIsAHoldAndTheReleaseIsLeftToRecording() {
        final SupportDonePress press = new SupportDonePress();
        press.down();
        assertEquals(SupportDonePress.Action.HOLD, press.holdDue());
        assertEquals(SupportDonePress.Action.NONE, press.up());
    }

    @Test
    public void cancelEndsThePressWithoutAction() {
        final SupportDonePress press = new SupportDonePress();
        press.down();
        assertTrue(press.cancel());
        assertFalse(press.isPressed());
        assertEquals(SupportDonePress.Action.NONE, press.up());
        assertEquals(SupportDonePress.Action.NONE, press.holdDue());
    }

    @Test
    public void nothingHappensWithoutAPress() {
        final SupportDonePress press = new SupportDonePress();
        assertFalse(press.cancel());
        assertEquals(SupportDonePress.Action.NONE, press.up());
        assertEquals(SupportDonePress.Action.NONE, press.holdDue());
    }
}
