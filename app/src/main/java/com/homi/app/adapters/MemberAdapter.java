package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.homi.app.R;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MemberAdapter extends RecyclerView.Adapter<MemberAdapter.MemberViewHolder> {
    private final List<GroupMember> members = new ArrayList<>();

    public void submitMembers(List<GroupMember> newMembers) {
        members.clear();
        members.addAll(newMembers);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MemberViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_member, parent, false);
        return new MemberViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MemberViewHolder holder, int position) {
        GroupMember member = members.get(position);
        String name = member.getDisplayName() == null ? "" : member.getDisplayName();
        holder.initials.setText(initialsFor(name));
        holder.name.setText(name);
        holder.role.setText(Group.ROLE_ADMIN.equals(member.getRole())
                ? R.string.role_admin
                : R.string.role_member);
        if (member.getJoinedAt() == null) {
            holder.joinedAt.setText(R.string.date_pending);
        } else {
            Date joinedAt = member.getJoinedAt().toDate();
            holder.joinedAt.setText(DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.getDefault())
                    .format(joinedAt));
        }
    }

    @Override
    public int getItemCount() {
        return members.size();
    }

    private String initialsFor(String name) {
        String cleanName = name.trim();
        if (cleanName.isEmpty()) {
            return "?";
        }
        String[] parts = cleanName.split("\\s+");
        StringBuilder initials = new StringBuilder();
        initials.append(Character.toUpperCase(parts[0].charAt(0)));
        if (parts.length > 1) {
            initials.append(Character.toUpperCase(parts[parts.length - 1].charAt(0)));
        }
        return initials.toString();
    }

    static class MemberViewHolder extends RecyclerView.ViewHolder {
        private final TextView initials;
        private final TextView name;
        private final TextView role;
        private final TextView joinedAt;

        MemberViewHolder(@NonNull View itemView) {
            super(itemView);
            initials = itemView.findViewById(R.id.memberInitials);
            name = itemView.findViewById(R.id.memberName);
            role = itemView.findViewById(R.id.memberRole);
            joinedAt = itemView.findViewById(R.id.memberJoinedAt);
        }
    }
}
