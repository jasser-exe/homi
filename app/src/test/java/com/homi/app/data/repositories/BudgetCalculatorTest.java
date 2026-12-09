package com.homi.app.data.repositories;

import com.homi.app.data.models.BudgetTransaction;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertEquals;

public class BudgetCalculatorTest {
    @Test
    public void calculatesRemainingBalanceAndSpendTotals() {
        BudgetTransaction deposit = transaction(BudgetTransaction.TYPE_DEPOSIT,
                BudgetTransaction.CATEGORY_FUNDS, 100000L, "admin");
        BudgetTransaction groceries = transaction(BudgetTransaction.TYPE_SPEND,
                BudgetTransaction.CATEGORY_GROCERIES, 25000L, "member-a");
        BudgetTransaction bills = transaction(BudgetTransaction.TYPE_SPEND,
                BudgetTransaction.CATEGORY_BILLS, 15000L, "member-a");
        BudgetTransaction transport = transaction(BudgetTransaction.TYPE_SPEND,
                BudgetTransaction.CATEGORY_TRANSPORT, 10000L, "member-b");

        BudgetCalculator.Summary summary = BudgetCalculator.calculate(
                Arrays.asList(deposit, groceries, bills, transport));

        assertEquals(100000L, summary.getTotalDeposited());
        assertEquals(50000L, summary.getTotalSpent());
        assertEquals(50000L, summary.getRemainingBalance());
        assertEquals(Long.valueOf(40000L), summary.getSpentByMember().get("member-a"));
        assertEquals(Long.valueOf(10000L), summary.getSpentByMember().get("member-b"));
        assertEquals(Long.valueOf(25000L),
                summary.getSpentByCategory().get(BudgetTransaction.CATEGORY_GROCERIES));
        assertEquals(Long.valueOf(15000L),
                summary.getSpentByCategory().get(BudgetTransaction.CATEGORY_BILLS));
        assertEquals(Long.valueOf(10000L),
                summary.getSpentByCategory().get(BudgetTransaction.CATEGORY_TRANSPORT));
    }

    @Test
    public void returnsZeroTotalsForEmptyHistory() {
        BudgetCalculator.Summary summary = BudgetCalculator.calculate(Collections.emptyList());

        assertEquals(0L, summary.getTotalDeposited());
        assertEquals(0L, summary.getTotalSpent());
        assertEquals(0L, summary.getRemainingBalance());
    }

    private BudgetTransaction transaction(String type, String category, long amount, String uid) {
        BudgetTransaction transaction = new BudgetTransaction();
        transaction.setType(type);
        transaction.setCategory(category);
        transaction.setAmountInMillimes(amount);
        transaction.setCreatedBy(uid);
        return transaction;
    }
}
