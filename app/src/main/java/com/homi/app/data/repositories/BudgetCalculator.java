package com.homi.app.data.repositories;

import com.homi.app.data.models.BudgetTransaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BudgetCalculator {
    private BudgetCalculator() {
    }

    public static Summary calculate(List<BudgetTransaction> transactions) {
        long deposited = 0;
        long spent = 0;
        long runningBalance = 0;
        Map<String, Long> spentByMember = new LinkedHashMap<>();
        Map<String, Long> spentByCategory = new LinkedHashMap<>();
        Map<String, Long> balanceAfterTransactions = new LinkedHashMap<>();

        List<BudgetTransaction> chronological = new ArrayList<>();
        if (transactions != null) {
            for (BudgetTransaction transaction : transactions) {
                if (transaction == null || transaction.getAmountInMillimes() <= 0
                        || transaction.getDate() == null) {
                    throw new IllegalArgumentException("A budget transaction has invalid data.");
                }
                chronological.add(transaction);
            }
        }
        chronological.sort(Comparator
                .comparing(BudgetTransaction::getDate)
                .thenComparing(BudgetTransaction::getId,
                        Comparator.nullsFirst(String::compareTo)));

        for (BudgetTransaction transaction : chronological) {
            if (BudgetTransaction.TYPE_DEPOSIT.equals(transaction.getType())
                        && BudgetTransaction.CATEGORY_FUNDS.equals(transaction.getCategory())) {
                long amount = transaction.getAmountInMillimes();
                deposited = Math.addExact(deposited, amount);
                runningBalance = Math.addExact(runningBalance, amount);
            } else if (BudgetTransaction.TYPE_SPEND.equals(transaction.getType())
                    && BudgetTransaction.isSpendingCategory(transaction.getCategory())
                    && transaction.getCreatedBy() != null
                    && !transaction.getCreatedBy().trim().isEmpty()) {
                long amount = transaction.getAmountInMillimes();
                spent = Math.addExact(spent, amount);
                runningBalance = Math.subtractExact(runningBalance, amount);
                addToTotal(spentByMember, transaction.getCreatedBy(), amount);
                addToTotal(spentByCategory, transaction.getCategory(), amount);
            } else {
                throw new IllegalArgumentException("A budget transaction has invalid data.");
            }
            if (transaction.getId() != null) {
                balanceAfterTransactions.put(transaction.getId(), runningBalance);
            }
        }

        long remaining = Math.subtractExact(deposited, spent);
        return new Summary(deposited, spent, remaining, spentByMember, spentByCategory,
                balanceAfterTransactions);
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
        private final Map<String, Long> balanceAfterTransactions;

        private Summary(long totalDeposited, long totalSpent, long remainingBalance,
                        Map<String, Long> spentByMember, Map<String, Long> spentByCategory,
                        Map<String, Long> balanceAfterTransactions) {
            this.totalDeposited = totalDeposited;
            this.totalSpent = totalSpent;
            this.remainingBalance = remainingBalance;
            this.spentByMember = Collections.unmodifiableMap(
                    new LinkedHashMap<>(spentByMember));
            this.spentByCategory = Collections.unmodifiableMap(
                    new LinkedHashMap<>(spentByCategory));
            this.balanceAfterTransactions = Collections.unmodifiableMap(
                    new LinkedHashMap<>(balanceAfterTransactions));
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

        public Map<String, Long> getBalanceAfterTransactions() {
            return balanceAfterTransactions;
        }
    }
}
