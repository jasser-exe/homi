package com.homi.app.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class CurrencyUtilsTest {
    @Test
    public void parsesValidAmountsIntoMillimes() {
        assertEquals(12500L, CurrencyUtils.parseToMillimes("12.5"));
        assertEquals(12500L, CurrencyUtils.parseToMillimes("12,500"));
        assertEquals(1L, CurrencyUtils.parseToMillimes("0.001"));
    }

    @Test
    public void rejectsInvalidAmounts() {
        assertThrows(IllegalArgumentException.class, () -> CurrencyUtils.parseToMillimes(""));
        assertThrows(IllegalArgumentException.class, () -> CurrencyUtils.parseToMillimes("0"));
        assertThrows(IllegalArgumentException.class, () -> CurrencyUtils.parseToMillimes("-1.000"));
        assertThrows(IllegalArgumentException.class, () -> CurrencyUtils.parseToMillimes("1.0001"));
        assertThrows(IllegalArgumentException.class, () -> CurrencyUtils.parseToMillimes("1,2.3"));
        assertThrows(IllegalArgumentException.class,
                () -> CurrencyUtils.parseToMillimes("999999999999999999999999"));
    }

    @Test
    public void formatsMillimesWithThreeDecimalPlaces() {
        assertEquals("30.000 TND", CurrencyUtils.formatMillimes(30000L));
        assertEquals("0.001 TND", CurrencyUtils.formatMillimes(1L));
    }
}
