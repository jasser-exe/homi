package com.homi.app.data.repositories;

import com.homi.app.data.models.BudgetTransaction;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BudgetCalculator {
    private BudgetCalculator() {
    }

    public static Summary calculate(List<BudgetTransaction> transactions) {
        long deposited = 0;
        long spent = 0;
        Map<String, Long> spentByMember = new LinkedHashMap<>();
        Map<String, Long> spentByCategory = new LinkedHashMap<>();

        if (transactions != null) {
            for (BudgetTransaction transaction : transactions) {
                if (transaction == null || transaction.getAmountInMillimes() <= 0) {
                    throw new IllegalArgumentException("A budget transaction has invalid data.");
                }
                if (BudgetTransaction.TYPE_DEPOSIT.equals(transaction.getType())
                        && BudgetTransaction.CATEGORY_FUNDS.equals(transaction.getCategory())) {
                    deposited = Math.addExact(deposited, transaction.getAmountInMillimes());
                } else if (BudgetTransaction.TYPE_SPEND.equals(transaction.getType())
                        && BudgetTransaction.isSpendingCategory(transaction.getCategory())
                        && transaction.getCreatedBy() != null
                        && !transaction.getCreatedBy().trim().isEmpty()) {
                    long amount = transaction.getAmountInMillimes();
                    spent = Math.addExact(spent, amount);
                    addToTotal(spentByMember, transaction.getCreatedBy(), amount);
                    addToTotal(spentByCategory, transaction.getCategory(), amount);
                } else {
                    throw new IllegalArgumentException("A budget transaction has invalid data.");
                }
            }
        }

        long remaining = Math.subtractExact(deposited, spent);
        return new Summary(deposited, spent, remaining, spentByMember, spentByCategory);
    }

    private static void addToTotal(Map<String, Long> totals, String key, long amount) {
        totals.put(key, Math.addExact(totals.getOrDefault(key, 0L), amount));
    }

    public static final class Summary {
        private final long totalDeposited;
        private final long totalSpent;
        private final long remainingBalance;
        private final Map<String, Long> spentByMember;
        private final Map<String, Long> spentByCategory;

        private Summary(long totalDeposited, long totalSpent, long remainingBalance,
                        Map<String, Long> spentByMember, Map<String, Long> spentByCategory) {
            this.totalDeposited = totalDeposited;
            this.totalSpent = totalSpent;
            this.remainingBalance = remainingBalance;
            this.spentByMember = Collections.unmodifiableMap(
                    new LinkedHashMap<>(spentByMember));
            this.spentByCategory = Collections.unmodifiableMap(
                    new LinkedHashMap<>(spentByCategory));
        }

        public long getTotalDeposited() {
            return totalDeposited;
        }

        public long getTotalSpent() {
            return totalSpent;
        }

        public long getRemainingBalance() {
            return remainingBalance;
        }

        public Map<String, Long> getSpentByMember() {
            return spentByMember;
        }

        public Map<String, Long> getSpentByCategory() {
            return spentByCategory;
        }
    }
}
