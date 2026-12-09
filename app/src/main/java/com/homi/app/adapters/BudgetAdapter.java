package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.homi.app.R;
import com.homi.app.data.models.BudgetTransaction;
import com.homi.app.utils.CurrencyUtils;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class BudgetAdapter extends RecyclerView.Adapter<BudgetAdapter.TransactionViewHolder> {
    private final List<BudgetTransaction> transactions = new ArrayList<>();
    private Map<String, Long> balancesAfter = java.util.Collections.emptyMap();

    public void submitTransactions(List<BudgetTransaction> newTransactions,
                                  Map<String, Long> newBalancesAfter) {
        transactions.clear();
        transactions.addAll(newTransactions);
        balancesAfter = newBalancesAfter;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TransactionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_budget_transaction, parent, false);
        return new TransactionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TransactionViewHolder holder, int position) {
        BudgetTransaction transaction = transactions.get(position);
        boolean deposit = BudgetTransaction.TYPE_DEPOSIT.equals(transaction.getType());
        holder.title.setText(transaction.getTitle());
        holder.amount.setText((deposit ? "+" : "-")
                + CurrencyUtils.formatMillimes(transaction.getAmountInMillimes()));
        holder.amount.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                deposit ? R.color.success : R.color.error));
        holder.category.setText(categoryLabel(transaction.getCategory()));
        holder.actor.setText(holder.itemView.getContext().getString(
                R.string.budget_transaction_by, transaction.getCreatedByName()));
        String date = transaction.getDate() == null
                ? holder.itemView.getContext().getString(R.string.date_pending)
                : DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                .format(transaction.getDate().toDate());
        holder.date.setText(holder.itemView.getContext().getString(
                R.string.budget_transaction_date_value, date));
        Long budgetAfter = balancesAfter.get(transaction.getId());
        holder.budgetAfter.setVisibility(budgetAfter == null ? View.GONE : View.VISIBLE);
        if (budgetAfter != null) {
            holder.budgetAfter.setText(holder.itemView.getContext().getString(
                    R.string.budget_after_transaction, CurrencyUtils.formatMillimes(budgetAfter)));
        }
        holder.fromTask.setVisibility(transaction.getTaskId() == null
                ? View.GONE : View.VISIBLE);
    }

    @Override
    public int getItemCount() {
        return transactions.size();
    }

    private int categoryLabel(String category) {
        if (BudgetTransaction.CATEGORY_FUNDS.equals(category)) {
            return R.string.budget_category_funds;
        }
        if (BudgetTransaction.CATEGORY_GROCERIES.equals(category)) {
            return R.string.budget_category_groceries;
        }
        if (BudgetTransaction.CATEGORY_BILLS.equals(category)) {
            return R.string.budget_category_bills;
        }
        if (BudgetTransaction.CATEGORY_TRANSPORT.equals(category)) {
            return R.string.budget_category_transport;
        }
        if (BudgetTransaction.CATEGORY_RENT.equals(category)) {
            return R.string.budget_category_rent;
        }
        if (BudgetTransaction.CATEGORY_HOUSEHOLD.equals(category)) {
            return R.string.budget_category_household;
        }
        if (BudgetTransaction.CATEGORY_ENTERTAINMENT.equals(category)) {
            return R.string.budget_category_entertainment;
        }
        return R.string.budget_category_other;
    }

    static class TransactionViewHolder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final TextView amount;
        private final TextView category;
        private final TextView actor;
        private final TextView date;
        private final TextView budgetAfter;
        private final TextView fromTask;

        TransactionViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.budgetTransactionTitle);
            amount = itemView.findViewById(R.id.budgetTransactionAmount);
            category = itemView.findViewById(R.id.budgetTransactionCategory);
            actor = itemView.findViewById(R.id.budgetTransactionActor);
            date = itemView.findViewById(R.id.budgetTransactionDate);
            budgetAfter = itemView.findViewById(R.id.budgetTransactionBalanceAfter);
            fromTask = itemView.findViewById(R.id.budgetTransactionFromTask);
        }
    }
}
