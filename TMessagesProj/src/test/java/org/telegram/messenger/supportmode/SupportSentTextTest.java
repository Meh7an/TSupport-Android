package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportSentTextTest {

    @Test
    public void appendedTagIsAChange() {
        assertTrue(SupportSentText.serverChanged("test", "test #tsfMehran"));
    }

    @Test
    public void sameTextIsNoChange() {
        assertFalse(SupportSentText.serverChanged("test", "test"));
    }

    @Test
    public void missingServerTextIsNoChange() {
        assertFalse(SupportSentText.serverChanged("test", null));
    }

    @Test
    public void emptyLocalTextMatchesEmptyServerText() {
        assertFalse(SupportSentText.serverChanged(null, ""));
        assertTrue(SupportSentText.serverChanged(null, "#tsfMehran"));
    }
}
