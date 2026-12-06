package com.homi.app.ui.expenses;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.homi.app.R;
import com.homi.app.adapters.ExpenseAdapter;
import com.homi.app.adapters.MemberBalanceAdapter;
import com.homi.app.data.models.Expense;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.Settlement;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.ExpenseRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.ui.expenses.AddExpenseActivity;
import com.homi.app.ui.expenses.ExpenseDetailsActivity;
import com.homi.app.ui.expenses.SettlementActivity;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ExpensesFragment extends Fragment {
    private final ExpenseRepository expenseRepository = new ExpenseRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final List<Expense> expenses = new ArrayList<>();
    private final List<Settlement> settlements = new ArrayList<>();
    private final List<GroupMember> members = new ArrayList<>();
    private ExpenseAdapter expenseAdapter;
    private MemberBalanceAdapter balanceAdapter;
    private ProgressBar progressIndicator;
    private TextView emptyState;
    private TextView totalSpendingText;
    private TextView paidByMeText;
    private TextView currentBalanceText;
    private String groupId;
    private String currentUserId;
    private ListenerRegistration membersRegistration;
    private boolean expensesLoaded;
    private boolean settlementsLoaded;
    private boolean membersLoaded;
    private boolean expensesFailed;
    private boolean settlementsFailed;
    private boolean membersFailed;
    private String expensesErrorMessage;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_expenses, container, false);
        totalSpendingText = view.findViewById(R.id.totalSpendingText);
        paidByMeText = view.findViewById(R.id.paidByMeText);
        currentBalanceText = view.findViewById(R.id.currentBalanceText);
        progressIndicator = view.findViewById(R.id.progressIndicator);
        emptyState = view.findViewById(R.id.emptyState);

        RecyclerView expenseList = view.findViewById(R.id.expenseList);
        expenseList.setLayoutManager(new LinearLayoutManager(requireContext()));
        expenseAdapter = new ExpenseAdapter(this::openExpense);
        expenseList.setAdapter(expenseAdapter);

        RecyclerView memberBalanceList = view.findViewById(R.id.memberBalanceList);
        memberBalanceList.setLayoutManager(new LinearLayoutManager(requireContext()));
        balanceAdapter = new MemberBalanceAdapter();
        memberBalanceList.setAdapter(balanceAdapter);

        view.findViewById(R.id.addExpenseButton).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AddExpenseActivity.class)));
        view.findViewById(R.id.settleUpButton).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), SettlementActivity.class)));
        FirebaseUser currentUser = new AuthRepository().getCurrentUser();
        currentUserId = currentUser == null ? null : currentUser.getUid();
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        groupId = new SessionManager(requireContext()).getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            showError(getString(R.string.error_group_unavailable));
            return;
        }

        expenses.clear();
        settlements.clear();
        members.clear();
        expensesLoaded = false;
        settlementsLoaded = false;
        membersLoaded = false;
        expensesFailed = false;
        settlementsFailed = false;
        membersFailed = false;
        expensesErrorMessage = null;
        progressIndicator.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        expenseAdapter.submitExpenses(expenses);
        balanceAdapter.submitBalances(members, new HashMap<>());

        expenseRepository.listenToExpenses(groupId, new ExpenseRepository.ExpensesListener() {
            @Override
            public void onExpenses(List<Expense> result) {
                if (!isAdded()) {
                    return;
                }
                expensesFailed = false;
                expenses.clear();
                expenses.addAll(result);
                expensesLoaded = true;
                renderData();
            }

            @Override
            public void onError(String friendlyMessage) {
                expensesFailed = true;
                expensesLoaded = true;
                expensesErrorMessage = friendlyMessage;
                showMessage(friendlyMessage);
                renderData();
            }
        });

        expenseRepository.listenToSettlements(groupId,
                new ExpenseRepository.SettlementsListener() {
                    @Override
                    public void onSettlements(List<Settlement> result) {
                        if (!isAdded()) {
                            return;
                        }
                        settlementsFailed = false;
                        settlements.clear();
                        settlements.addAll(result);
                        settlementsLoaded = true;
                        renderData();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        settlementsFailed = true;
                        settlementsLoaded = true;
                        showMessage(friendlyMessage);
                        renderData();
                    }
                });

        membersRegistration = groupRepository.listenToMembers(groupId,
                new GroupRepository.MembersListener() {
                    @Override
                    public void onMembers(List<GroupMember> result) {
                        if (!isAdded()) {
                            return;
                        }
                        membersFailed = false;
                        members.clear();
                        members.addAll(result);
                        membersLoaded = true;
                        renderData();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        membersFailed = true;
                        membersLoaded = true;
                        showMessage(friendlyMessage);
                        renderData();
                    }
                });
    }

    @Override
    public void onStop() {
        expenseRepository.removeExpensesListener();
        expenseRepository.removeSettlementsListener();
        if (membersRegistration != null) {
            membersRegistration.remove();
            membersRegistration = null;
        }
        super.onStop();
    }

    private void renderData() {
        if (!isAdded()) {
            return;
        }
        if (expensesLoaded && !expensesFailed) {
            expenseAdapter.submitExpenses(expenses);
            emptyState.setText(R.string.expense_empty);
            emptyState.setVisibility(expenses.isEmpty() ? View.VISIBLE : View.GONE);
            updateSpendingTotals();
        } else if (expensesFailed) {
            expenseAdapter.submitExpenses(new ArrayList<>());
            emptyState.setText(expensesErrorMessage);
            emptyState.setVisibility(View.VISIBLE);
        }

        if (expensesLoaded && settlementsLoaded && !expensesFailed && !settlementsFailed) {
            try {
                Map<String, Long> balances =
                        ExpenseRepository.calculateBalances(expenses, settlements);
                updateCurrentBalance(balances);
                if (membersLoaded && !membersFailed) {
                    balanceAdapter.submitBalances(members, balances);
                } else if (membersFailed) {
                    balanceAdapter.submitBalances(new ArrayList<>(), new HashMap<>());
                }
            } catch (ArithmeticException | IllegalArgumentException exception) {
                currentBalanceText.setText(R.string.expense_balance_error);
                balanceAdapter.submitBalances(new ArrayList<>(), new HashMap<>());
            }
        } else if (settlementsFailed || expensesFailed || membersFailed) {
            currentBalanceText.setText(R.string.expense_balance_error);
            balanceAdapter.submitBalances(new ArrayList<>(), new HashMap<>());
        }

        boolean allLoaded = expensesLoaded && settlementsLoaded && membersLoaded;
        progressIndicator.setVisibility(allLoaded ? View.GONE : View.VISIBLE);
    }

    private void updateSpendingTotals() {
        long total = 0;
        long paidByMe = 0;
        try {
            for (Expense expense : expenses) {
                total = Math.addExact(total, expense.getAmountInMillimes());
                if (currentUserId != null && currentUserId.equals(expense.getPaidBy())) {
                    paidByMe = Math.addExact(paidByMe, expense.getAmountInMillimes());
                }
            }
        } catch (ArithmeticException exception) {
            totalSpendingText.setText(R.string.expense_balance_error);
            paidByMeText.setText(R.string.expense_balance_error);
            return;
        }
        totalSpendingText.setText(getString(R.string.expense_total_group,
                CurrencyUtils.formatMillimes(total)));
        paidByMeText.setText(getString(R.string.expense_paid_by_you,
                CurrencyUtils.formatMillimes(paidByMe)));
    }

    private void updateCurrentBalance(Map<String, Long> balances) {
        long balance = currentUserId == null ? 0L : balances.getOrDefault(currentUserId, 0L);
        if (balance > 0) {
            currentBalanceText.setText(getString(R.string.expense_balance_positive,
                    CurrencyUtils.formatMillimes(balance)));
            currentBalanceText.setTextColor(requireContext().getColor(R.color.success));
        } else if (balance < 0) {
            currentBalanceText.setText(getString(R.string.expense_balance_negative,
                    CurrencyUtils.formatMillimes(balance).substring(1)));
            currentBalanceText.setTextColor(requireContext().getColor(R.color.error));
        } else {
            currentBalanceText.setText(R.string.expense_balance_zero);
            currentBalanceText.setTextColor(requireContext().getColor(R.color.text_secondary));
        }
    }

    private void openExpense(Expense expense) {
        Intent intent = new Intent(requireContext(), ExpenseDetailsActivity.class);
        intent.putExtra(ExpenseDetailsActivity.EXTRA_EXPENSE_ID, expense.getId());
        startActivity(intent);
    }

    private void showError(String message) {
        emptyState.setText(message);
        emptyState.setVisibility(View.VISIBLE);
        progressIndicator.setVisibility(View.GONE);
    }

    private void showMessage(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
        }
    }
}
