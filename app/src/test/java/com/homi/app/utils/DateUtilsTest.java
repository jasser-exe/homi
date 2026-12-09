package com.homi.app.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class DateUtilsTest {
    private static final long MINUTE = 60_000L;

    @Test
    public void formatsRecentAndOlderTimes() {
        long now = 1_000_000L;

        assertEquals("just now", DateUtils.formatRelativeTime(now - 20_000L, now));
        assertEquals("5 mins ago", DateUtils.formatRelativeTime(now - 5L * MINUTE, now));
        assertEquals("1 hour ago", DateUtils.formatRelativeTime(now - 60L * MINUTE, now));
        assertEquals("yesterday",
                DateUtils.formatRelativeTime(now - 24L * 60L * MINUTE, now));
    }

    @Test
    public void formatsFutureTimes() {
        long now = 1_000_000L;

        assertEquals("in 5 mins", DateUtils.formatRelativeTime(now + 5L * MINUTE, now));
    }
}
