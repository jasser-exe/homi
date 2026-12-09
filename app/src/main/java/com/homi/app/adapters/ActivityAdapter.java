package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.homi.app.R;
import com.homi.app.data.models.ActivityEntry;
import com.homi.app.utils.DateUtils;

import java.util.ArrayList;
import java.util.List;

public class ActivityAdapter extends RecyclerView.Adapter<ActivityAdapter.ActivityViewHolder> {
    private final List<ActivityEntry> entries = new ArrayList<>();

    public void submitEntries(List<ActivityEntry> newEntries) {
        entries.clear();
        entries.addAll(newEntries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ActivityViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_activity, parent, false);
        return new ActivityViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ActivityViewHolder holder, int position) {
        ActivityEntry entry = entries.get(position);
        String actorName = entry.getActorName();
        holder.initials.setText(initials(actorName));
        holder.description.setText(entry.getDescription());
        holder.relativeTime.setText(entry.getCreatedAt() == null
                ? holder.itemView.getContext().getString(R.string.activity_just_now)
                : DateUtils.formatRelativeTime(entry.getCreatedAt().toDate().getTime(),
                System.currentTimeMillis()));
    }

    @Override
    public int getItemCount() {
        return entries.size();
    }

    private String initials(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "?";
        }
        String[] parts = name.trim().split("\\s+");
        StringBuilder result = new StringBuilder();
        result.append(parts[0].charAt(0));
        if (parts.length > 1) {
            result.append(parts[parts.length - 1].charAt(0));
        }
        return result.toString().toUpperCase(java.util.Locale.ROOT);
    }

    static class ActivityViewHolder extends RecyclerView.ViewHolder {
        private final TextView initials;
        private final TextView description;
        private final TextView relativeTime;

        ActivityViewHolder(@NonNull View itemView) {
            super(itemView);
            initials = itemView.findViewById(R.id.activityActorInitials);
            description = itemView.findViewById(R.id.activityDescription);
            relativeTime = itemView.findViewById(R.id.activityRelativeTime);
        }
    }
}
