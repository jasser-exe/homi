package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.homi.app.R;
import com.homi.app.data.models.Task;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class UpcomingTaskAdapter extends RecyclerView.Adapter<UpcomingTaskAdapter.TaskViewHolder> {
    private final List<Task> tasks = new ArrayList<>();
    private long startOfTodayMillis;

    public void submitTasks(List<Task> newTasks, long todayStart) {
        tasks.clear();
        tasks.addAll(newTasks);
        startOfTodayMillis = todayStart;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public TaskViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_home_task, parent, false);
        return new TaskViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull TaskViewHolder holder, int position) {
        Task task = tasks.get(position);
        boolean overdue = task.getDueDate() != null
                && task.getDueDate().toDate().getTime() < startOfTodayMillis;
        holder.title.setText(task.getTitle());
        holder.title.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                overdue ? R.color.error : R.color.text_primary));
        holder.overdueLabel.setVisibility(overdue ? View.VISIBLE : View.GONE);
        String person = personFor(task, holder.itemView);
        holder.person.setText(person);
        String dueDate = DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                .format(task.getDueDate().toDate());
        holder.dueDate.setText(holder.itemView.getContext().getString(
                R.string.home_task_due_date, dueDate));
        holder.dueDate.setTextColor(ContextCompat.getColor(holder.itemView.getContext(),
                overdue ? R.color.error : R.color.text_secondary));
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    private String personFor(Task task, View view) {
        if (task.getClaimedByName() != null && !task.getClaimedByName().trim().isEmpty()) {
            return view.getContext().getString(R.string.task_taken_by, task.getClaimedByName());
        }
        if (task.getAssignedToName() != null && !task.getAssignedToName().trim().isEmpty()) {
            return view.getContext().getString(R.string.task_for_member, task.getAssignedToName());
        }
        if (task.getAssignedTo() != null && !task.getAssignedTo().trim().isEmpty()) {
            return view.getContext().getString(R.string.task_for_member,
                    view.getContext().getString(R.string.task_unknown_member));
        }
        return view.getContext().getString(R.string.task_open_to_anyone);
    }

    static class TaskViewHolder extends RecyclerView.ViewHolder {
        private final TextView title;
        private final TextView person;
        private final TextView dueDate;
        private final TextView overdueLabel;

        TaskViewHolder(@NonNull View itemView) {
            super(itemView);
            title = itemView.findViewById(R.id.homeTaskTitle);
            person = itemView.findViewById(R.id.homeTaskPerson);
            dueDate = itemView.findViewById(R.id.homeTaskDueDate);
            overdueLabel = itemView.findViewById(R.id.homeTaskOverdueLabel);
        }
    }
}
