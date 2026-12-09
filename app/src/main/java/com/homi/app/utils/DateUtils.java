package com.homi.app.utils;

public final class DateUtils {
    private static final long MINUTE_MILLIS = 60_000L;
    private static final long HOUR_MILLIS = 60L * MINUTE_MILLIS;
    private static final long DAY_MILLIS = 24L * HOUR_MILLIS;

    private DateUtils() {
    }

    public static String formatRelativeTime(long timestampMillis, long nowMillis) {
        long difference = nowMillis - timestampMillis;
        if (difference < 0) {
            long future = -difference;
            if (future < MINUTE_MILLIS) {
                return "in less than a minute";
            }
            if (future < HOUR_MILLIS) {
                long minutes = future / MINUTE_MILLIS;
                return "in " + minutes + (minutes == 1 ? " min" : " mins");
            }
            if (future < DAY_MILLIS) {
                long hours = future / HOUR_MILLIS;
                return "in " + hours + (hours == 1 ? " hour" : " hours");
            }
            long days = future / DAY_MILLIS;
            return "in " + days + (days == 1 ? " day" : " days");
        }
        if (difference < MINUTE_MILLIS) {
            return "just now";
        }
        if (difference < HOUR_MILLIS) {
            return amountText(difference / MINUTE_MILLIS, "min", "mins", "ago");
        }
        if (difference < DAY_MILLIS) {
            return amountText(difference / HOUR_MILLIS, "hour", "hours", "ago");
        }
        if (difference < 2L * DAY_MILLIS) {
            return "yesterday";
        }
        return amountText(difference / DAY_MILLIS, "day", "days", "ago");
    }

    private static String amountText(long amount, String singular, String plural, String suffix) {
        return amount + " " + (amount == 1 ? singular : plural) + " " + suffix;
    }
}
