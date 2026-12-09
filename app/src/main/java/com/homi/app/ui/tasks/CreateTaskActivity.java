package com.homi.app.ui.tasks;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.Timestamp;
import com.homi.app.R;
import com.homi.app.data.models.Task;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.data.repositories.TaskRepository;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.Calendar;
import java.util.ArrayList;
import java.util.List;

public class CreateTaskActivity extends AppCompatActivity {
    private final TaskRepository taskRepository = new TaskRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final List<GroupMember> members = new ArrayList<>();
    private TextInputLayout titleLayout;
    private TextInputEditText titleInput;
    private TextInputEditText descriptionInput;
    private TextInputLayout purchaseEstimateLayout;
    private TextInputEditText purchaseEstimateInput;
    private SwitchMaterial purchaseTaskSwitch;
    private android.widget.RadioGroup priorityGroup;
    private MaterialButton dateButton;
    private TextView selectedDateText;
    private MaterialButton saveButton;
    private ProgressBar progressIndicator;
    private Spinner assigneeSpinner;
    private Timestamp dueDate;
    private String groupId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_task);

        titleLayout = findViewById(R.id.titleLayout);
        titleInput = findViewById(R.id.titleInput);
        descriptionInput = findViewById(R.id.descriptionInput);
        purchaseEstimateLayout = findViewById(R.id.purchaseEstimateLayout);
        purchaseEstimateInput = findViewById(R.id.purchaseEstimateInput);
        purchaseTaskSwitch = findViewById(R.id.purchaseTaskSwitch);
        priorityGroup = findViewById(R.id.priorityGroup);
        dateButton = findViewById(R.id.dateButton);
        selectedDateText = findViewById(R.id.selectedDateText);
        saveButton = findViewById(R.id.saveTaskButton);
        progressIndicator = findViewById(R.id.progressIndicator);
        assigneeSpinner = findViewById(R.id.assigneeSpinner);

        dateButton.setOnClickListener(view -> showDatePicker());
        purchaseTaskSwitch.setOnCheckedChangeListener((button, checked) -> {
            purchaseEstimateLayout.setVisibility(checked ? View.VISIBLE : View.GONE);
            purchaseEstimateLayout.setError(null);
        });
        findViewById(R.id.clearDateButton).setOnClickListener(view -> clearDueDate());
        saveButton.setOnClickListener(view -> saveTask());

        groupId = new SessionManager(this).getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_group_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        loadMembers();
    }

    private void loadMembers() {
        setLoading(true);
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> groupMembers) {
                members.clear();
                members.addAll(groupMembers);
                List<String> names = new ArrayList<>();
                names.add(getString(R.string.task_assign_anyone));
                for (GroupMember member : members) {
                    names.add(member.getDisplayName());
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(CreateTaskActivity.this,
                        android.R.layout.simple_spinner_item, names);
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
                assigneeSpinner.setAdapter(adapter);
                setLoading(false);
            }

            @Override
            public void onError(String friendlyMessage) {
                Toast.makeText(CreateTaskActivity.this, friendlyMessage, Toast.LENGTH_LONG).show();
                finish();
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
            selectedDateText.setText(android.text.format.DateFormat.getDateFormat(this)
                    .format(dueDate.toDate()));
            selectedDateText.setVisibility(View.VISIBLE);
        }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH),
                initial.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void clearDueDate() {
        dueDate = null;
        selectedDateText.setText(R.string.no_due_date_selected);
        selectedDateText.setVisibility(View.GONE);
    }

    private void saveTask() {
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
        Task task = new Task();
        task.setTitle(title);
        task.setDescription(textOf(descriptionInput).trim());
        task.setPriority(priorityForSelection());
        task.setDueDate(dueDate);
        task.setPurchase(purchaseTaskSwitch.isChecked());
        String estimatedAmount = textOf(purchaseEstimateInput).trim();
        if (purchaseTaskSwitch.isChecked() && !estimatedAmount.isEmpty()) {
            try {
                long estimateInMillimes = CurrencyUtils.parseToMillimes(estimatedAmount);
                task.setEstimatedAmountInMillimes(estimateInMillimes);
            } catch (IllegalArgumentException exception) {
                purchaseEstimateLayout.setError(getString(R.string.task_purchase_estimate_error));
                return;
            }
        } else {
            task.setEstimatedAmountInMillimes(null);
        }
        int selectedAssignee = assigneeSpinner.getSelectedItemPosition();
        if (selectedAssignee > 0) {
            GroupMember member = members.get(selectedAssignee - 1);
            task.setAssignedTo(member.getUid());
            task.setAssignedToName(member.getDisplayName());
        } else {
            task.setAssignedTo(null);
            task.setAssignedToName(null);
        }
        setLoading(true);
        taskRepository.createTask(groupId, task, new TaskRepository.Callback<Task>() {
            @Override
            public void onSuccess(Task createdTask) {
                setLoading(false);
                Toast.makeText(CreateTaskActivity.this,
                        R.string.task_created, Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(CreateTaskActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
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

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!loading && assigneeSpinner.getAdapter() != null);
        assigneeSpinner.setEnabled(!loading);
        purchaseTaskSwitch.setEnabled(!loading);
        purchaseEstimateInput.setEnabled(!loading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
