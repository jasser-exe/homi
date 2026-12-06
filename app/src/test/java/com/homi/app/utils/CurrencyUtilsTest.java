package com.homi.app.utils;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class CurrencyUtilsTest {
    @Test
    public void splitsEvenlyWhenThereIsNoRemainder() {
        Map<String, Long> shares = CurrencyUtils.splitEqually(
                90000L, Arrays.asList("uid-c", "uid-a", "uid-b"));

        assertEquals(Long.valueOf(30000L), shares.get("uid-a"));
        assertEquals(Long.valueOf(30000L), shares.get("uid-b"));
        assertEquals(Long.valueOf(30000L), shares.get("uid-c"));
    }

    @Test
    public void givesRemainderMillimesToSortedUidsAndPreservesTotal() {
        List<String> participants = Arrays.asList("uid-c", "uid-a", "uid-b");
        Map<String, Long> shares = CurrencyUtils.splitEqually(100000L, participants);

        assertEquals(Long.valueOf(33334L), shares.get("uid-a"));
        assertEquals(Long.valueOf(33333L), shares.get("uid-b"));
        assertEquals(Long.valueOf(33333L), shares.get("uid-c"));
        assertEquals(100000L, shares.values().stream().mapToLong(Long::longValue).sum());
    }

    @Test
    public void parsesDotAndCommaAmountsIntoMillimes() {
        assertEquals(12500L, CurrencyUtils.parseToMillimes("12.5"));
        assertEquals(12500L, CurrencyUtils.parseToMillimes("12,500"));
        assertEquals(1L, CurrencyUtils.parseToMillimes("0.001"));
        assertEquals("30.000 TND", CurrencyUtils.formatMillimes(30000L));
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
    public void splitRejectsEmptyOrDuplicateParticipants() {
        assertThrows(IllegalArgumentException.class,
                () -> CurrencyUtils.splitEqually(1000L, Arrays.asList()));
        assertThrows(IllegalArgumentException.class,
                () -> CurrencyUtils.splitEqually(1000L, Arrays.asList("uid-a", "uid-a")));
    }
}
