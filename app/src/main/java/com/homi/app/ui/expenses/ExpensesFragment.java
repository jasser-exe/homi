package com.homi.app.ui.expenses;

import android.content.Intent;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.ListenerRegistration;
import com.homi.app.R;
import com.homi.app.adapters.BudgetAdapter;
import com.homi.app.adapters.SpendRequestAdapter;
import com.homi.app.data.models.BudgetTransaction;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.SpendRequest;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.BudgetCalculator;
import com.homi.app.data.repositories.BudgetRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.data.repositories.SpendRequestRepository;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.FirestoreListenerManager;
import com.homi.app.utils.SessionManager;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class ExpensesFragment extends Fragment {
    private final BudgetRepository budgetRepository = new BudgetRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final SpendRequestRepository spendRequestRepository = new SpendRequestRepository();
    private final List<BudgetTransaction> transactions = new ArrayList<>();
    private BudgetAdapter budgetAdapter;
    private ProgressBar progressIndicator;
    private TextView depositedAmountText;
    private TextView remainingBalanceText;
    private TextView totalSpentText;
    private TextView spentByMeText;
    private TextView chartEmptyState;
    private TextView historyEmptyState;
    private TextView permissionHint;
    private LinearLayout chartRows;
    private MaterialButton addFundsButton;
    private MaterialButton addExpenseButton;
    private MaterialButton requestPermissionButton;
    private View permissionRequestsCard;
    private RecyclerView permissionRequestsList;
    private SpendRequestAdapter spendRequestAdapter;
    private ChipGroup filters;
    private ListenerRegistration membersRegistration;
    private String groupId;
    private String currentUserId;
    private String currentUserRole;
    private boolean currentUserCanSpend;
    private boolean transactionsLoaded;
    private boolean permissionsLoaded;
    private boolean transactionLoadFailed;
    private boolean permissionLoadFailed;
    private boolean requestLoaded;
    private boolean requestInFlight;
    private boolean adminRequestListenerStarted;
    private String myRequestStatus;
    private Map<String, Long> balancesAfter = Collections.emptyMap();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_expenses, container, false);
        depositedAmountText = view.findViewById(R.id.budgetDepositedAmount);
        remainingBalanceText = view.findViewById(R.id.budgetRemainingBalance);
        totalSpentText = view.findViewById(R.id.budgetTotalSpent);
        spentByMeText = view.findViewById(R.id.budgetSpentByMe);
        chartRows = view.findViewById(R.id.budgetChartRows);
        chartEmptyState = view.findViewById(R.id.budgetChartEmptyState);
        historyEmptyState = view.findViewById(R.id.budgetHistoryEmptyState);
        permissionHint = view.findViewById(R.id.budgetPermissionHint);
        requestPermissionButton = view.findViewById(R.id.requestSpendPermissionButton);
        permissionRequestsCard = view.findViewById(R.id.permissionRequestsCard);
        permissionRequestsList = view.findViewById(R.id.permissionRequestsList);
        progressIndicator = view.findViewById(R.id.budgetProgressIndicator);
        addFundsButton = view.findViewById(R.id.addFundsButton);
        addExpenseButton = view.findViewById(R.id.addBudgetExpenseButton);
        filters = view.findViewById(R.id.budgetFilters);
        filters.setOnCheckedChangeListener((group, checkedId) -> applyFilter());
        addFundsButton.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AddFundsActivity.class)));
        addExpenseButton.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AddExpenseActivity.class)));
        requestPermissionButton.setOnClickListener(v -> requestSpendingPermission());

        permissionRequestsList.setLayoutManager(new LinearLayoutManager(requireContext()));
        permissionRequestsList.setNestedScrollingEnabled(false);
        spendRequestAdapter = new SpendRequestAdapter(new SpendRequestAdapter.DecisionListener() {
            @Override
            public void onApprove(SpendRequest request) {
                answerRequest(request, true);
            }

            @Override
            public void onDecline(SpendRequest request) {
                answerRequest(request, false);
            }
        });
        permissionRequestsList.setAdapter(spendRequestAdapter);

        RecyclerView history = view.findViewById(R.id.budgetHistoryList);
        history.setLayoutManager(new LinearLayoutManager(requireContext()));
        history.setNestedScrollingEnabled(false);
        budgetAdapter = new BudgetAdapter();
        history.setAdapter(budgetAdapter);
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        groupId = new SessionManager(requireContext()).getActiveGroupId();
        FirebaseUser currentUser = new AuthRepository().getCurrentUser();
        currentUserId = currentUser == null ? null : currentUser.getUid();
        if (groupId == null || groupId.trim().isEmpty()) {
            showLoadError(getString(R.string.error_group_unavailable));
            return;
        }

        transactions.clear();
        transactionsLoaded = false;
        permissionsLoaded = false;
        transactionLoadFailed = false;
        permissionLoadFailed = false;
        requestLoaded = false;
        requestInFlight = false;
        adminRequestListenerStarted = false;
        myRequestStatus = null;
        spendRequestAdapter.submitRequests(new ArrayList<>());
        permissionRequestsCard.setVisibility(View.GONE);
        balancesAfter = Collections.emptyMap();
        currentUserRole = null;
        currentUserCanSpend = false;
        progressIndicator.setVisibility(View.VISIBLE);
        chartRows.removeAllViews();
        historyEmptyState.setVisibility(View.GONE);
        budgetAdapter.submitTransactions(transactions, balancesAfter);
        updateActionButtons();

        budgetRepository.listenToTransactions(groupId, new BudgetRepository.TransactionsListener() {
            @Override
            public void onTransactions(List<BudgetTransaction> result) {
                if (!isAdded()) {
                    return;
                }
                transactionLoadFailed = false;
                transactions.clear();
                transactions.addAll(result);
                transactionsLoaded = true;
                renderBudget();
            }

            @Override
            public void onError(String friendlyMessage) {
                if (!isAdded()) {
                    return;
                }
                transactionLoadFailed = true;
                transactionsLoaded = true;
                showMessage(friendlyMessage);
                renderBudget();
            }
        });

        if (currentUserId != null) {
            spendRequestRepository.listenToMyRequest(groupId, currentUserId,
                    new SpendRequestRepository.MyRequestListener() {
                        @Override
                        public void onRequest(SpendRequest request) {
                            if (!isAdded()) {
                                return;
                            }
                            requestLoaded = true;
                            myRequestStatus = request == null ? null : request.getStatus();
                            updateActionButtons();
                        }

                        @Override
                        public void onError(String friendlyMessage) {
                            if (!isAdded()) {
                                return;
                            }
                            requestLoaded = true;
                            updateActionButtons();
                            showMessage(friendlyMessage);
                        }
                    });
        }

        membersRegistration = groupRepository.listenToMembers(groupId,
                new GroupRepository.MembersListener() {
                    @Override
                    public void onMembers(List<GroupMember> members) {
                        if (!isAdded()) {
                            return;
                        }
                        permissionLoadFailed = false;
                        permissionsLoaded = true;
                        currentUserRole = null;
                        currentUserCanSpend = false;
                        for (GroupMember member : members) {
                            if (currentUserId != null && currentUserId.equals(member.getUid())) {
                                currentUserRole = member.getRole();
                                currentUserCanSpend = member.isCanSpend();
                                break;
                            }
                        }
                        boolean isAdmin = Group.ROLE_ADMIN.equals(currentUserRole);
                        if (isAdmin && !adminRequestListenerStarted) {
                            listenToAdminRequests();
                        } else if (!isAdmin && adminRequestListenerStarted) {
                            spendRequestRepository.removePendingRequestsListener();
                            adminRequestListenerStarted = false;
                            permissionRequestsCard.setVisibility(View.GONE);
                        }
                        updateActionButtons();
                        updateProgress();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        if (!isAdded()) {
                            return;
                        }
                        permissionsLoaded = true;
                        permissionLoadFailed = true;
                        updateActionButtons();
                        updateProgress();
                        showMessage(friendlyMessage);
                    }
                });
    }

    @Override
    public void onStop() {
        budgetRepository.removeTransactionsListener();
        spendRequestRepository.removeListeners();
        adminRequestListenerStarted = false;
        if (membersRegistration != null) {
            FirestoreListenerManager.remove(membersRegistration);
            membersRegistration = null;
        }
        super.onStop();
    }

    private void renderBudget() {
        if (!isAdded()) {
            return;
        }
        if (transactionLoadFailed) {
            setSummaryUnavailable();
            balancesAfter = Collections.emptyMap();
            budgetAdapter.submitTransactions(new ArrayList<>(), balancesAfter);
            historyEmptyState.setText(R.string.budget_history_unavailable);
            historyEmptyState.setVisibility(View.VISIBLE);
            updateProgress();
            return;
        }

        try {
            BudgetCalculator.Summary summary = BudgetCalculator.calculate(transactions);
            remainingBalanceText.setText(CurrencyUtils.formatMillimes(summary.getRemainingBalance()));
            depositedAmountText.setText(getString(R.string.budget_total_funds_added,
                    CurrencyUtils.formatMillimes(summary.getTotalDeposited())));
            totalSpentText.setText(getString(R.string.budget_total_spent,
                    CurrencyUtils.formatMillimes(summary.getTotalSpent())));
            balancesAfter = summary.getBalanceAfterTransactions();
            long mySpending = currentUserId == null
                    ? 0L : summary.getSpentByMember().getOrDefault(currentUserId, 0L);
            spentByMeText.setText(getString(R.string.budget_spent_by_me,
                    CurrencyUtils.formatMillimes(mySpending)));
            renderChart(summary);
            applyFilter();
        } catch (ArithmeticException | IllegalArgumentException exception) {
            setSummaryUnavailable();
            chartRows.removeAllViews();
            chartEmptyState.setText(R.string.budget_calculation_error);
            chartEmptyState.setVisibility(View.VISIBLE);
            balancesAfter = Collections.emptyMap();
            budgetAdapter.submitTransactions(new ArrayList<>(), balancesAfter);
            historyEmptyState.setText(R.string.budget_calculation_error);
            historyEmptyState.setVisibility(View.VISIBLE);
        }
        updateProgress();
    }

    private void renderChart(BudgetCalculator.Summary summary) {
        chartRows.removeAllViews();
        long totalDeposited = summary.getTotalDeposited();
        if (totalDeposited <= 0) {
            chartEmptyState.setText(R.string.budget_chart_empty);
            chartEmptyState.setVisibility(View.VISIBLE);
            return;
        }

        chartEmptyState.setVisibility(View.GONE);
        addChartRow(getString(R.string.budget_category_funds), totalDeposited,
                totalDeposited, R.color.primary, true);

        List<Map.Entry<String, Long>> categories =
                new ArrayList<>(summary.getSpentByCategory().entrySet());
        Collections.sort(categories, (first, second) ->
                Long.compare(second.getValue(), first.getValue()));
        for (Map.Entry<String, Long> category : categories) {
            if (category.getValue() > 0) {
                addChartRow(getString(categoryLabel(category.getKey())), category.getValue(),
                        totalDeposited, R.color.warning, false);
            }
        }
        addChartRow(getString(R.string.budget_category_remaining),
                Math.max(0L, summary.getRemainingBalance()), totalDeposited,
                R.color.success, false);
    }

    private void addChartRow(String label, long amount, long total, int color, boolean fullWidth) {
        LinearLayout row = new LinearLayout(requireContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(6), 0, dp(6));

        TextView labelView = new TextView(requireContext());
        labelView.setText(label);
        labelView.setTextColor(requireContext().getColor(R.color.text_primary));
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        row.addView(labelView, new LinearLayout.LayoutParams(dp(82),
                ViewGroup.LayoutParams.WRAP_CONTENT));

        FrameLayout track = new FrameLayout(requireContext());
        track.setBackgroundColor(requireContext().getColor(R.color.border));
        LinearLayout.LayoutParams trackParams =
                new LinearLayout.LayoutParams(0, dp(12), 1f);
        trackParams.setMargins(dp(4), 0, dp(8), 0);
        row.addView(track, trackParams);
        View bar = new View(requireContext());
        bar.setBackgroundColor(requireContext().getColor(color));
        track.addView(bar, new FrameLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.START));
        track.post(() -> {
            int width = track.getWidth();
            int barWidth = fullWidth ? width : scaledWidth(amount, total, width);
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(barWidth,
                    ViewGroup.LayoutParams.MATCH_PARENT, Gravity.START);
            bar.setLayoutParams(params);
        });

        TextView amountView = new TextView(requireContext());
        amountView.setText(CurrencyUtils.formatMillimes(amount));
        amountView.setTextColor(requireContext().getColor(R.color.text_secondary));
        amountView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        amountView.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        row.addView(amountView, new LinearLayout.LayoutParams(dp(98),
                ViewGroup.LayoutParams.WRAP_CONTENT));
        chartRows.addView(row);
    }

    private int scaledWidth(long amount, long total, int maxWidth) {
        if (amount <= 0 || total <= 0 || maxWidth <= 0) {
            return 0;
        }
        if (amount >= total) {
            return maxWidth;
        }
        return BigDecimal.valueOf(amount)
                .multiply(BigDecimal.valueOf(maxWidth))
                .divide(BigDecimal.valueOf(total), 0, RoundingMode.DOWN)
                .intValue();
    }

    private void applyFilter() {
        if (budgetAdapter == null) {
            return;
        }
        int selected = filters.getCheckedChipId();
        List<BudgetTransaction> filtered = new ArrayList<>();
        for (BudgetTransaction transaction : transactions) {
            boolean include = selected == R.id.budgetFilterAll
                    || (selected == R.id.budgetFilterDeposits
                    && BudgetTransaction.TYPE_DEPOSIT.equals(transaction.getType()))
                    || (selected == R.id.budgetFilterSpending
                    && BudgetTransaction.TYPE_SPEND.equals(transaction.getType()));
            if (include) {
                filtered.add(transaction);
            }
        }
        budgetAdapter.submitTransactions(filtered, balancesAfter);
        historyEmptyState.setText(transactions.isEmpty()
                ? R.string.budget_history_empty : R.string.budget_filter_empty);
        historyEmptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private int categoryLabel(String category) {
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

    private void updateActionButtons() {
        if (addFundsButton == null) {
            return;
        }
        if (!permissionsLoaded || permissionLoadFailed) {
            addFundsButton.setVisibility(View.GONE);
            addExpenseButton.setVisibility(View.GONE);
            permissionHint.setVisibility(View.GONE);
            requestPermissionButton.setVisibility(View.GONE);
            permissionRequestsCard.setVisibility(View.GONE);
            return;
        }
        boolean isAdmin = Group.ROLE_ADMIN.equals(currentUserRole);
        boolean canSpend = isAdmin || currentUserCanSpend;
        addFundsButton.setVisibility(isAdmin ? View.VISIBLE : View.GONE);
        addExpenseButton.setVisibility(canSpend ? View.VISIBLE : View.GONE);
        boolean canRequest = !isAdmin && !canSpend;
        requestPermissionButton.setVisibility(canRequest ? View.VISIBLE : View.GONE);
        boolean requestPending = SpendRequest.STATUS_PENDING.equals(myRequestStatus);
        permissionHint.setVisibility(canRequest && requestPending
                || canRequest && SpendRequest.STATUS_DECLINED.equals(myRequestStatus)
                ? View.VISIBLE : View.GONE);
        if (canRequest && requestPending) {
            permissionHint.setText(R.string.spend_request_pending);
        } else if (canRequest && SpendRequest.STATUS_DECLINED.equals(myRequestStatus)) {
            permissionHint.setText(R.string.spend_request_declined);
        }
        requestPermissionButton.setEnabled(requestLoaded && !requestInFlight && !requestPending);
        if (!isAdmin) {
            permissionRequestsCard.setVisibility(View.GONE);
        }
    }

    private void listenToAdminRequests() {
        adminRequestListenerStarted = true;
        spendRequestRepository.listenToPendingRequests(groupId,
                new SpendRequestRepository.PendingRequestsListener() {
                    @Override
                    public void onRequests(List<SpendRequest> requests) {
                        if (!isAdded()) {
                            return;
                        }
                        spendRequestAdapter.submitRequests(requests);
                        permissionRequestsCard.setVisibility(requests.isEmpty()
                                ? View.GONE : View.VISIBLE);
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        if (!isAdded()) {
                            return;
                        }
                        permissionRequestsCard.setVisibility(View.GONE);
                        showMessage(friendlyMessage);
                    }
                });
    }

    private void requestSpendingPermission() {
        requestInFlight = true;
        updateActionButtons();
        spendRequestRepository.requestPermission(groupId,
                new SpendRequestRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        if (!isAdded()) {
                            return;
                        }
                        requestInFlight = false;
                        myRequestStatus = SpendRequest.STATUS_PENDING;
                        updateActionButtons();
                        Toast.makeText(requireContext(), R.string.spend_request_sent,
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        if (!isAdded()) {
                            return;
                        }
                        requestInFlight = false;
                        updateActionButtons();
                        showMessage(friendlyMessage);
                    }
                });
    }

    private void answerRequest(SpendRequest request, boolean approve) {
        SpendRequestRepository.Callback<Void> callback =
                new SpendRequestRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        if (!isAdded()) {
                            return;
                        }
                        Toast.makeText(requireContext(), approve
                                        ? R.string.spend_request_approved
                                        : R.string.spend_request_declined_by_admin,
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        if (!isAdded()) {
                            return;
                        }
                        spendRequestAdapter.setRequestPending(request.getRequesterId(), false);
                        showMessage(friendlyMessage);
                    }
                };
        if (approve) {
            spendRequestRepository.approve(groupId, request.getRequesterId(), callback);
        } else {
            spendRequestRepository.decline(groupId, request.getRequesterId(), callback);
        }
    }

    private void updateProgress() {
        progressIndicator.setVisibility(transactionsLoaded && permissionsLoaded
                ? View.GONE : View.VISIBLE);
    }

    private void setSummaryUnavailable() {
        depositedAmountText.setText(R.string.budget_calculation_error);
        remainingBalanceText.setText(R.string.budget_calculation_error);
        totalSpentText.setText(R.string.budget_calculation_error);
        spentByMeText.setText(R.string.budget_calculation_error);
        chartRows.removeAllViews();
        chartEmptyState.setVisibility(View.GONE);
    }

    private void showLoadError(String message) {
        if (!isAdded()) {
            return;
        }
        historyEmptyState.setText(message);
        historyEmptyState.setVisibility(View.VISIBLE);
        progressIndicator.setVisibility(View.GONE);
    }

    private void showMessage(String message) {
        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
