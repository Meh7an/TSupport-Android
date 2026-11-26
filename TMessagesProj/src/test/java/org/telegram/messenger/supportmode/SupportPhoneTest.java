package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportPhoneTest {

    @Test
    public void acceptsNumbersStartingWith424() {
        assertTrue(SupportPhone.isSupportPhone("424"));
        assertTrue(SupportPhone.isSupportPhone("42412"));
        assertTrue(SupportPhone.isSupportPhone("4241234567"));
    }

    @Test
    public void rejectsOtherPrefixes() {
        assertFalse(SupportPhone.isSupportPhone("42"));
        assertFalse(SupportPhone.isSupportPhone("4201234567"));
        assertFalse(SupportPhone.isSupportPhone("4211234567"));
        assertFalse(SupportPhone.isSupportPhone("4231234567"));
        assertFalse(SupportPhone.isSupportPhone("42777"));
        assertFalse(SupportPhone.isSupportPhone("14241234567"));
    }

    @Test
    public void rejectsMissingPhone() {
        assertFalse(SupportPhone.isSupportPhone(null));
        assertFalse(SupportPhone.isSupportPhone(""));
    }
}
