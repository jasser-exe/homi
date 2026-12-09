package com.homi.app.ui.tasks;

import android.content.DialogInterface;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseUser;
import com.homi.app.R;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.Task;
import com.homi.app.data.models.BudgetTransaction;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.BudgetCalculator;
import com.homi.app.data.repositories.BudgetRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.data.repositories.TaskRepository;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.math.BigDecimal;
import java.text.DateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class TaskDetailsActivity extends AppCompatActivity {
    public static final String EXTRA_TASK_ID = "com.homi.app.extra.TASK_ID";

    private final TaskRepository taskRepository = new TaskRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final BudgetRepository budgetRepository = new BudgetRepository();
    private final AuthRepository authRepository = new AuthRepository();
    private TextInputLayout titleLayout;
    private TextInputEditText titleInput;
    private TextInputEditText descriptionInput;
    private RadioGroup priorityGroup;
    private View editableSection;
    private View readOnlySection;
    private MaterialButton dateButton;
    private MaterialButton clearDateButton;
    private TextView selectedDateText;
    private TextView titleDisplay;
    private TextView descriptionDisplay;
    private TextView priorityDisplay;
    private TextView dueDateDisplay;
    private TextView statusText;
    private TextView createdByText;
    private TextView takenByText;
    private TextView inProgressText;
    private TextView completedInfoText;
    private TextView assignedToText;
    private TextView purchaseInfoText;
    private TextView purchasePermissionHint;
    private TextView createdAtText;
    private TextView updatedAtText;
    private MaterialButton claimButton;
    private MaterialButton completeButton;
    private MaterialButton releaseButton;
    private MaterialButton changeAssigneeButton;
    private MaterialButton saveButton;
    private ProgressBar progressIndicator;
    private Task task;
    private Timestamp dueDate;
    private String groupId;
    private String currentUserId;
    private boolean isAdmin;
    private boolean currentUserCanSpend;
    private boolean taskLoaded;
    private boolean memberLoaded;
    private final List<GroupMember> groupMembers = new java.util.ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_task_details);

        titleLayout = findViewById(R.id.titleLayout);
        titleInput = findViewById(R.id.titleInput);
        descriptionInput = findViewById(R.id.descriptionInput);
        priorityGroup = findViewById(R.id.priorityGroup);
        editableSection = findViewById(R.id.taskEditableSection);
        readOnlySection = findViewById(R.id.taskReadOnlySection);
        dateButton = findViewById(R.id.dateButton);
        clearDateButton = findViewById(R.id.clearDateButton);
        selectedDateText = findViewById(R.id.selectedDateText);
        titleDisplay = findViewById(R.id.taskTitleDisplay);
        descriptionDisplay = findViewById(R.id.taskDescriptionDisplay);
        priorityDisplay = findViewById(R.id.taskPriorityDisplay);
        dueDateDisplay = findViewById(R.id.taskDueDateDisplay);
        statusText = findViewById(R.id.statusText);
        createdByText = findViewById(R.id.createdByText);
        takenByText = findViewById(R.id.takenByText);
        inProgressText = findViewById(R.id.inProgressText);
        completedInfoText = findViewById(R.id.completedInfoText);
        assignedToText = findViewById(R.id.assignedToText);
        purchaseInfoText = findViewById(R.id.purchaseInfoText);
        purchasePermissionHint = findViewById(R.id.purchasePermissionHint);
        createdAtText = findViewById(R.id.createdAtText);
        updatedAtText = findViewById(R.id.updatedAtText);
        claimButton = findViewById(R.id.claimTaskButton);
        completeButton = findViewById(R.id.completeTaskButton);
        releaseButton = findViewById(R.id.releaseTaskButton);
        changeAssigneeButton = findViewById(R.id.changeAssigneeButton);
        saveButton = findViewById(R.id.saveTaskButton);
        progressIndicator = findViewById(R.id.progressIndicator);

        dateButton.setOnClickListener(view -> showDatePicker());
        clearDateButton.setOnClickListener(view -> clearDueDate());
        saveButton.setOnClickListener(view -> saveChanges());
        claimButton.setOnClickListener(view -> claimTask());
        completeButton.setOnClickListener(view -> completeTask());
        releaseButton.setOnClickListener(view -> releaseTask());
        changeAssigneeButton.setOnClickListener(view -> showAssigneePicker());

        groupId = new SessionManager(this).getActiveGroupId();
        String taskId = getIntent().getStringExtra(EXTRA_TASK_ID);
        FirebaseUser currentUser = authRepository.getCurrentUser();
        currentUserId = currentUser == null ? null : currentUser.getUid();
        if (groupId == null || groupId.trim().isEmpty()
                || taskId == null || taskId.trim().isEmpty() || currentUserId == null) {
            Toast.makeText(this, R.string.error_task_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setLoading(true);
        loadMember(taskId);
        loadTask(taskId);
    }

    private void loadMember(String taskId) {
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                groupMembers.clear();
                groupMembers.addAll(members);
                for (GroupMember member : members) {
                    if (currentUserId.equals(member.getUid())) {
                        isAdmin = Group.ROLE_ADMIN.equals(member.getRole());
                        currentUserCanSpend = isAdmin || member.isCanSpend();
                        memberLoaded = true;
                        showTaskWhenReady();
                        return;
                    }
                }
                failToLoad(getString(R.string.error_group_unavailable));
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
        if (!taskLoaded || !memberLoaded || isFinishing() || isDestroyed()) {
            return;
        }
        titleInput.setText(task.getTitle());
        descriptionInput.setText(task.getDescription());
        titleDisplay.setText(task.getTitle());
        descriptionDisplay.setText(task.getDescription() == null
                || task.getDescription().trim().isEmpty()
                ? getString(R.string.task_no_description) : task.getDescription());
        priorityDisplay.setText(getString(R.string.task_priority_value,
                priorityLabel(task.getPriority())));
        if (Task.PRIORITY_LOW.equals(task.getPriority())) {
            priorityGroup.check(R.id.priorityLow);
        } else if (Task.PRIORITY_HIGH.equals(task.getPriority())) {
            priorityGroup.check(R.id.priorityHigh);
        } else {
            priorityGroup.check(R.id.priorityMedium);
        }

        dueDate = task.getDueDate();
        updateDateLabel();
        dueDateDisplay.setText(getString(R.string.task_due_date_value,
                task.getDueDate() == null ? getString(R.string.no_due_date)
                        : DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                        .format(task.getDueDate().toDate())));
        statusText.setText(statusLabel(task.getStatus()));
        boolean directed = !isBlank(task.getAssignedTo());
        assignedToText.setText(directed
                ? getString(R.string.task_for_member,
                displayName(task.getAssignedToName(), task.getAssignedTo()))
                : getString(R.string.task_open_to_anyone));
        purchaseInfoText.setVisibility(task.isPurchase() ? View.VISIBLE : View.GONE);
        if (task.isPurchase()) {
            purchaseInfoText.setText(task.getEstimatedAmountInMillimes() == null
                    ? getString(R.string.task_purchase_details)
                    : getString(R.string.task_purchase_estimate_display,
                    CurrencyUtils.formatMillimes(task.getEstimatedAmountInMillimes())));
        }
        createdByText.setText(getString(R.string.task_created_by,
                displayName(task.getCreatedByName(), task.getCreatedBy())));
        takenByText.setVisibility(isBlank(task.getClaimedByName()) ? View.GONE : View.VISIBLE);
        if (takenByText.getVisibility() == View.VISIBLE) {
            takenByText.setText(getString(R.string.task_taken_by,
                    displayName(task.getClaimedByName(), task.getClaimedBy())));
        }
        createdAtText.setText(getString(R.string.task_created_at, formatDateTime(task.getCreatedAt())));
        updatedAtText.setText(getString(R.string.task_updated_at, formatDateTime(task.getUpdatedAt())));

        boolean completed = Task.STATUS_COMPLETED.equals(task.getStatus());
        boolean claimedByMe = currentUserId.equals(task.getClaimedBy());
        boolean inProgress = Task.STATUS_IN_PROGRESS.equals(task.getStatus());
        boolean canEdit = !completed && (isAdmin || currentUserId.equals(task.getCreatedBy()));
        editableSection.setVisibility(canEdit ? View.VISIBLE : View.GONE);
        readOnlySection.setVisibility(canEdit ? View.GONE : View.VISIBLE);

        boolean todo = Task.STATUS_TODO.equals(task.getStatus());
        boolean canStart = todo && (!directed || currentUserId.equals(task.getAssignedTo()));
        claimButton.setVisibility(canStart ? View.VISIBLE : View.GONE);
        claimButton.setText(directed ? R.string.task_start : R.string.task_claim);
        completeButton.setVisibility(inProgress && claimedByMe ? View.VISIBLE : View.GONE);
        purchasePermissionHint.setVisibility(inProgress && claimedByMe && task.isPurchase()
                && !currentUserCanSpend ? View.VISIBLE : View.GONE);
        releaseButton.setVisibility(inProgress && (claimedByMe || isAdmin)
                ? View.VISIBLE : View.GONE);
        boolean waitingForAssignee = todo && directed && !currentUserId.equals(task.getAssignedTo());
        inProgressText.setVisibility((inProgress && !claimedByMe) || waitingForAssignee
                ? View.VISIBLE : View.GONE);
        if (inProgressText.getVisibility() == View.VISIBLE) {
            inProgressText.setText(waitingForAssignee
                    ? getString(R.string.task_waiting_for,
                    displayName(task.getAssignedToName(), task.getAssignedTo()))
                    : getString(R.string.task_in_progress_by,
                    displayName(task.getClaimedByName(), task.getClaimedBy())));
        }
        changeAssigneeButton.setVisibility(todo && canEdit ? View.VISIBLE : View.GONE);
        completedInfoText.setVisibility(completed ? View.VISIBLE : View.GONE);
        if (completed) {
            completedInfoText.setText(getString(R.string.task_completed_by_on,
                    displayName(task.getCompletedByName(), task.getCompletedBy()),
                    formatDateTime(task.getCompletedAt())));
        }
        setLoading(false);
    }

    private void saveChanges() {
        titleLayout.setError(null);
        String title = textOf(titleInput).trim();
        if (title.isEmpty()) {
            titleLayout.setError(getString(R.string.error_task_title_required));
            return;
        }
        if (title.length() > 120) {
            titleLayout.setError(getString(R.string.error_task_title_too_long));
            return;
        }
        task.setTitle(title);
        task.setDescription(textOf(descriptionInput).trim());
        task.setPriority(priorityForSelection());
        task.setDueDate(dueDate);

        setLoading(true);
        taskRepository.updateTaskDetails(groupId, task, new TaskRepository.Callback<Task>() {
            @Override
            public void onSuccess(Task updatedTask) {
                Toast.makeText(TaskDetailsActivity.this, R.string.task_updated,
                        Toast.LENGTH_SHORT).show();
                refreshTask();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(TaskDetailsActivity.this, friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void claimTask() {
        runStatusAction(R.string.task_claimed,
                callback -> taskRepository.claimTask(groupId, task.getId(), callback));
    }

    private void completeTask() {
        if (task.isPurchase() && currentUserCanSpend) {
            loadBudgetForPayment();
            return;
        }
        completeWithoutBudget();
    }

    private void completeWithoutBudget() {
        runStatusAction(R.string.task_completed,
                callback -> taskRepository.completeTask(groupId, task.getId(), callback));
    }

    private void loadBudgetForPayment() {
        setLoading(true);
        budgetRepository.getSummary(groupId,
                new BudgetRepository.Callback<BudgetCalculator.Summary>() {
                    @Override
                    public void onSuccess(BudgetCalculator.Summary summary) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setLoading(false);
                        showBudgetPaymentDialog(summary);
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        setLoading(false);
                        Toast.makeText(TaskDetailsActivity.this, friendlyMessage,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void showBudgetPaymentDialog(BudgetCalculator.Summary summary) {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        content.setPadding(padding, padding, padding, 0);

        TextView availableText = new TextView(this);
        availableText.setGravity(Gravity.START);
        availableText.setText(getString(R.string.task_available_budget,
                CurrencyUtils.formatMillimes(summary.getRemainingBalance())));
        content.addView(availableText);

        TextInputLayout amountLayout = new TextInputLayout(this);
        amountLayout.setHint(getString(R.string.task_pay_from_budget_amount));
        amountLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText amountInput = new TextInputEditText(this);
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (task.getEstimatedAmountInMillimes() != null) {
            amountInput.setText(BigDecimal.valueOf(
                    task.getEstimatedAmountInMillimes(), 3).toPlainString());
        }
        amountLayout.addView(amountInput);
        LinearLayout.LayoutParams amountParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        amountParams.topMargin = padding;
        content.addView(amountLayout, amountParams);

        Spinner categorySpinner = new Spinner(this);
        ArrayAdapter<CharSequence> categoryAdapter = ArrayAdapter.createFromResource(this,
                R.array.budget_category_labels, android.R.layout.simple_spinner_item);
        categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(categoryAdapter);
        content.addView(categorySpinner);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.task_pay_from_budget_title)
                .setView(content)
                .setNegativeButton(R.string.task_done_without_budget, null)
                .setPositiveButton(R.string.task_pay_from_budget, null)
                .show();

        dialog.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(view -> {
            dialog.dismiss();
            completeWithoutBudget();
        });
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(view -> {
            amountLayout.setError(null);
            long amount;
            try {
                amount = CurrencyUtils.parseToMillimes(textOf(amountInput));
            } catch (IllegalArgumentException exception) {
                amountLayout.setError(getString(R.string.task_purchase_estimate_error));
                return;
            }
            String category = categoryForPosition(categorySpinner.getSelectedItemPosition());
            Button payButton = dialog.getButton(DialogInterface.BUTTON_POSITIVE);
            Button doneButton = dialog.getButton(DialogInterface.BUTTON_NEGATIVE);
            payButton.setEnabled(false);
            doneButton.setEnabled(false);
            amountInput.setEnabled(false);
            categorySpinner.setEnabled(false);
            setLoading(true);
            taskRepository.completePurchaseFromBudget(groupId, task.getId(), amount, category,
                    new TaskRepository.Callback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            dialog.dismiss();
                            Toast.makeText(TaskDetailsActivity.this, R.string.task_completed,
                                    Toast.LENGTH_SHORT).show();
                            refreshTask();
                        }

                        @Override
                        public void onError(String friendlyMessage) {
                            setLoading(false);
                            payButton.setEnabled(true);
                            doneButton.setEnabled(true);
                            amountInput.setEnabled(true);
                            categorySpinner.setEnabled(true);
                            Toast.makeText(TaskDetailsActivity.this, friendlyMessage,
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        });
    }

    private String categoryForPosition(int position) {
        switch (position) {
            case 1:
                return BudgetTransaction.CATEGORY_BILLS;
            case 2:
                return BudgetTransaction.CATEGORY_TRANSPORT;
            case 3:
                return BudgetTransaction.CATEGORY_RENT;
            case 4:
                return BudgetTransaction.CATEGORY_HOUSEHOLD;
            case 5:
                return BudgetTransaction.CATEGORY_ENTERTAINMENT;
            case 6:
                return BudgetTransaction.CATEGORY_OTHER;
            default:
                return BudgetTransaction.CATEGORY_GROCERIES;
        }
    }

    private void releaseTask() {
        runStatusAction(R.string.task_released,
                callback -> taskRepository.releaseTask(groupId, task.getId(), callback));
    }

    private void showAssigneePicker() {
        List<String> options = new java.util.ArrayList<>();
        options.add(getString(R.string.task_assign_anyone));
        int selected = 0;
        for (int index = 0; index < groupMembers.size(); index++) {
            GroupMember member = groupMembers.get(index);
            options.add(member.getDisplayName());
            if (member.getUid().equals(task.getAssignedTo())) {
                selected = index + 1;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.task_change_assignee)
                .setSingleChoiceItems(options.toArray(new String[0]), selected, (dialog, which) -> {
                    dialog.dismiss();
                    String uid = null;
                    String name = null;
                    if (which > 0) {
                        GroupMember member = groupMembers.get(which - 1);
                        uid = member.getUid();
                        name = member.getDisplayName();
                    }
                    reassignTask(uid, name);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void reassignTask(String uid, String name) {
        setLoading(true);
        taskRepository.reassignTask(groupId, task.getId(), uid, name,
                new TaskRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        Toast.makeText(TaskDetailsActivity.this, R.string.task_assignee_changed,
                                Toast.LENGTH_SHORT).show();
                        refreshTask();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        setLoading(false);
                        Toast.makeText(TaskDetailsActivity.this, friendlyMessage,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void runStatusAction(int successMessage, TaskAction action) {
        setLoading(true);
        action.run(new TaskRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                Toast.makeText(TaskDetailsActivity.this, successMessage, Toast.LENGTH_SHORT).show();
                refreshTask();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(TaskDetailsActivity.this, friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void refreshTask() {
        taskLoaded = false;
        loadTask(task.getId());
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

    private String statusLabel(String status) {
        if (Task.STATUS_IN_PROGRESS.equals(status)) {
            return getString(R.string.status_in_progress);
        }
        if (Task.STATUS_COMPLETED.equals(status)) {
            return getString(R.string.status_completed);
        }
        return getString(R.string.status_todo);
    }

    private String priorityLabel(String priority) {
        if (Task.PRIORITY_LOW.equals(priority)) {
            return getString(R.string.priority_low);
        }
        if (Task.PRIORITY_HIGH.equals(priority)) {
            return getString(R.string.priority_high);
        }
        return getString(R.string.priority_medium);
    }

    private String displayName(String name, String uid) {
        return isBlank(name) ? (isBlank(uid) ? getString(R.string.task_unknown_member) : uid) : name;
    }

    private String formatDateTime(Timestamp timestamp) {
        return timestamp == null
                ? getString(R.string.date_pending)
                : DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT,
                        Locale.getDefault()).format(timestamp.toDate());
    }

    private void failToLoad(String friendlyMessage) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        Toast.makeText(this, friendlyMessage, Toast.LENGTH_LONG).show();
        finish();
    }

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!loading);
        claimButton.setEnabled(!loading);
        completeButton.setEnabled(!loading);
        releaseButton.setEnabled(!loading);
        changeAssigneeButton.setEnabled(!loading);
        dateButton.setEnabled(!loading);
        clearDateButton.setEnabled(!loading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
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

    private interface TaskAction {
        void run(TaskRepository.Callback<Void> callback);
    }
}
