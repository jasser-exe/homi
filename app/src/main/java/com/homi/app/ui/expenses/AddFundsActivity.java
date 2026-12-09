package com.homi.app.ui.expenses;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.homi.app.R;
import com.homi.app.data.models.BudgetTransaction;
import com.homi.app.data.repositories.BudgetRepository;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.Calendar;

public class AddFundsActivity extends AppCompatActivity {
    private final BudgetRepository budgetRepository = new BudgetRepository();
    private TextInputLayout titleLayout;
    private TextInputEditText titleInput;
    private TextInputLayout amountLayout;
    private TextInputEditText amountInput;
    private TextView selectedDateText;
    private ProgressBar progressIndicator;
    private MaterialButton dateButton;
    private MaterialButton saveButton;
    private String groupId;
    private Timestamp transactionDate;
    private boolean loading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_funds);

        titleLayout = findViewById(R.id.fundTitleLayout);
        titleInput = findViewById(R.id.fundTitleInput);
        amountLayout = findViewById(R.id.fundAmountLayout);
        amountInput = findViewById(R.id.fundAmountInput);
        selectedDateText = findViewById(R.id.fundSelectedDate);
        progressIndicator = findViewById(R.id.progressIndicator);
        dateButton = findViewById(R.id.fundDateButton);
        saveButton = findViewById(R.id.saveFundsButton);

        titleInput.setText(R.string.budget_default_fund_description);
        transactionDate = todayAtMidnight();
        updateDateLabel();
        dateButton.setOnClickListener(view -> showDatePicker());
        saveButton.setOnClickListener(view -> saveFunds());

        groupId = new SessionManager(this).getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_group_unavailable, Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void saveFunds() {
        if (loading) {
            return;
        }
        titleLayout.setError(null);
        amountLayout.setError(null);

        String title = titleOf(titleInput).trim();
        if (title.isEmpty()) {
            titleLayout.setError(getString(R.string.budget_error_title));
            return;
        }
        long amountInMillimes;
        try {
            amountInMillimes = CurrencyUtils.parseToMillimes(titleOf(amountInput));
        } catch (IllegalArgumentException exception) {
            amountLayout.setError(getString(R.string.budget_error_amount));
            return;
        }

        setLoading(true);
        budgetRepository.addDeposit(groupId, title, amountInMillimes, transactionDate,
                new BudgetRepository.Callback<BudgetTransaction>() {
                    @Override
                    public void onSuccess(BudgetTransaction transaction) {
                        Toast.makeText(AddFundsActivity.this, R.string.budget_funds_saved,
                                Toast.LENGTH_SHORT).show();
                        finish();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        setLoading(false);
                        Toast.makeText(AddFundsActivity.this, friendlyMessage,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showDatePicker() {
        Calendar initial = Calendar.getInstance();
        if (transactionDate != null) {
            initial.setTime(transactionDate.toDate());
        }
        new DatePickerDialog(this, (picker, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day, 0, 0, 0);
            selected.set(Calendar.MILLISECOND, 0);
            transactionDate = new Timestamp(selected.getTime());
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
                .format(transactionDate.toDate()));
    }

    private void setLoading(boolean isLoading) {
        loading = isLoading;
        progressIndicator.setVisibility(isLoading ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!isLoading);
        dateButton.setEnabled(!isLoading);
        titleInput.setEnabled(!isLoading);
        amountInput.setEnabled(!isLoading);
    }

    private String titleOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
