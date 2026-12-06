package com.homi.app.ui.expenses;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseUser;
import com.homi.app.R;
import com.homi.app.data.models.Expense;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.ExpenseRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AddExpenseActivity extends AppCompatActivity {
    private final ExpenseRepository expenseRepository = new ExpenseRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final List<GroupMember> members = new ArrayList<>();
    private final Map<String, MaterialCheckBox> participantChecks = new HashMap<>();
    private TextInputLayout titleLayout;
    private TextInputEditText titleInput;
    private TextInputLayout amountLayout;
    private TextInputEditText amountInput;
    private TextInputLayout categoryLayout;
    private MaterialAutoCompleteTextView categoryInput;
    private TextInputLayout payerLayout;
    private MaterialAutoCompleteTextView payerInput;
    private LinearLayout participantsContainer;
    private TextView participantsError;
    private TextView selectedDateText;
    private ProgressBar progressIndicator;
    private MaterialButton saveButton;
    private String groupId;
    private String selectedPayerUid;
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
        payerLayout = findViewById(R.id.expensePayerLayout);
        payerInput = findViewById(R.id.expensePayerInput);
        participantsContainer = findViewById(R.id.participantsContainer);
        participantsError = findViewById(R.id.participantsError);
        selectedDateText = findViewById(R.id.expenseSelectedDate);
        progressIndicator = findViewById(R.id.progressIndicator);
        saveButton = findViewById(R.id.saveExpenseButton);

        ArrayAdapter<String> categories = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1,
                getResources().getStringArray(R.array.expense_category_labels));
        categoryInput.setAdapter(categories);
        categoryInput.setOnItemClickListener((parent, view, position, id) ->
                categoryLayout.setError(null));
        payerInput.setOnItemClickListener((parent, view, position, id) -> {
            selectedPayerUid = members.get(position).getUid();
            payerLayout.setError(null);
        });

        expenseDate = todayAtMidnight();
        updateDateLabel();
        findViewById(R.id.expenseDateButton).setOnClickListener(v -> showDatePicker());
        saveButton.setOnClickListener(v -> saveExpense());

        groupId = new SessionManager(this).getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_group_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        setLoading(true);
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> result) {
                if (isFinishing()) {
                    return;
                }
                members.clear();
                members.addAll(result);
                setupMembers();
                setLoading(false);
                if (members.isEmpty()) {
                    Toast.makeText(AddExpenseActivity.this,
                            R.string.expense_error_members, Toast.LENGTH_LONG).show();
                    saveButton.setEnabled(false);
                }
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(AddExpenseActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private void setupMembers() {
        List<String> names = new ArrayList<>();
        FirebaseUser currentUser = new AuthRepository().getCurrentUser();
        int currentUserPosition = -1;
        for (int i = 0; i < members.size(); i++) {
            GroupMember member = members.get(i);
            names.add(member.getDisplayName());
            if (currentUser != null && currentUser.getUid().equals(member.getUid())) {
                currentUserPosition = i;
            }

            MaterialCheckBox checkBox = new MaterialCheckBox(this);
            checkBox.setText(member.getDisplayName());
            checkBox.setTextColor(getColor(R.color.text_primary));
            checkBox.setChecked(true);
            checkBox.setOnCheckedChangeListener((button, checked) ->
                    participantsError.setVisibility(View.GONE));
            participantChecks.put(member.getUid(), checkBox);
            participantsContainer.addView(checkBox);
        }

        ArrayAdapter<String> payers = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, names);
        payerInput.setAdapter(payers);
        if (!members.isEmpty()) {
            int payerPosition = currentUserPosition >= 0 ? currentUserPosition : 0;
            selectedPayerUid = members.get(payerPosition).getUid();
            payerInput.setText(names.get(payerPosition), false);
        }
    }

    private void saveExpense() {
        if (loading) {
            return;
        }
        titleLayout.setError(null);
        amountLayout.setError(null);
        categoryLayout.setError(null);
        payerLayout.setError(null);
        participantsError.setVisibility(View.GONE);

        String title = textOf(titleInput).trim();
        if (title.isEmpty()) {
            titleLayout.setError(getString(R.string.expense_error_title));
            return;
        }
        if (title.length() > 160) {
            titleLayout.setError(getString(R.string.expense_error_title_too_long));
            return;
        }

        long amountInMillimes;
        try {
            amountInMillimes = CurrencyUtils.parseToMillimes(textOf(amountInput));
        } catch (IllegalArgumentException exception) {
            amountLayout.setError(getString(R.string.expense_error_amount));
            return;
        }

        String category = categoryForLabel(categoryInput.getText() == null
                ? "" : categoryInput.getText().toString());
        if (category == null) {
            categoryLayout.setError(getString(R.string.expense_error_category));
            return;
        }
        if (selectedPayerUid == null) {
            payerLayout.setError(getString(R.string.expense_error_payer));
            return;
        }

        List<String> participants = new ArrayList<>();
        for (Map.Entry<String, MaterialCheckBox> entry : participantChecks.entrySet()) {
            if (entry.getValue().isChecked()) {
                participants.add(entry.getKey());
            }
        }
        if (participants.isEmpty()) {
            participantsError.setText(R.string.expense_error_participants);
            participantsError.setVisibility(View.VISIBLE);
            return;
        }

        Expense expense = new Expense();
        expense.setTitle(title);
        expense.setAmountInMillimes(amountInMillimes);
        expense.setCategory(category);
        expense.setPaidBy(selectedPayerUid);
        expense.setParticipants(participants);
        // The helper assigns leftover millimes to participant IDs in sorted order.
        expense.setShares(CurrencyUtils.splitEqually(amountInMillimes, participants));
        expense.setDate(expenseDate);

        setLoading(true);
        expenseRepository.addExpense(groupId, expense,
                new ExpenseRepository.Callback<Expense>() {
                    @Override
                    public void onSuccess(Expense result) {
                        Toast.makeText(AddExpenseActivity.this,
                                R.string.expense_created, Toast.LENGTH_SHORT).show();
                        finish();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        setLoading(false);
                        Toast.makeText(AddExpenseActivity.this,
                                friendlyMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private String categoryForLabel(String selectedLabel) {
        String[] labels = getResources().getStringArray(R.array.expense_category_labels);
        String[] categories = {
                Expense.CATEGORY_GROCERIES,
                Expense.CATEGORY_BILLS,
                Expense.CATEGORY_TRANSPORT,
                Expense.CATEGORY_RENT,
                Expense.CATEGORY_HOUSEHOLD,
                Expense.CATEGORY_ENTERTAINMENT,
                Expense.CATEGORY_OTHER
        };
        for (int i = 0; i < labels.length; i++) {
            if (labels[i].equals(selectedLabel)) {
                return categories[i];
            }
        }
        return null;
    }

    private void showDatePicker() {
        Calendar initial = Calendar.getInstance();
        initial.setTime(expenseDate.toDate());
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

    private void setLoading(boolean loading) {
        this.loading = loading;
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!loading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
