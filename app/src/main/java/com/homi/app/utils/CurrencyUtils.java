package com.homi.app.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CurrencyUtils {
    private CurrencyUtils() {
    }

    public static long parseToMillimes(String input) {
        String amountText = input == null ? "" : input.trim();
        if (!amountText.matches("[0-9]+([.,][0-9]{1,3})?")) {
            throw new IllegalArgumentException("Enter a positive amount with at most 3 decimals.");
        }

        // Decimal input stays in BigDecimal; it is never converted through float or double.
        BigDecimal amount = new BigDecimal(amountText.replace(',', '.'));
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        try {
            return amount.movePointRight(3).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Amount is too large.", exception);
        }
    }

    public static String formatMillimes(long amountInMillimes) {
        return BigDecimal.valueOf(amountInMillimes, 3).setScale(3, RoundingMode.UNNECESSARY)
                .toPlainString() + " TND";
    }

    public static Map<String, Long> splitEqually(long totalMillimes,
                                                  List<String> participantUids) {
        if (totalMillimes <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero.");
        }
        if (participantUids == null || participantUids.isEmpty()) {
            throw new IllegalArgumentException("At least one participant is required.");
        }

        List<String> sortedUids = new ArrayList<>(participantUids);
        if (sortedUids.contains(null)) {
            throw new IllegalArgumentException("Participant IDs must not be empty.");
        }
        for (String uid : sortedUids) {
            if (uid.trim().isEmpty()) {
                throw new IllegalArgumentException("Participant IDs must not be empty.");
            }
        }
        // Sorting makes the recipient of any leftover millimes deterministic.
        Collections.sort(sortedUids);
        for (int i = 1; i < sortedUids.size(); i++) {
            if (sortedUids.get(i - 1).equals(sortedUids.get(i))) {
                throw new IllegalArgumentException("Participants must be unique.");
            }
        }

        long baseShare = totalMillimes / sortedUids.size();
        long remainder = totalMillimes % sortedUids.size();
        Map<String, Long> shares = new LinkedHashMap<>();
        for (int i = 0; i < sortedUids.size(); i++) {
            shares.put(sortedUids.get(i), baseShare + (i < remainder ? 1 : 0));
        }
        return shares;
    }
}
