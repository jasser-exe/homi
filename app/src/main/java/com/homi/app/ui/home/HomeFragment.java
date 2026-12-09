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
import com.homi.app.data.models.BudgetTransaction;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.ShoppingItem;
import com.homi.app.data.repositories.BudgetCalculator;
import com.homi.app.data.repositories.BudgetRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.data.repositories.ShoppingRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.ui.members.MembersActivity;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class HomeFragment extends Fragment {
    private final GroupRepository groupRepository = new GroupRepository();
    private final ShoppingRepository shoppingRepository = new ShoppingRepository();
    private final BudgetRepository budgetRepository = new BudgetRepository();
    private final List<BudgetTransaction> budgetTransactions = new ArrayList<>();
    private SessionManager sessionManager;
    private TextView groupNameText;
    private TextView inviteCodeText;
    private TextView toBuyCountText;
    private TextView purchasedCountText;
    private View shoppingSummaryCard;
    private TextView budgetRemainingText;
    private View budgetSummaryCard;
    private ProgressBar progressIndicator;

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
        budgetRemainingText = view.findViewById(R.id.homeBudgetRemainingText);
        budgetSummaryCard = view.findViewById(R.id.homeBudgetSummaryCard);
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
        listenToBudgetSummary();
    }

    @Override
    public void onStop() {
        shoppingRepository.removeItemsListener();
        budgetRepository.removeTransactionsListener();
        super.onStop();
    }

    private void listenToBudgetSummary() {
        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            budgetSummaryCard.setVisibility(View.GONE);
            return;
        }

        budgetSummaryCard.setVisibility(View.GONE);
        budgetTransactions.clear();
        budgetRepository.listenToTransactions(groupId, new BudgetRepository.TransactionsListener() {
            @Override
            public void onTransactions(List<BudgetTransaction> transactions) {
                if (!isAdded()) {
                    return;
                }
                budgetTransactions.clear();
                budgetTransactions.addAll(transactions);
                updateBudgetSummary();
            }

            @Override
            public void onError(String friendlyMessage) {
                if (isAdded()) {
                    budgetSummaryCard.setVisibility(View.GONE);
                    Toast.makeText(requireContext(), friendlyMessage, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    private void updateBudgetSummary() {
        if (!isAdded()) {
            return;
        }
        try {
            long remaining = BudgetCalculator.calculate(budgetTransactions).getRemainingBalance();
            budgetRemainingText.setText(getString(R.string.budget_remaining_value,
                    CurrencyUtils.formatMillimes(remaining)));
            budgetSummaryCard.setVisibility(View.VISIBLE);
        } catch (ArithmeticException | IllegalArgumentException exception) {
            budgetSummaryCard.setVisibility(View.GONE);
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
