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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseUser;
import com.homi.app.R;
import com.homi.app.adapters.ActivityAdapter;
import com.homi.app.adapters.UpcomingTaskAdapter;
import com.homi.app.data.models.ActivityEntry;
import com.homi.app.data.models.BudgetTransaction;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.ShoppingItem;
import com.homi.app.data.models.SpendRequest;
import com.homi.app.data.models.Task;
import com.homi.app.data.repositories.ActivityRepository;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.BudgetCalculator;
import com.homi.app.data.repositories.BudgetRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.data.repositories.ShoppingRepository;
import com.homi.app.data.repositories.SpendRequestRepository;
import com.homi.app.data.repositories.TaskRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.ui.members.MembersActivity;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

public class HomeFragment extends Fragment {
    private static final int UPCOMING_TASK_LIMIT = 3;
    private static final int BADGE_MAX_COUNT = 9;

    private final GroupRepository groupRepository = new GroupRepository();
    private final TaskRepository taskRepository = new TaskRepository();
    private final ShoppingRepository shoppingRepository = new ShoppingRepository();
    private final BudgetRepository budgetRepository = new BudgetRepository();
    private final ActivityRepository activityRepository = new ActivityRepository();
    private final SpendRequestRepository spendRequestRepository = new SpendRequestRepository();
    private final List<BudgetTransaction> budgetTransactions = new ArrayList<>();

    private SessionManager sessionManager;
    private TextView groupNameText;
    private TextView toBuyCountText;
    private TextView purchasedCountText;
    private TextView budgetRemainingText;
    private TextView budgetDepositedText;
    private TextView budgetSpentText;
    private TextView openTaskCountText;
    private TextView dueTodayTaskCountText;
    private TextView completedTaskCountText;
    private TextView pendingRequestBadge;
    private TextView upcomingTasksEmpty;
    private TextView recentActivityEmpty;
    private View budgetSummaryCard;
    private View shoppingSummaryCard;
    private ProgressBar progressIndicator;
    private RecyclerView upcomingTasksList;
    private RecyclerView recentActivityList;
    private UpcomingTaskAdapter upcomingTaskAdapter;
    private ActivityAdapter activityAdapter;
    private boolean homeStarted;
    private String currentUserId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        sessionManager = new SessionManager(requireContext());
        groupNameText = view.findViewById(R.id.groupNameText);
        toBuyCountText = view.findViewById(R.id.toBuyCountText);
        purchasedCountText = view.findViewById(R.id.purchasedCountText);
        budgetRemainingText = view.findViewById(R.id.homeBudgetRemainingText);
        budgetDepositedText = view.findViewById(R.id.homeBudgetDepositedText);
        budgetSpentText = view.findViewById(R.id.homeBudgetSpentText);
        openTaskCountText = view.findViewById(R.id.openTaskCount);
        dueTodayTaskCountText = view.findViewById(R.id.dueTodayTaskCount);
        completedTaskCountText = view.findViewById(R.id.completedTaskCount);
        pendingRequestBadge = view.findViewById(R.id.pendingSpendRequestBadge);
        upcomingTasksEmpty = view.findViewById(R.id.upcomingTasksEmpty);
        recentActivityEmpty = view.findViewById(R.id.recentActivityEmpty);
        budgetSummaryCard = view.findViewById(R.id.homeBudgetSummaryCard);
        shoppingSummaryCard = view.findViewById(R.id.shoppingSummaryCard);
        progressIndicator = view.findViewById(R.id.progressIndicator);

        upcomingTaskAdapter = new UpcomingTaskAdapter();
        upcomingTasksList = view.findViewById(R.id.upcomingTasksList);
        upcomingTasksList.setLayoutManager(new LinearLayoutManager(requireContext()));
        upcomingTasksList.setNestedScrollingEnabled(false);
        upcomingTasksList.setAdapter(upcomingTaskAdapter);

        activityAdapter = new ActivityAdapter();
        recentActivityList = view.findViewById(R.id.recentActivityList);
        recentActivityList.setLayoutManager(new LinearLayoutManager(requireContext()));
        recentActivityList.setNestedScrollingEnabled(false);
        recentActivityList.setAdapter(activityAdapter);

