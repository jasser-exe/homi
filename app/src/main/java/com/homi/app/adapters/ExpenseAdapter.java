package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.homi.app.R;
import com.homi.app.data.models.Expense;
import com.homi.app.utils.CurrencyUtils;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ExpenseAdapter extends RecyclerView.Adapter<ExpenseAdapter.ExpenseViewHolder> {
    public interface OnExpenseClickListener {
        void onExpenseClick(Expense expense);
    }

    private final OnExpenseClickListener clickListener;
    private final List<Expense> expenses = new ArrayList<>();

    public ExpenseAdapter(OnExpenseClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void submitExpenses(List<Expense> newExpenses) {
        expenses.clear();
        expenses.addAll(newExpenses);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ExpenseViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_expense, parent, false);
        return new ExpenseViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ExpenseViewHolder holder, int position) {
        Expense expense = expenses.get(position);
        holder.title.setText(expense.getTitle());
        holder.amount.setText(CurrencyUtils.formatMillimes(expense.getAmountInMillimes()));
        holder.category.setText(categoryLabel(holder.itemView, expense.getCategory()));
        holder.payer.setText(holder.itemView.getContext().getString(
                R.string.expense_paid_by_value, expense.getPaidByName()));
        if (expense.getDate() == null) {
            holder.date.setText(R.string.date_pending);
        } else {
            holder.date.setText(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                    .format(expense.getDate().toDate()));
        }
        holder.itemView.setOnClickListener(view -> clickListener.onExpenseClick(expense));
    }

    @Override
    public int getItemCount() {
        return expenses.size();
    }

    private String categoryLabel(View view, String category) {
        if (Expense.CATEGORY_GROCERIES.equals(category)) {
            return view.getContext().getString(R.string.expense_category_groceries);
        }
        if (Expense.CATEGORY_BILLS.equals(category)) {
            return view.getContext().getString(R.string.expense_category_bills);
        }
        if (Expense.CATEGORY_TRANSPORT.equals(category)) {
            return view.getContext().getString(R.string.expense_category_transport);
        }
        if (Expense.CATEGORY_RENT.equals(category)) {
            return view.getContext().getString(R.string.expense_category_rent);
        }
        if (Expense.CATEGORY_HOUSEHOLD.equals(category)) {
            return view.getContext().getString(R.string.expense_category_household);
        }
        if (Expense.CATEGORY_ENTERTAINMENT.equals(category)) {
            return view.getContext().getString(R.string.expense_category_entertainment);
        }
        return view.getContext().getString(R.string.expense_category_other);
    }

    static class ExpenseViewHolder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final TextView amount;
        private final TextView category;
        private final TextView payer;
        private final TextView date;

        ExpenseViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.expenseTitle);
            amount = itemView.findViewById(R.id.expenseAmount);
            category = itemView.findViewById(R.id.expenseCategory);
            payer = itemView.findViewById(R.id.expensePayer);
            date = itemView.findViewById(R.id.expenseDate);
        }
    }
}
