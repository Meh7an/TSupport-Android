package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SupportClaimTextTest {

    private static final int NOW = 1762160000;
    private static final long OWN_TAG = 3735928559L;

    @Test
    public void formatMatchesTDesktop() {
        assertEquals(
            "t:1762160060;u:3735928559;n:Agent",
            SupportClaimText.format(NOW, OWN_TAG, "Agent")
        );
    }

    @Test
    public void tagIsTheLow32BitsOfTheInstallationTag() {
        assertEquals(0xDEADBEEFL, SupportClaimText.ownTag(0x12345678DEADBEEFL));
        assertEquals(0xFFFFFFFFL, SupportClaimText.ownTag(-1L));
    }

    @Test
    public void nameFallbackMatchesTDesktop() {
        assertEquals("[rand^18446744073709551615]", SupportClaimText.fallbackName(-1L));
        assertEquals("[rand^42]", SupportClaimText.fallbackName(42L));
        assertEquals(
            "[rand^9223372036854775808]",
            SupportClaimText.fallbackName(Long.MIN_VALUE)
        );
    }

    @Test
    public void nameNormalisation() {
        assertEquals("a_b_c", SupportClaimText.normalizedName("a:b;c"));
        assertEquals("Plain Name", SupportClaimText.normalizedName("Plain Name"));
    }

    @Test
    public void ownFormatRoundTrips() {
        final String text =
            SupportClaimText.format(NOW, 42, SupportClaimText.normalizedName("Agent: One"));

        assertEquals(42, SupportClaimText.parseTag(text, NOW));
        assertEquals("Agent_ One", SupportClaimText.parseName(text, NOW));
        assertEquals(NOW + 60, SupportClaimText.heldBySomeoneTill(text, NOW, OWN_TAG));
        assertEquals(0, SupportClaimText.heldBySomeoneTill(text, NOW, 42));
    }

    @Test
    public void expiryComesOnlyFromT() {
        final String text = "t:1762160000;u:5;n:x";

        assertEquals(5, SupportClaimText.parseTag(text, NOW));
        assertEquals(0, SupportClaimText.parseTag(text, NOW + 1));
        assertEquals("", SupportClaimText.parseName(text, NOW + 1));
        assertEquals(0, SupportClaimText.heldBySomeoneTill(text, NOW + 1, OWN_TAG));
        assertEquals(0, SupportClaimText.parseTag("u:5;n:x", NOW));
        assertEquals(0, SupportClaimText.parseTag("t:soon;u:5;n:x", NOW));
    }

    @Test
    public void partsInAnyOrder() {
        final String text = "n:x;u:5;t:1762160060";

        assertEquals(5, SupportClaimText.parseTag(text, NOW));
        assertEquals("x", SupportClaimText.parseName(text, NOW));
        assertEquals(NOW + 60, SupportClaimText.heldBySomeoneTill(text, NOW, OWN_TAG));
    }

    @Test
    public void tdesktopQuirks() {
        assertEquals(0, SupportClaimText.parseTag("t:1762160060;u:abc;n:x", NOW));
        assertEquals(
            NOW + 60,
            SupportClaimText.heldBySomeoneTill("t:1762160060;u:abc;n:x", NOW, OWN_TAG)
        );
        assertEquals(0, SupportClaimText.heldBySomeoneTill("t:1762160060;n:x", NOW, OWN_TAG));
        assertEquals(
            "second",
            SupportClaimText.parseName("t:1762160060;u:5;n:first;n:second", NOW)
        );
        assertEquals(0, SupportClaimText.parseTag("Hello there", NOW));
        assertEquals(0, SupportClaimText.heldBySomeoneTill("Hello there", NOW, OWN_TAG));
    }

    @Test
    public void outOfRangeNumbersReadAsZero() {
        assertEquals(0, SupportClaimText.parseTag("t:1762160060;u:4294967296", NOW));
        assertEquals(0, SupportClaimText.parseTag("t:1762160060;u:-1", NOW));
        assertEquals(0, SupportClaimText.parseTag("t:99999999999;u:5", NOW));
        assertEquals(4294967295L, SupportClaimText.parseTag("t:1762160060;u:4294967295", NOW));
    }

    @Test
    public void occupationBySomeoneAndByMe() {
        final String other = "t:1762160060;u:5;n:Other";
        final String mine = "t:1762160060;u:3735928559;n:Me";

        assertEquals(
            new SupportClaimText.Claim(NOW + 60, "Other"),
            SupportClaimText.bySomeone(other, NOW, OWN_TAG)
        );
        assertNull(SupportClaimText.bySomeone(mine, NOW, OWN_TAG));
        assertNull(SupportClaimText.bySomeone(null, NOW, OWN_TAG));
        assertTrue(SupportClaimText.isMine(mine, NOW, OWN_TAG));
        assertFalse(SupportClaimText.isMine(other, NOW, OWN_TAG));
        assertFalse(SupportClaimText.isMine(mine, NOW + 61, OWN_TAG));
        assertFalse(SupportClaimText.isMine(null, NOW, OWN_TAG));
    }

    @Test
    public void trackedChats() {
        final long self = 1;

        assertTrue(SupportClaimText.tracks(119474480, self, false));
        assertFalse(SupportClaimText.tracks(119474480, self, true));
        assertFalse(SupportClaimText.tracks(self, self, false));
        assertFalse(SupportClaimText.tracks(777000, self, false));
        assertFalse(SupportClaimText.tracks(333000, self, false));
        assertFalse(SupportClaimText.tracks(-5, self, false));
        assertFalse(SupportClaimText.tracks(-1000000000005L, self, false));
        assertFalse(SupportClaimText.tracks(0, self, false));
    }

    @Test
    public void lineShowsNameOnlyForRealNames() {
        assertTrue(new SupportClaimText.Claim(NOW, "Agent").showsName());
        assertFalse(new SupportClaimText.Claim(NOW, "").showsName());
        assertFalse(new SupportClaimText.Claim(NOW, "[rand^42]").showsName());
    }
}
