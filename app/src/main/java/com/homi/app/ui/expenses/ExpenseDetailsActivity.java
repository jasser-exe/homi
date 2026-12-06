package com.homi.app.ui.expenses;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.auth.FirebaseUser;
import com.homi.app.R;
import com.homi.app.data.models.Expense;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.ExpenseRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.text.DateFormat;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ExpenseDetailsActivity extends AppCompatActivity {
    public static final String EXTRA_EXPENSE_ID = "com.homi.app.extra.EXPENSE_ID";

    private final ExpenseRepository expenseRepository = new ExpenseRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final Map<String, String> memberNames = new HashMap<>();
    private TextView titleText;
    private TextView amountText;
    private TextView categoryText;
    private TextView payerText;
    private TextView dateText;
    private LinearLayout participantShares;
    private ProgressBar progressIndicator;
    private MaterialButton deleteButton;
    private String groupId;
    private Expense expense;
    private boolean expenseLoaded;
    private boolean membersLoaded;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_expense_details);

        titleText = findViewById(R.id.expenseDetailsTitleText);
        amountText = findViewById(R.id.expenseDetailsAmountText);
        categoryText = findViewById(R.id.expenseDetailsCategoryText);
        payerText = findViewById(R.id.expenseDetailsPayerText);
        dateText = findViewById(R.id.expenseDetailsDateText);
        participantShares = findViewById(R.id.expenseParticipantShares);
        progressIndicator = findViewById(R.id.progressIndicator);
        deleteButton = findViewById(R.id.deleteExpenseButton);
        deleteButton.setVisibility(View.GONE);
        deleteButton.setOnClickListener(v -> confirmDelete());

        groupId = new SessionManager(this).getActiveGroupId();
        String expenseId = getIntent().getStringExtra(EXTRA_EXPENSE_ID);
        if (groupId == null || groupId.trim().isEmpty()
                || expenseId == null || expenseId.trim().isEmpty()) {
            Toast.makeText(this, R.string.expense_error_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setLoading(true);
        expenseRepository.getExpense(groupId, expenseId,
                new ExpenseRepository.Callback<Expense>() {
                    @Override
                    public void onSuccess(Expense result) {
                        expense = result;
                        expenseLoaded = true;
                        renderWhenReady();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        failToLoad(friendlyMessage);
                    }
                });
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> result) {
                for (GroupMember member : result) {
                    memberNames.put(member.getUid(), member.getDisplayName());
                    memberRoles.put(member.getUid(), member.getRole());
                }
                membersLoaded = true;
                renderWhenReady();
            }

            @Override
            public void onError(String friendlyMessage) {
                failToLoad(friendlyMessage);
            }
        });
    }

    private void renderWhenReady() {
        if (!expenseLoaded || !membersLoaded || isFinishing()) {
            return;
        }
        titleText.setText(expense.getTitle());
        amountText.setText(CurrencyUtils.formatMillimes(expense.getAmountInMillimes()));
        categoryText.setText(categoryLabel(expense.getCategory()));
        payerText.setText(getString(R.string.expense_paid_by_value, expense.getPaidByName()));
        dateText.setText(expense.getDate() == null
                ? getString(R.string.date_pending)
                : DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                        .format(expense.getDate().toDate()));

        participantShares.removeAllViews();
        for (String participantUid : expense.getParticipants()) {
            String name = memberNames.getOrDefault(participantUid, participantUid);
            long share = expense.getShares().getOrDefault(participantUid, 0L);
            TextView shareRow = new TextView(this);
            shareRow.setText(getString(R.string.expense_participant_share, name,
                    CurrencyUtils.formatMillimes(share)));
            shareRow.setTextColor(getColor(R.color.text_primary));
            shareRow.setTextSize(getResources().getDimension(R.dimen.text_body)
                    / getResources().getDisplayMetrics().scaledDensity);
            participantShares.addView(shareRow);
        }
        updateDeletePermission();
        setLoading(false);
    }

    private void updateDeletePermission() {
        FirebaseUser currentUser = new AuthRepository().getCurrentUser();
        if (currentUser == null) {
            return;
        }
        boolean canDelete = currentUser.getUid().equals(expense.getCreatedBy())
                || Group.ROLE_ADMIN.equals(memberRoles.get(currentUser.getUid()));
        deleteButton.setVisibility(canDelete ? View.VISIBLE : View.GONE);
    }

    private final Map<String, String> memberRoles = new HashMap<>();

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.expense_delete_title)
                .setMessage(R.string.expense_delete_confirmation)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.delete, (dialog, which) -> deleteExpense())
                .show();
    }

    private void deleteExpense() {
        setLoading(true);
        expenseRepository.deleteExpense(groupId, expense.getId(),
                new ExpenseRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        Toast.makeText(ExpenseDetailsActivity.this,
                                R.string.expense_deleted, Toast.LENGTH_SHORT).show();
                        finish();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        setLoading(false);
                        Toast.makeText(ExpenseDetailsActivity.this,
                                friendlyMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private String categoryLabel(String category) {
        if (Expense.CATEGORY_GROCERIES.equals(category)) {
            return getString(R.string.expense_category_groceries);
        }
        if (Expense.CATEGORY_BILLS.equals(category)) {
            return getString(R.string.expense_category_bills);
        }
        if (Expense.CATEGORY_TRANSPORT.equals(category)) {
            return getString(R.string.expense_category_transport);
        }
        if (Expense.CATEGORY_RENT.equals(category)) {
            return getString(R.string.expense_category_rent);
        }
        if (Expense.CATEGORY_HOUSEHOLD.equals(category)) {
            return getString(R.string.expense_category_household);
        }
        if (Expense.CATEGORY_ENTERTAINMENT.equals(category)) {
            return getString(R.string.expense_category_entertainment);
        }
        return getString(R.string.expense_category_other);
    }

    private void failToLoad(String friendlyMessage) {
        if (isFinishing()) {
            return;
        }
        Toast.makeText(this, friendlyMessage, Toast.LENGTH_LONG).show();
        finish();
    }

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        deleteButton.setEnabled(!loading);
    }
}
