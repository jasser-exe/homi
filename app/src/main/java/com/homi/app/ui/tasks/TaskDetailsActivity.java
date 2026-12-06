package com.homi.app.ui.tasks;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.homi.app.R;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.Task;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.data.repositories.TaskRepository;
import com.homi.app.utils.SessionManager;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class TaskDetailsActivity extends AppCompatActivity {
    public static final String EXTRA_TASK_ID = "com.homi.app.extra.TASK_ID";

    private final TaskRepository taskRepository = new TaskRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final List<GroupMember> members = new ArrayList<>();
    private TextInputLayout titleLayout;
    private TextInputLayout assigneeLayout;
    private TextInputEditText titleInput;
    private TextInputEditText descriptionInput;
    private Spinner assigneeSpinner;
    private Spinner statusSpinner;
    private android.widget.RadioGroup priorityGroup;
    private MaterialButton dateButton;
    private TextView selectedDateText;
    private TextView createdByText;
    private TextView createdAtText;
    private TextView updatedAtText;
    private MaterialButton saveButton;
    private MaterialButton deleteButton;
    private ProgressBar progressIndicator;
    private Task task;
    private Timestamp dueDate;
    private String groupId;
    private boolean taskLoaded;
    private boolean membersLoaded;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_task_details);

        titleLayout = findViewById(R.id.titleLayout);
        assigneeLayout = findViewById(R.id.assigneeLayout);
        titleInput = findViewById(R.id.titleInput);
        descriptionInput = findViewById(R.id.descriptionInput);
        assigneeSpinner = findViewById(R.id.assigneeSpinner);
        statusSpinner = findViewById(R.id.statusSpinner);
        priorityGroup = findViewById(R.id.priorityGroup);
        dateButton = findViewById(R.id.dateButton);
        selectedDateText = findViewById(R.id.selectedDateText);
        createdByText = findViewById(R.id.createdByText);
        createdAtText = findViewById(R.id.createdAtText);
        updatedAtText = findViewById(R.id.updatedAtText);
        saveButton = findViewById(R.id.saveTaskButton);
        deleteButton = findViewById(R.id.deleteTaskButton);
        deleteButton.setVisibility(View.GONE);
        progressIndicator = findViewById(R.id.progressIndicator);

        dateButton.setOnClickListener(view -> showDatePicker());
        findViewById(R.id.clearDateButton).setOnClickListener(view -> clearDueDate());
        saveButton.setOnClickListener(view -> saveChanges());
        deleteButton.setOnClickListener(view -> confirmDelete());

        groupId = new SessionManager(this).getActiveGroupId();
        String taskId = getIntent().getStringExtra(EXTRA_TASK_ID);
        if (groupId == null || groupId.trim().isEmpty() || taskId == null || taskId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_task_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setLoading(true);
        loadMembers();
        loadTask(taskId);
    }

    private void loadMembers() {
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> result) {
                members.clear();
                members.addAll(result);
                List<String> names = new ArrayList<>();
                names.add(getString(R.string.select_assignee));
                for (GroupMember member : members) {
                    names.add(member.getDisplayName());
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(TaskDetailsActivity.this,
                        android.R.layout.simple_spinner_item, names);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                assigneeSpinner.setAdapter(adapter);
                membersLoaded = true;
                showTaskWhenReady();
            }

            @Override
            public void onError(String friendlyMessage) {
                failToLoad(friendlyMessage);
            }
        });
    }

    private void loadTask(String taskId) {
        taskRepository.getTask(groupId, taskId, new TaskRepository.Callback<Task>() {
            @Override
            public void onSuccess(Task result) {
                task = result;
                taskLoaded = true;
                showTaskWhenReady();
            }

            @Override
            public void onError(String friendlyMessage) {
                failToLoad(friendlyMessage);
            }
        });
    }

    private void showTaskWhenReady() {
        if (!taskLoaded || !membersLoaded || isFinishing()) {
            return;
        }
        titleInput.setText(task.getTitle());
        descriptionInput.setText(task.getDescription());
        for (int i = 0; i < members.size(); i++) {
            if (task.getAssignedTo() != null
                    && task.getAssignedTo().equals(members.get(i).getUid())) {
                assigneeSpinner.setSelection(i + 1);
                break;
            }
        }
        assigneeLayout.setError(null);
        if (Task.PRIORITY_LOW.equals(task.getPriority())) {
            priorityGroup.check(R.id.priorityLow);
        } else if (Task.PRIORITY_HIGH.equals(task.getPriority())) {
            priorityGroup.check(R.id.priorityHigh);
        } else {
            priorityGroup.check(R.id.priorityMedium);
        }
        statusSpinner.setSelection(statusPosition(task.getStatus()));
        dueDate = task.getDueDate();
        updateDateLabel();
        createdByText.setText(getString(R.string.task_created_by, task.getCreatedBy()));
        createdAtText.setText(getString(R.string.task_created_at, formatDateTime(task.getCreatedAt())));
        updatedAtText.setText(getString(R.string.task_updated_at, formatDateTime(task.getUpdatedAt())));
        updateDeletePermission();
        setLoading(false);
    }

    private void updateDeletePermission() {
        com.google.firebase.auth.FirebaseUser currentUser = new AuthRepository().getCurrentUser();
        if (currentUser == null) {
            return;
        }
        boolean canDelete = currentUser.getUid().equals(task.getCreatedBy());
        if (!canDelete) {
            for (GroupMember member : members) {
                if (currentUser.getUid().equals(member.getUid())
                        && Group.ROLE_ADMIN.equals(member.getRole())) {
                    canDelete = true;
                    break;
                }
            }
        }
        deleteButton.setVisibility(canDelete ? View.VISIBLE : View.GONE);
    }

    private void saveChanges() {
        titleLayout.setError(null);
        assigneeLayout.setError(null);
        String title = textOf(titleInput).trim();
        if (title.isEmpty()) {
            titleLayout.setError(getString(R.string.error_task_title_required));
            return;
        }
        if (title.length() > 120) {
            titleLayout.setError(getString(R.string.error_task_title_too_long));
            return;
        }
        int memberPosition = assigneeSpinner.getSelectedItemPosition();
        if (memberPosition <= 0 || memberPosition > members.size()) {
            assigneeLayout.setError(getString(R.string.error_assignee_required));
            return;
        }

        GroupMember assignee = members.get(memberPosition - 1);
        task.setTitle(title);
        task.setDescription(textOf(descriptionInput).trim());
        task.setAssignedTo(assignee.getUid());
        task.setAssignedToName(assignee.getDisplayName());
        task.setPriority(priorityForSelection());
        task.setStatus(statusForPosition(statusSpinner.getSelectedItemPosition()));
        task.setDueDate(dueDate);

        setLoading(true);
        taskRepository.updateTask(groupId, task, new TaskRepository.Callback<Task>() {
            @Override
            public void onSuccess(Task updatedTask) {
                Toast.makeText(TaskDetailsActivity.this,
                        R.string.task_updated, Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(TaskDetailsActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_task_title)
                .setMessage(R.string.delete_task_confirmation)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.delete, (dialog, which) -> deleteTask())
                .show();
    }

    private void deleteTask() {
        setLoading(true);
        taskRepository.deleteTask(groupId, task.getId(), new TaskRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                Toast.makeText(TaskDetailsActivity.this,
                        R.string.task_deleted, Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(TaskDetailsActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showDatePicker() {
        Calendar initial = Calendar.getInstance();
        if (dueDate != null) {
            initial.setTime(dueDate.toDate());
        }
        new DatePickerDialog(this, (picker, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day, 0, 0, 0);
            selected.set(Calendar.MILLISECOND, 0);
            dueDate = new Timestamp(selected.getTime());
            updateDateLabel();
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void clearDueDate() {
        dueDate = null;
        updateDateLabel();
    }

    private void updateDateLabel() {
        if (dueDate == null) {
            selectedDateText.setText(R.string.no_due_date_selected);
            selectedDateText.setVisibility(View.GONE);
        } else {
            selectedDateText.setText(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                    .format(dueDate.toDate()));
            selectedDateText.setVisibility(View.VISIBLE);
        }
    }

    private String priorityForSelection() {
        int checkedId = priorityGroup.getCheckedRadioButtonId();
        if (checkedId == R.id.priorityLow) {
            return Task.PRIORITY_LOW;
        }
        if (checkedId == R.id.priorityHigh) {
            return Task.PRIORITY_HIGH;
        }
        return Task.PRIORITY_MEDIUM;
    }

    private String statusForPosition(int position) {
        if (position == 1) {
            return Task.STATUS_IN_PROGRESS;
        }
        if (position == 2) {
            return Task.STATUS_COMPLETED;
        }
        return Task.STATUS_TODO;
    }

    private int statusPosition(String status) {
        if (Task.STATUS_IN_PROGRESS.equals(status)) {
            return 1;
        }
        if (Task.STATUS_COMPLETED.equals(status)) {
            return 2;
        }
        return 0;
    }

    private String formatDateTime(Timestamp timestamp) {
        return timestamp == null
                ? getString(R.string.date_pending)
                : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                        Locale.getDefault()).format(timestamp.toDate());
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
        saveButton.setEnabled(!loading);
        deleteButton.setEnabled(!loading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
