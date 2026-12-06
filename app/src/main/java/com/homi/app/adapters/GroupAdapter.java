package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.homi.app.R;
import com.homi.app.data.models.Group;

import java.util.ArrayList;
import java.util.List;

public class GroupAdapter extends RecyclerView.Adapter<GroupAdapter.GroupViewHolder> {
    public interface OnGroupClickListener {
        void onGroupClick(Group group);
    }

    private final OnGroupClickListener clickListener;
    private final List<Group> groups = new ArrayList<>();

    public GroupAdapter(OnGroupClickListener clickListener) {
        this.clickListener = clickListener;
    }

    public void submitGroups(List<Group> newGroups) {
        groups.clear();
        groups.addAll(newGroups);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public GroupViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_group, parent, false);
        return new GroupViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull GroupViewHolder holder, int position) {
        Group group = groups.get(position);
        holder.name.setText(group.getName());
        holder.role.setText(Group.ROLE_ADMIN.equals(group.getRole())
                ? R.string.role_admin
                : R.string.role_member);
        holder.itemView.setOnClickListener(view -> clickListener.onGroupClick(group));
    }

    @Override
    public int getItemCount() {
        return groups.size();
    }

    public static class GroupViewHolder extends RecyclerView.ViewHolder {
        private final TextView name;
        private final TextView role;

        GroupViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.groupName);
            role = itemView.findViewById(R.id.groupRole);
        }
    }
}
