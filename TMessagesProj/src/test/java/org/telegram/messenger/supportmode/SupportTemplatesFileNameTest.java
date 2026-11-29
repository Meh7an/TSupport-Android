package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportTemplatesFileNameTest {

    @Test
    public void normalizationTrimsAndAddsThePrefixAndSuffix() {
        assertEquals("tl_billing.txt", SupportTemplatesFile.normalizedName(" billing "));
        assertEquals("TL_billing.TXT", SupportTemplatesFile.normalizedName("TL_billing.TXT"));
        assertEquals("tl_billing.txt", SupportTemplatesFile.normalizedName("tl_billing"));
        assertEquals("tl_billing.txt", SupportTemplatesFile.normalizedName("billing.txt"));
        assertEquals("tl_billing.txt", SupportTemplatesFile.normalizedName("\n tl_billing.txt\t"));
    }

    @Test
    public void normalizationOfBlankAndBareNamesGivesInvalidNames() {
        assertEquals("tl_.txt", SupportTemplatesFile.normalizedName("  "));
        assertEquals("tl_.txt", SupportTemplatesFile.normalizedName("tl_"));
        assertEquals("tl_.txt", SupportTemplatesFile.normalizedName(".txt"));
        assertFalse(SupportTemplatesFile.isValidName(SupportTemplatesFile.normalizedName(" ")));
    }

    @Test
    public void validNamesMatchThePatternWithoutSlashes() {
        assertTrue(SupportTemplatesFile.isValidName("tl_billing.txt"));
        assertTrue(SupportTemplatesFile.isValidName("TL_Billing.TXT"));
        assertTrue(SupportTemplatesFile.isValidName("tl_a b.txt"));
        assertFalse(SupportTemplatesFile.isValidName("notes.txt"));
        assertFalse(SupportTemplatesFile.isValidName("tl_notes.md"));
        assertFalse(SupportTemplatesFile.isValidName("tl_a/b.txt"));
        assertFalse(SupportTemplatesFile.isValidName("tl_.txt"));
        assertFalse(SupportTemplatesFile.isValidName("TL_.TXT"));
    }
}
