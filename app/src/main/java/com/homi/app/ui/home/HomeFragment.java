package com.homi.app.ui.home;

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

import com.homi.app.R;
import com.homi.app.data.models.Expense;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.Settlement;
import com.homi.app.data.models.ShoppingItem;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.ExpenseRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.data.repositories.ShoppingRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.ui.members.MembersActivity;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class HomeFragment extends Fragment {
    private final GroupRepository groupRepository = new GroupRepository();
    private final ShoppingRepository shoppingRepository = new ShoppingRepository();
    private final ExpenseRepository expenseRepository = new ExpenseRepository();
    private final List<Expense> groupExpenses = new ArrayList<>();
    private final List<Settlement> groupSettlements = new ArrayList<>();
    private SessionManager sessionManager;
    private TextView groupNameText;
    private TextView inviteCodeText;
    private TextView toBuyCountText;
    private TextView purchasedCountText;
    private View shoppingSummaryCard;
    private TextView expenseTotalText;
    private TextView expenseBalanceText;
    private View expenseSummaryCard;
    private ProgressBar progressIndicator;
    private String currentUserId;
    private boolean expensesLoaded;
    private boolean settlementsLoaded;
    private boolean expenseSummaryFailed;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        sessionManager = new SessionManager(requireContext());
        groupNameText = view.findViewById(R.id.groupNameText);
        inviteCodeText = view.findViewById(R.id.inviteCodeText);
        toBuyCountText = view.findViewById(R.id.toBuyCountText);
        purchasedCountText = view.findViewById(R.id.purchasedCountText);
        shoppingSummaryCard = view.findViewById(R.id.shoppingSummaryCard);
        expenseTotalText = view.findViewById(R.id.homeExpenseTotalText);
        expenseBalanceText = view.findViewById(R.id.homeExpenseBalanceText);
        expenseSummaryCard = view.findViewById(R.id.homeExpenseSummaryCard);
        progressIndicator = view.findViewById(R.id.progressIndicator);
        view.findViewById(R.id.membersButton).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MembersActivity.class)));
        view.findViewById(R.id.switchGroupButton).setOnClickListener(v -> switchGroup());
        loadGroup();
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        listenToShoppingItems();
        listenToExpenseSummary();
    }

    @Override
    public void onStop() {
        shoppingRepository.removeItemsListener();
        expenseRepository.removeExpensesListener();
        expenseRepository.removeSettlementsListener();
        super.onStop();
    }

    private void listenToExpenseSummary() {
        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            expenseSummaryCard.setVisibility(View.GONE);
            return;
        }

        expenseSummaryCard.setVisibility(View.GONE);
        groupExpenses.clear();
        groupSettlements.clear();
        expensesLoaded = false;
        settlementsLoaded = false;
        expenseSummaryFailed = false;
        com.google.firebase.auth.FirebaseUser currentUser = new AuthRepository().getCurrentUser();
        currentUserId = currentUser == null ? null : currentUser.getUid();

        expenseRepository.listenToExpenses(groupId, new ExpenseRepository.ExpensesListener() {
            @Override
            public void onExpenses(List<Expense> expenses) {
                if (!isAdded()) {
                    return;
                }
                groupExpenses.clear();
                groupExpenses.addAll(expenses);
                expensesLoaded = true;
                updateExpenseSummary();
            }

            @Override
            public void onError(String friendlyMessage) {
                expenseSummaryFailed = true;
                if (isAdded()) {
                    expenseSummaryCard.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), friendlyMessage, Toast.LENGTH_LONG).show();
                }
            }
        });
        expenseRepository.listenToSettlements(groupId,
                new ExpenseRepository.SettlementsListener() {
                    @Override
                    public void onSettlements(List<Settlement> settlements) {
                        if (!isAdded()) {
                            return;
                        }
                        groupSettlements.clear();
                        groupSettlements.addAll(settlements);
                        settlementsLoaded = true;
                        updateExpenseSummary();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        expenseSummaryFailed = true;
                        if (isAdded()) {
                            expenseSummaryCard.setVisibility(View.GONE);
                            Toast.makeText(requireContext(), friendlyMessage,
                                    Toast.LENGTH_LONG).show();
                        }
                    }
                });
    }

    private void updateExpenseSummary() {
        if (!isAdded() || !expensesLoaded || !settlementsLoaded || expenseSummaryFailed) {
            return;
        }
        try {
            long total = 0;
            for (Expense expense : groupExpenses) {
                total = Math.addExact(total, expense.getAmountInMillimes());
            }
            Map<String, Long> balances =
                    ExpenseRepository.calculateBalances(groupExpenses, groupSettlements);
            long balance = currentUserId == null ? 0L : balances.getOrDefault(currentUserId, 0L);
            expenseTotalText.setText(getString(R.string.home_expense_total,
                    CurrencyUtils.formatMillimes(total)));
            if (balance > 0) {
                expenseBalanceText.setText(getString(R.string.home_expense_owed,
                        CurrencyUtils.formatMillimes(balance)));
            } else if (balance < 0) {
                expenseBalanceText.setText(getString(R.string.home_expense_owe,
                        CurrencyUtils.formatMillimes(balance).substring(1)));
            } else {
                expenseBalanceText.setText(R.string.home_expense_settled);
            }
            expenseSummaryCard.setVisibility(View.VISIBLE);
        } catch (ArithmeticException | IllegalArgumentException exception) {
            expenseSummaryCard.setVisibility(View.GONE);
        }
    }

    private void listenToShoppingItems() {
        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            shoppingSummaryCard.setVisibility(View.GONE);
            return;
        }
        shoppingRepository.listenToItems(groupId, new ShoppingRepository.ItemsListener() {
            @Override
            public void onItems(List<ShoppingItem> items) {
                if (!isAdded()) {
                    return;
                }
                int toBuy = 0;
                int purchased = 0;
                for (ShoppingItem item : items) {
                    if (item.isPurchased()) {
                        purchased++;
                    } else {
                        toBuy++;
                    }
                }
                toBuyCountText.setText(getString(R.string.home_shopping_to_buy, toBuy));
                purchasedCountText.setText(getString(R.string.home_shopping_purchased, purchased));
                shoppingSummaryCard.setVisibility(View.VISIBLE);
            }

            @Override
            public void onError(String friendlyMessage) {
                if (!isAdded()) {
                    return;
                }
                shoppingSummaryCard.setVisibility(View.GONE);
                Toast.makeText(requireContext(), friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadGroup() {
        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            openGroupSelection();
            return;
        }
        progressIndicator.setVisibility(View.VISIBLE);
        groupRepository.getGroup(groupId, new GroupRepository.Callback<Group>() {
            @Override
            public void onSuccess(Group group) {
                if (!isAdded()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                groupNameText.setText(group.getName());
                inviteCodeText.setText(getString(R.string.group_invite_code, group.getInviteCode()));
                sessionManager.saveActiveGroup(group.getId(), group.getName());
            }

            @Override
            public void onError(String friendlyMessage) {
                if (!isAdded()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                Toast.makeText(requireContext(), friendlyMessage, Toast.LENGTH_LONG).show();
                sessionManager.clearActiveGroup();
                openGroupSelection();
            }
        });
    }

    private void switchGroup() {
        sessionManager.clearActiveGroup();
        openGroupSelection();
    }

    private void openGroupSelection() {
        if (!isAdded()) {
            return;
        }
        Intent intent = new Intent(requireContext(), GroupSelectionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }
}
