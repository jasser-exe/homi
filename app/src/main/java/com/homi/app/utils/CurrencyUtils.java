package com.homi.app.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;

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
}