        view.findViewById(R.id.membersButton).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MembersActivity.class)));
        view.findViewById(R.id.switchGroupButton).setOnClickListener(v -> switchGroup());
        loadGroup();
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        homeStarted = true;
        pendingRequestBadge.setVisibility(View.GONE);
        FirebaseUser currentUser = new AuthRepository().getCurrentUser();
        currentUserId = currentUser == null ? null : currentUser.getUid();
        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            openGroupSelection();
            return;
        }
        listenToBudget(groupId);
        listenToTasks(groupId);
        listenToShopping(groupId);
        listenToActivity(groupId);
        listenToAdminSpendRequests(groupId, currentUser);
    }

    @Override
    public void onStop() {
        homeStarted = false;
        removeDashboardListeners();
        super.onStop();
    }

    @Override
    public void onDestroyView() {
        homeStarted = false;
        removeDashboardListeners();
        groupNameText = null;
        toBuyCountText = null;
        purchasedCountText = null;
        budgetRemainingText = null;
        budgetDepositedText = null;
        budgetSpentText = null;
        openTaskCountText = null;
        dueTodayTaskCountText = null;
        completedTaskCountText = null;
        pendingRequestBadge = null;
        upcomingTasksEmpty = null;
        recentActivityEmpty = null;
        budgetSummaryCard = null;
        shoppingSummaryCard = null;
        progressIndicator = null;
        upcomingTasksList = null;
        recentActivityList = null;
        upcomingTaskAdapter = null;
        activityAdapter = null;
        super.onDestroyView();
    }

    private void listenToBudget(String groupId) {
        budgetSummaryCard.setVisibility(View.VISIBLE);
        budgetRepository.listenToTransactions(groupId, new BudgetRepository.TransactionsListener() {
            @Override
            public void onTransactions(List<BudgetTransaction> transactions) {
                if (!isDashboardActive()) {
                    return;
                }
                budgetTransactions.clear();
                budgetTransactions.addAll(transactions);
                try {
                    BudgetCalculator.Summary summary = BudgetCalculator.calculate(budgetTransactions);
                    budgetRemainingText.setText(CurrencyUtils.formatMillimes(
                            summary.getRemainingBalance()));
                    budgetDepositedText.setText(getString(R.string.budget_total_funds_added,
                            CurrencyUtils.formatMillimes(summary.getTotalDeposited())));
                    budgetSpentText.setText(getString(R.string.budget_total_spent,
                            CurrencyUtils.formatMillimes(summary.getTotalSpent())));
                } catch (ArithmeticException | IllegalArgumentException exception) {
                    showToast(getString(R.string.budget_calculation_error));
                }
            }

            @Override
            public void onError(String friendlyMessage) {
                if (isDashboardActive()) {
                    showToast(friendlyMessage);
                }
            }
        });
    }

    private void listenToTasks(String groupId) {
        taskRepository.listenToTasks(groupId, new TaskRepository.TasksListener() {
            @Override
            public void onTasks(List<Task> tasks) {
                if (isDashboardActive()) {
                    renderTaskSummary(tasks);
                }
            }

            @Override
            public void onError(String friendlyMessage) {
                if (isDashboardActive()) {
                    showToast(friendlyMessage);
                }
            }
        });
    }

    private void renderTaskSummary(List<Task> tasks) {
        long startOfToday = startOfTodayMillis();
        Calendar tomorrow = Calendar.getInstance();
        tomorrow.setTimeInMillis(startOfToday);
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        long startOfTomorrow = tomorrow.getTimeInMillis();

        int open = 0;
        int dueToday = 0;
        int completed = 0;
        List<Task> overdueTasks = new ArrayList<>();
        List<Task> futureTasks = new ArrayList<>();
        for (Task task : tasks) {
            boolean isCompleted = Task.STATUS_COMPLETED.equals(task.getStatus());
            if (isCompleted) {
                completed++;
                continue;
            }
            if (Task.STATUS_TODO.equals(task.getStatus())
                    || Task.STATUS_IN_PROGRESS.equals(task.getStatus())) {
                open++;
            }
            if (task.getDueDate() == null) {
                continue;
            }
            long dueMillis = task.getDueDate().toDate().getTime();
            if (dueMillis < startOfToday) {
                overdueTasks.add(task);
            } else {
                futureTasks.add(task);
                if (dueMillis < startOfTomorrow) {
                    dueToday++;
                }
            }
        }
        Comparator<Task> byDueDate = Comparator.comparing(
                task -> task.getDueDate().toDate());
        Collections.sort(overdueTasks, byDueDate);
        Collections.sort(futureTasks, byDueDate);

        List<Task> displayTasks = new ArrayList<>(overdueTasks);
        for (int index = 0; index < Math.min(UPCOMING_TASK_LIMIT, futureTasks.size()); index++) {
            displayTasks.add(futureTasks.get(index));
        }

        openTaskCountText.setText(String.valueOf(open));
        dueTodayTaskCountText.setText(String.valueOf(dueToday));
        completedTaskCountText.setText(String.valueOf(completed));
        upcomingTaskAdapter.submitTasks(displayTasks, startOfToday);
        upcomingTasksEmpty.setVisibility(displayTasks.isEmpty() ? View.VISIBLE : View.GONE);
        upcomingTasksList.setVisibility(displayTasks.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void listenToShopping(String groupId) {
        shoppingRepository.listenToItems(groupId, new ShoppingRepository.ItemsListener() {
                    @Override
                    public void onItems(List<ShoppingItem> items) {
                        if (!isDashboardActive()) {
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
                        purchasedCountText.setText(
                                getString(R.string.home_shopping_purchased, purchased));
                        shoppingSummaryCard.setVisibility(View.VISIBLE);
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        if (isDashboardActive()) {
                            showToast(friendlyMessage);
                        }
                    }
                });
    }

    private void listenToActivity(String groupId) {
        activityRepository.listenToRecentActivity(groupId,
                new ActivityRepository.ActivityListener() {
                    @Override
                    public void onEntries(List<ActivityEntry> entries) {
                        if (!isDashboardActive()) {
                            return;
                        }
                        activityAdapter.submitEntries(entries);
                        recentActivityEmpty.setVisibility(entries.isEmpty() ? View.VISIBLE : View.GONE);
                        recentActivityList.setVisibility(entries.isEmpty() ? View.GONE : View.VISIBLE);
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        if (!isDashboardActive()) {
                            return;
                        }
                        activityAdapter.submitEntries(Collections.emptyList());
                        recentActivityEmpty.setVisibility(View.VISIBLE);
                        recentActivityList.setVisibility(View.GONE);
                        showToast(friendlyMessage);
                    }
                });
    }

    private void listenToAdminSpendRequests(String groupId, FirebaseUser currentUser) {
        if (currentUser == null) {
            return;
        }
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                if (!isDashboardActive()) {
                    return;
                }
                boolean isAdmin = false;
                for (GroupMember member : members) {
                    if (currentUser.getUid().equals(member.getUid())) {
                        isAdmin = Group.ROLE_ADMIN.equals(member.getRole());
                        break;
                    }
                }
                if (isAdmin) {
                    spendRequestRepository.listenToPendingRequests(groupId,
                            new SpendRequestRepository.PendingRequestsListener() {
                                @Override
                                public void onRequests(List<SpendRequest> requests) {
                                    if (!isDashboardActive()) {
                                        return;
                                    }
                                    int count = requests.size();
                                    if (count == 0) {
                                        pendingRequestBadge.setVisibility(View.GONE);
                                    } else {
                                        pendingRequestBadge.setText(count > BADGE_MAX_COUNT
                                                ? getString(R.string.spend_request_badge_overflow)
                                                : String.valueOf(count));
                                        pendingRequestBadge.setContentDescription(
                                                getString(R.string.spend_request_badge, count));
                                        pendingRequestBadge.setVisibility(View.VISIBLE);
                                    }
                                }

                                @Override
                                public void onError(String friendlyMessage) {
                                    if (isDashboardActive()) {
                                        showToast(friendlyMessage);
                                    }
                                }
                            });
                }
            }

            @Override
            public void onError(String friendlyMessage) {
                if (isDashboardActive()) {
                    showToast(friendlyMessage);
                }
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
                if (!isAdded() || groupNameText == null) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                groupNameText.setText(group.getName());
                sessionManager.saveActiveGroup(group.getId(), group.getName());
            }

            @Override
            public void onError(String friendlyMessage) {
                if (!isAdded() || groupNameText == null) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                showToast(friendlyMessage);
                sessionManager.clearActiveGroup();
                openGroupSelection();
            }
        });
    }

    private void removeDashboardListeners() {
        taskRepository.removeTasksListener();
        shoppingRepository.removeItemsListener();
        budgetRepository.removeTransactionsListener();
        activityRepository.removeListener();
        spendRequestRepository.removeListeners();
    }

    private boolean isDashboardActive() {
        return homeStarted && isAdded() && getView() != null;
    }

    private long startOfTodayMillis() {
        Calendar today = Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY, 0);
        today.set(Calendar.MINUTE, 0);
        today.set(Calendar.SECOND, 0);
        today.set(Calendar.MILLISECOND, 0);
        return today.getTimeInMillis();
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

    private void showToast(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
        }
    }
}
