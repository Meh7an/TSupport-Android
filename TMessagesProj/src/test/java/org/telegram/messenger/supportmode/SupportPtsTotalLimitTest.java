package org.telegram.messenger.supportmode;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SupportPtsTotalLimitTest {

    private static final int NONE = SupportPtsTotalLimit.NO_LIMIT;

    @Test
    public void absentOrNotANumberUsesDefault() {
        assertEquals(10000, SupportPtsTotalLimit.configured(null));
        assertEquals(10000, SupportPtsTotalLimit.configured(Double.NaN));
    }

    @Test
    public void infiniteUsesDefault() {
        assertEquals(10000, SupportPtsTotalLimit.configured(Double.POSITIVE_INFINITY));
        assertEquals(10000, SupportPtsTotalLimit.configured(Double.NEGATIVE_INFINITY));
    }

    @Test
    public void belowOneMeansNoLimit() {
        assertEquals(NONE, SupportPtsTotalLimit.configured(0.0));
        assertEquals(NONE, SupportPtsTotalLimit.configured(0.999));
        assertEquals(NONE, SupportPtsTotalLimit.configured(-5.0));
    }

    @Test
    public void oneIsALimit() {
        assertEquals(1, SupportPtsTotalLimit.configured(1.0));
    }

    @Test
    public void fractionsAreTruncated() {
        assertEquals(1, SupportPtsTotalLimit.configured(1.9));
        assertEquals(5000, SupportPtsTotalLimit.configured(5000.7));
    }

    @Test
    public void largeValuesAreCappedAtIntMax() {
        assertEquals(Integer.MAX_VALUE, SupportPtsTotalLimit.configured((double) Integer.MAX_VALUE));
        assertEquals(Integer.MAX_VALUE, SupportPtsTotalLimit.configured(1e12));
        assertEquals(Integer.MAX_VALUE - 1,
            SupportPtsTotalLimit.configured((double) Integer.MAX_VALUE - 1));
    }

    @Test
    public void supportCapsAtOneThousand() {
        assertEquals(1000, SupportPtsTotalLimit.forSupport(10000));
        assertEquals(1000, SupportPtsTotalLimit.forSupport(Integer.MAX_VALUE));
        assertEquals(1000, SupportPtsTotalLimit.forSupport(1000));
    }

    @Test
    public void supportKeepsSmallerLimits() {
        assertEquals(999, SupportPtsTotalLimit.forSupport(999));
        assertEquals(1, SupportPtsTotalLimit.forSupport(1));
    }

    @Test
    public void supportKeepsTheServerOffSwitch() {
        assertEquals(NONE, SupportPtsTotalLimit.forSupport(NONE));
        assertEquals(NONE, SupportPtsTotalLimit.forSupport(SupportPtsTotalLimit.configured(0.0)));
    }

    @Test
    public void defaultConfigSendsOneThousandOnSupport() {
        assertEquals(1000, SupportPtsTotalLimit.forSupport(SupportPtsTotalLimit.configured(null)));
    }
}
