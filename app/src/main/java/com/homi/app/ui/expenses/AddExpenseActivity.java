package com.homi.app.ui.expenses;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.homi.app.R;
import com.homi.app.data.models.BudgetTransaction;
import com.homi.app.data.repositories.BudgetCalculator;
import com.homi.app.data.repositories.BudgetRepository;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.Calendar;

public class AddExpenseActivity extends AppCompatActivity {
    private final BudgetRepository budgetRepository = new BudgetRepository();
    private TextInputLayout titleLayout;
    private TextInputEditText titleInput;
    private TextInputLayout amountLayout;
    private TextInputEditText amountInput;
    private TextInputLayout categoryLayout;
    private MaterialAutoCompleteTextView categoryInput;
    private TextView selectedDateText;
    private TextView remainingBalanceText;
    private ProgressBar progressIndicator;
    private MaterialButton dateButton;
    private MaterialButton saveButton;
    private String groupId;
    private String selectedCategory;
    private Timestamp expenseDate;
    private boolean loading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_expense);

        titleLayout = findViewById(R.id.expenseTitleLayout);
        titleInput = findViewById(R.id.expenseTitleInput);
        amountLayout = findViewById(R.id.expenseAmountLayout);
        amountInput = findViewById(R.id.expenseAmountInput);
        categoryLayout = findViewById(R.id.expenseCategoryLayout);
        categoryInput = findViewById(R.id.expenseCategoryInput);
        selectedDateText = findViewById(R.id.expenseSelectedDate);
        remainingBalanceText = findViewById(R.id.expenseRemainingBalance);
        progressIndicator = findViewById(R.id.progressIndicator);
        dateButton = findViewById(R.id.expenseDateButton);
        saveButton = findViewById(R.id.saveExpenseButton);

        categoryInput.setAdapter(new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1,
                getResources().getStringArray(R.array.budget_category_labels)));
        categoryInput.setOnItemClickListener((parent, view, position, id) -> {
            selectedCategory = spendingCategories()[position];
            categoryLayout.setError(null);
        });

        expenseDate = todayAtMidnight();
        updateDateLabel();
        dateButton.setOnClickListener(view -> showDatePicker());
        saveButton.setOnClickListener(view -> saveExpense());

        groupId = new SessionManager(this).getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_group_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (groupId == null || groupId.trim().isEmpty()) {
            return;
        }
        budgetRepository.listenToTransactions(groupId,
                new BudgetRepository.TransactionsListener() {
                    @Override
                    public void onTransactions(java.util.List<BudgetTransaction> transactions) {
                        try {
                            long remaining = BudgetCalculator.calculate(transactions)
                                    .getRemainingBalance();
                            remainingBalanceText.setText(getString(R.string.budget_remaining_value,
                                    CurrencyUtils.formatMillimes(remaining)));
                        } catch (ArithmeticException | IllegalArgumentException exception) {
                            remainingBalanceText.setText(R.string.budget_calculation_error);
                        }
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        remainingBalanceText.setText(R.string.budget_calculation_error);
                        Toast.makeText(AddExpenseActivity.this, friendlyMessage,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    protected void onStop() {
        budgetRepository.removeTransactionsListener();
        super.onStop();
    }

    private void saveExpense() {
        if (loading) {
            return;
        }
        titleLayout.setError(null);
        amountLayout.setError(null);
        categoryLayout.setError(null);

        String title = textOf(titleInput).trim();
        if (title.isEmpty()) {
            titleLayout.setError(getString(R.string.budget_error_title));
            return;
        }
        if (selectedCategory == null) {
            categoryLayout.setError(getString(R.string.budget_error_category));
            return;
        }

        long amountInMillimes;
        try {
            amountInMillimes = CurrencyUtils.parseToMillimes(textOf(amountInput));
        } catch (IllegalArgumentException exception) {
            amountLayout.setError(getString(R.string.budget_error_amount));
            return;
        }

        setLoading(true);
        budgetRepository.addSpending(groupId, title, amountInMillimes,
                selectedCategory, expenseDate, new BudgetRepository.Callback<BudgetTransaction>() {
                    @Override
                    public void onSuccess(BudgetTransaction transaction) {
                        Toast.makeText(AddExpenseActivity.this, R.string.budget_expense_saved,
                                Toast.LENGTH_SHORT).show();
                        finish();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        setLoading(false);
                        Toast.makeText(AddExpenseActivity.this, friendlyMessage,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showDatePicker() {
        Calendar initial = Calendar.getInstance();
        if (expenseDate != null) {
            initial.setTime(expenseDate.toDate());
        }
        new DatePickerDialog(this, (picker, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day, 0, 0, 0);
            selected.set(Calendar.MILLISECOND, 0);
            expenseDate = new Timestamp(selected.getTime());
            updateDateLabel();
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH)).show();
    }

    private Timestamp todayAtMidnight() {
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        return new Timestamp(today.getTime());
    }

    private void updateDateLabel() {
        selectedDateText.setText(android.text.format.DateFormat.getDateFormat(this)
                .format(expenseDate.toDate()));
    }

    private String[] spendingCategories() {
        return new String[]{
                BudgetTransaction.CATEGORY_GROCERIES,
                BudgetTransaction.CATEGORY_BILLS,
                BudgetTransaction.CATEGORY_TRANSPORT,
                BudgetTransaction.CATEGORY_RENT,
                BudgetTransaction.CATEGORY_HOUSEHOLD,
                BudgetTransaction.CATEGORY_ENTERTAINMENT,
                BudgetTransaction.CATEGORY_OTHER
        };
    }

    private void setLoading(boolean isLoading) {
        loading = isLoading;
        progressIndicator.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!isLoading);
        dateButton.setEnabled(!isLoading);
        categoryInput.setEnabled(!isLoading);
        titleInput.setEnabled(!isLoading);
        amountInput.setEnabled(!isLoading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
