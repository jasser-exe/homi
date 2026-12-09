package com.homi.app.adapters;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.chip.Chip;
import com.homi.app.R;
import com.homi.app.data.models.Task;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.TaskViewHolder> {
    public interface OnTaskClickListener {
        void onTaskClick(Task task);
    }

    public interface OnTaskActionListener {
        void onTaskAction(Task task);
    }

    private final OnTaskClickListener clickListener;
    private final OnTaskActionListener claimListener;
    private final OnTaskActionListener completeListener;
    private final String currentUserId;
    private final List<Task> tasks = new ArrayList<>();
    private final Set<String> pendingActions = new HashSet<>();

    public TaskAdapter(OnTaskClickListener clickListener, OnTaskActionListener claimListener,
                       OnTaskActionListener completeListener, String currentUserId) {
        this.clickListener = clickListener;
        this.claimListener = claimListener;
        this.completeListener = completeListener;
        this.currentUserId = currentUserId;
    }

    public void submitTasks(List<Task> newTasks) {
        tasks.clear();
        tasks.addAll(newTasks);
        notifyDataSetChanged();
    }

    public void setTaskPending(String taskId, boolean pending) {
        if (taskId == null) {
            return;
        }
        if (pending) {
            pendingActions.add(taskId);
        } else {
            pendingActions.remove(taskId);
        }
        for (int position = 0; position < tasks.size(); position++) {
            if (taskId.equals(tasks.get(position).getId())) {
                notifyItemChanged(position);
                return;
            }
        }
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_task, parent, false);
        return new TaskViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        Task task = tasks.get(position);
        boolean completed = Task.STATUS_COMPLETED.equals(task.getStatus());
        boolean todo = Task.STATUS_TODO.equals(task.getStatus());
        boolean mine = currentUserId != null && currentUserId.equals(task.getClaimedBy());
        boolean assignedToMe = currentUserId != null && currentUserId.equals(task.getAssignedTo());
        boolean isDirected = task.getAssignedTo() != null && !task.getAssignedTo().trim().isEmpty();
        boolean pending = pendingActions.contains(task.getId());

        holder.title.setText(task.getTitle());
        int titleFlags = holder.title.getPaintFlags();
        holder.title.setPaintFlags(completed
                ? titleFlags | Paint.STRIKE_THRU_TEXT_FLAG
                : titleFlags & ~Paint.STRIKE_THRU_TEXT_FLAG);
        holder.title.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                completed ? R.color.text_secondary : R.color.text_primary));
        holder.itemView.setAlpha(completed ? 0.65f : 1f);

        if (!isDirected) {
            holder.assignedTo.setText(R.string.task_open);
            holder.assignedTo.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                    R.color.text_secondary));
        } else if (assignedToMe) {
            holder.assignedTo.setText(R.string.task_for_you);
            holder.assignedTo.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                    R.color.primary));
        } else {
            String assigneeName = task.getAssignedToName();
            if (assigneeName == null || assigneeName.trim().isEmpty()) {
                assigneeName = holder.itemView.getContext().getString(R.string.task_unknown_member);
            }
            holder.assignedTo.setText(holder.itemView.getContext().getString(
                    R.string.task_for_member, assigneeName));
            holder.assignedTo.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                    R.color.text_secondary));
        }

        holder.takenBy.setVisibility(task.getClaimedByName() == null
                || task.getClaimedByName().trim().isEmpty() ? View.GONE : View.VISIBLE);
        if (holder.takenBy.getVisibility() == View.VISIBLE) {
            holder.takenBy.setText(holder.itemView.getContext().getString(
                    R.string.task_taken_by, task.getClaimedByName()));
        }
        if (task.getDueDate() == null) {
            holder.dueDate.setText(R.string.no_due_date);
        } else {
            holder.dueDate.setText(DateFormat.getDateInstance(DateFormat.MEDIUM,
                    Locale.getDefault()).format(task.getDueDate().toDate()));
        }

        if (Task.PRIORITY_HIGH.equals(task.getPriority())) {
            holder.priorityIndicator.setBackgroundResource(R.drawable.bg_priority_high);
            holder.priorityText.setText(R.string.priority_high);
        } else if (Task.PRIORITY_LOW.equals(task.getPriority())) {
            holder.priorityIndicator.setBackgroundResource(R.drawable.bg_priority_low);
            holder.priorityText.setText(R.string.priority_low);
        } else {
            holder.priorityIndicator.setBackgroundResource(R.drawable.bg_priority_medium);
            holder.priorityText.setText(R.string.priority_medium);
        }

        if (Task.STATUS_IN_PROGRESS.equals(task.getStatus())) {
            holder.status.setText(R.string.status_in_progress);
        } else if (completed) {
            holder.status.setText(R.string.status_completed);
        } else {
            holder.status.setText(R.string.status_todo);
        }

        boolean canStart = todo && (!isDirected || assignedToMe);
        holder.claimButton.setVisibility(canStart ? View.VISIBLE : View.GONE);
        holder.claimButton.setText(isDirected ? R.string.task_start : R.string.task_claim);
        holder.claimButton.setEnabled(!pending);
        holder.claimButton.setOnClickListener(view -> {
            if (!pendingActions.contains(task.getId())) {
                setTaskPending(task.getId(), true);
                claimListener.onTaskAction(task);
            }
        });

        holder.completeCheckBox.setVisibility(
                Task.STATUS_IN_PROGRESS.equals(task.getStatus()) && mine
                        ? View.VISIBLE : View.GONE);
        holder.completeCheckBox.setOnCheckedChangeListener(null);
        holder.completeCheckBox.setChecked(false);
        holder.completeCheckBox.setEnabled(!pending);
        holder.completeCheckBox.setOnClickListener(view -> {
            if (holder.completeCheckBox.isChecked() && !pendingActions.contains(task.getId())) {
                setTaskPending(task.getId(), true);
                completeListener.onTaskAction(task);
            } else {
                holder.completeCheckBox.setChecked(false);
            }
        });

        holder.itemView.setOnClickListener(view -> clickListener.onTaskClick(task));
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final TextView takenBy;
        private final TextView assignedTo;
        private final TextView dueDate;
        private final View priorityIndicator;
        private final TextView priorityText;
        private final Chip status;
        private final MaterialButton claimButton;
        private final MaterialCheckBox completeCheckBox;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.taskTitle);
            takenBy = itemView.findViewById(R.id.taskTakenBy);
            assignedTo = itemView.findViewById(R.id.taskAssignedTo);
            dueDate = itemView.findViewById(R.id.taskDueDate);
            priorityIndicator = itemView.findViewById(R.id.priorityIndicator);
            priorityText = itemView.findViewById(R.id.priorityText);
            status = itemView.findViewById(R.id.taskStatusChip);
            claimButton = itemView.findViewById(R.id.claimTaskButton);
            completeCheckBox = itemView.findViewById(R.id.taskCompletionCheckBox);
        }
    }
}
