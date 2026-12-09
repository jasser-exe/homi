package com.homi.app.adapters;

import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.Chip;
import com.google.android.material.checkbox.MaterialCheckBox;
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

    public interface OnTaskCompletionListener {
        void onMarkCompleted(Task task);
    }

    private final OnTaskClickListener clickListener;
    private final OnTaskCompletionListener completionListener;
    private final List<Task> tasks = new ArrayList<>();
    private final Set<String> pendingCompletions = new HashSet<>();

    public TaskAdapter(OnTaskClickListener clickListener,
                       OnTaskCompletionListener completionListener) {
        this.clickListener = clickListener;
        this.completionListener = completionListener;
    }

    public void submitTasks(List<Task> newTasks) {
        tasks.clear();
        tasks.addAll(newTasks);
        notifyDataSetChanged();
    }

    public void setTaskCompletionPending(String taskId, boolean pending) {
        if (taskId == null) {
            return;
        }
        if (pending) {
            pendingCompletions.add(taskId);
        } else {
            pendingCompletions.remove(taskId);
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
        holder.title.setText(task.getTitle());
        int titleFlags = holder.title.getPaintFlags();
        holder.title.setPaintFlags(completed
                ? titleFlags | Paint.STRIKE_THRU_TEXT_FLAG
                : titleFlags & ~Paint.STRIKE_THRU_TEXT_FLAG);
        holder.title.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                completed ? R.color.text_secondary : R.color.text_primary));
        holder.itemView.setAlpha(completed ? 0.65f : 1f);
        holder.completionCheckBox.setOnCheckedChangeListener(null);
        holder.completionCheckBox.setChecked(completed);
        holder.completionCheckBox.setEnabled(!completed
                && !pendingCompletions.contains(task.getId()));
        holder.completionCheckBox.setContentDescription(holder.itemView.getContext().getString(
                completed ? R.string.task_completed : R.string.task_complete_checkbox));
        holder.completionCheckBox.setOnClickListener(view -> {
            if (holder.completionCheckBox.isChecked() && !completed) {
                setTaskCompletionPending(task.getId(), true);
                completionListener.onMarkCompleted(task);
            } else {
                holder.completionCheckBox.setChecked(completed);
            }
        });
        holder.assignee.setText(holder.itemView.getContext().getString(
                R.string.task_assigned_to_value, task.getAssignedToName()));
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
        } else if (Task.STATUS_COMPLETED.equals(task.getStatus())) {
            holder.status.setText(R.string.status_completed);
        } else {
            holder.status.setText(R.string.status_todo);
        }
        holder.itemView.setOnClickListener(view -> clickListener.onTaskClick(task));
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final TextView assignee;
        private final TextView dueDate;
        private final View priorityIndicator;
        private final TextView priorityText;
        private final Chip status;
        private final MaterialCheckBox completionCheckBox;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.taskTitle);
            assignee = itemView.findViewById(R.id.taskAssignee);
            dueDate = itemView.findViewById(R.id.taskDueDate);
            priorityIndicator = itemView.findViewById(R.id.priorityIndicator);
            priorityText = itemView.findViewById(R.id.priorityText);
            status = itemView.findViewById(R.id.taskStatusChip);
            completionCheckBox = itemView.findViewById(R.id.taskCompletionCheckBox);
        }
    }
}
