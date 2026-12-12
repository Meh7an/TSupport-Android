package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class SupportReleaseRulesTest {

    @Test
    public void tagCarriesVersionAndCode() {
        final SupportReleaseRules.Release release = SupportReleaseRules.parseTag("v13.4.6-74219");
        assertEquals("13.4.6", release.version);
        assertEquals(74219, release.versionCode);
    }

    @Test
    public void tagWithoutLeadingVIsAccepted() {
        assertEquals(74219, SupportReleaseRules.parseTag(" 13.4.6-74219 ").versionCode);
    }

    @Test
    public void tagWithoutCodeIsIgnored() {
        assertNull(SupportReleaseRules.parseTag("v13.4.6"));
        assertNull(SupportReleaseRules.parseTag("v13.4.6-beta"));
        assertNull(SupportReleaseRules.parseTag("v13.4.6-0"));
        assertNull(SupportReleaseRules.parseTag(null));
    }

    @Test
    public void tagWithOversizedCodeIsIgnored() {
        assertNull(SupportReleaseRules.parseTag("v13.4.6-99999999999"));
    }

    @Test
    public void firstApkAssetIsPicked() {
        assertEquals(1, SupportReleaseRules.apkIndex(Arrays.asList("mapping.txt", "TSupport-13.4.6-arm64.APK", "other.apk")));
    }

    @Test
    public void noApkAssetGivesNoIndex() {
        assertEquals(-1, SupportReleaseRules.apkIndex(Arrays.asList("notes.md", null)));
        assertEquals(-1, SupportReleaseRules.apkIndex(Collections.emptyList()));
    }

    @Test
    public void higherCodeAndVersionIsNewer() {
        assertTrue(SupportReleaseRules.isNewer(SupportReleaseRules.parseTag("v13.4.6-74219"), "13.4.3", 74039));
    }

    @Test
    public void sameOrLowerCodeIsNotNewer() {
        assertFalse(SupportReleaseRules.isNewer(SupportReleaseRules.parseTag("v13.4.6-74219"), "13.4.6", 74219));
        assertFalse(SupportReleaseRules.isNewer(SupportReleaseRules.parseTag("v13.4.3-74039"), "13.4.6", 74219));
    }

    @Test
    public void lowerVersionWithHigherCodeIsNotNewer() {
        assertFalse(SupportReleaseRules.isNewer(SupportReleaseRules.parseTag("v13.4.2-80000"), "13.4.6", 74219));
    }

    @Test
    public void missingReleaseIsNotNewer() {
        assertFalse(SupportReleaseRules.isNewer(null, "13.4.6", 74219));
    }

    @Test
    public void versionsCompareByNumberNotText() {
        assertTrue(SupportReleaseRules.compareVersions("13.10.0", "13.9.9") > 0);
        assertEquals(0, SupportReleaseRules.compareVersions("13.4", "13.4.0"));
    }
}
