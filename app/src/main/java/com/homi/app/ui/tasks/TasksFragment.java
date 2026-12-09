package com.homi.app.ui.tasks;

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

import com.google.android.material.chip.ChipGroup;
import com.google.firebase.auth.FirebaseUser;
import com.homi.app.R;
import com.homi.app.adapters.TaskAdapter;
import com.homi.app.data.models.Task;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.TaskRepository;
import com.homi.app.ui.tasks.CreateTaskActivity;
import com.homi.app.ui.tasks.TaskDetailsActivity;
import com.homi.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TasksFragment extends Fragment {
    private final TaskRepository taskRepository = new TaskRepository();
    private final AuthRepository authRepository = new AuthRepository();
    private final List<Task> allTasks = new ArrayList<>();
    private TaskAdapter taskAdapter;
    private ProgressBar progressIndicator;
    private TextView emptyState;
    private ChipGroup taskFilters;
    private boolean hasLoadedTasks;
    private String groupId;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_tasks, container, false);
        RecyclerView taskList = view.findViewById(R.id.taskList);
        taskList.setLayoutManager(new LinearLayoutManager(requireContext()));
        FirebaseUser currentUser = authRepository.getCurrentUser();
        String currentUserId = currentUser == null ? null : currentUser.getUid();
        taskAdapter = new TaskAdapter(this::openTask, this::claimTask,
                this::markTaskCompleted, currentUserId);
        taskList.setAdapter(taskAdapter);

        progressIndicator = view.findViewById(R.id.progressIndicator);
        emptyState = view.findViewById(R.id.emptyState);
        taskFilters = view.findViewById(R.id.taskFilters);
        taskFilters.setOnCheckedChangeListener((group, checkedId) -> applyFilters());
        view.findViewById(R.id.addTaskButton).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CreateTaskActivity.class)));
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

        hasLoadedTasks = false;
        progressIndicator.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        taskRepository.listenToTasks(groupId, new TaskRepository.TasksListener() {
            @Override
            public void onTasks(List<Task> tasks) {
                if (!isAdded()) {
                    return;
                }
                hasLoadedTasks = true;
                progressIndicator.setVisibility(View.GONE);
                allTasks.clear();
                allTasks.addAll(tasks);
                applyFilters();
            }

            @Override
            public void onError(String friendlyMessage) {
                if (isAdded()) {
                    progressIndicator.setVisibility(View.GONE);
                    if (!hasLoadedTasks) {
                        showError(friendlyMessage);
                    }
                    Toast.makeText(requireContext(), friendlyMessage, Toast.LENGTH_LONG).show();
                }
            }
        });
    }

    @Override
    public void onStop() {
        taskRepository.removeTasksListener();
        super.onStop();
    }

    private void applyFilters() {
        if (taskAdapter == null) {
            return;
        }
        int checkedFilter = taskFilters.getCheckedChipId();
        List<Task> filtered = new ArrayList<>();
        FirebaseUser currentUser = authRepository.getCurrentUser();
        String currentUserId = currentUser == null ? null : currentUser.getUid();

        for (Task task : allTasks) {
            boolean matchesStatus = checkedFilter == R.id.filterAllTasks
                    || checkedFilter == R.id.filterMine
                    || (checkedFilter == R.id.filterTodo && Task.STATUS_TODO.equals(task.getStatus()))
                    || (checkedFilter == R.id.filterOpen
                    && Task.STATUS_TODO.equals(task.getStatus())
                    && (task.getAssignedTo() == null || task.getAssignedTo().trim().isEmpty()))
                    || (checkedFilter == R.id.filterInProgress
                    && Task.STATUS_IN_PROGRESS.equals(task.getStatus()))
                    || (checkedFilter == R.id.filterCompleted
                    && Task.STATUS_COMPLETED.equals(task.getStatus()));
            boolean matchesMine = checkedFilter != R.id.filterMine
                    || (currentUserId != null
                    && (currentUserId.equals(task.getClaimedBy())
                    || currentUserId.equals(task.getAssignedTo())));
            if (matchesStatus && matchesMine) {
                filtered.add(task);
            }
        }
        // Keep completion history reachable, but place it after tasks still in progress.
        Collections.sort(filtered, (first, second) -> Boolean.compare(
                Task.STATUS_COMPLETED.equals(first.getStatus()),
                Task.STATUS_COMPLETED.equals(second.getStatus())));
        taskAdapter.submitTasks(filtered);
        emptyState.setText(allTasks.isEmpty()
                ? R.string.no_tasks
                : R.string.no_tasks_match_filters);
        emptyState.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        if (!isAdded()) {
            return;
        }
        emptyState.setText(message);
        emptyState.setVisibility(View.VISIBLE);
        taskAdapter.submitTasks(new ArrayList<>());
    }

    private void openTask(Task task) {
        Intent intent = new Intent(requireContext(), TaskDetailsActivity.class);
        intent.putExtra(TaskDetailsActivity.EXTRA_TASK_ID, task.getId());
        startActivity(intent);
    }

    private void claimTask(Task task) {
        runTaskAction(task, true);
    }

    private void markTaskCompleted(Task task) {
        runTaskAction(task, false);
    }

    private void runTaskAction(Task task, boolean claim) {
        TaskRepository.Callback<Void> callback = new TaskRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        if (!isAdded()) {
                            return;
                        }
                        taskAdapter.setTaskPending(task.getId(), false);
                        Toast.makeText(requireContext(), claim ? R.string.task_claimed
                                        : R.string.task_completed,
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        if (!isAdded()) {
                            return;
                        }
                        taskAdapter.setTaskPending(task.getId(), false);
                        Toast.makeText(requireContext(), friendlyMessage,
                                Toast.LENGTH_LONG).show();
                    }
                };
        if (claim) {
            taskRepository.claimTask(groupId, task.getId(), callback);
        } else {
            taskRepository.completeTask(groupId, task.getId(), callback);
        }
    }
}
