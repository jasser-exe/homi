package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.homi.app.R;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MemberAdapter extends RecyclerView.Adapter<MemberAdapter.MemberViewHolder> {
    public interface CanSpendChangeListener {
        void onCanSpendChanged(GroupMember member, boolean canSpend);
    }

    private final List<GroupMember> members = new ArrayList<>();
    private final Set<String> pendingUpdates = new HashSet<>();
    private boolean adminViewer;
    private CanSpendChangeListener canSpendChangeListener;

    public void submitMembers(List<GroupMember> newMembers, boolean isAdmin,
                              CanSpendChangeListener listener) {
        members.clear();
        members.addAll(newMembers);
        adminViewer = isAdmin;
        canSpendChangeListener = listener;
        notifyDataSetChanged();
    }

    public void finishCanSpendUpdate(String memberUid, boolean canSpend, boolean success) {
        pendingUpdates.remove(memberUid);
        if (success) {
            for (GroupMember member : members) {
                if (memberUid.equals(member.getUid())) {
                    member.setCanSpend(canSpend);
                    break;
                }
            }
        }
        for (int position = 0; position < members.size(); position++) {
            if (memberUid.equals(members.get(position).getUid())) {
                notifyItemChanged(position);
                return;
            }
        }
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

        boolean canEdit = adminViewer && Group.ROLE_MEMBER.equals(member.getRole());
        holder.canSpendSwitch.setOnCheckedChangeListener(null);
        if (canEdit) {
            holder.canSpendSwitch.setVisibility(View.VISIBLE);
            holder.canSpendLabel.setVisibility(View.GONE);
            holder.canSpendSwitch.setChecked(member.isCanSpend());
            holder.canSpendSwitch.setEnabled(!pendingUpdates.contains(member.getUid()));
            holder.canSpendSwitch.setOnCheckedChangeListener((button, checked) -> {
                pendingUpdates.add(member.getUid());
                holder.canSpendSwitch.setEnabled(false);
                if (canSpendChangeListener != null) {
                    canSpendChangeListener.onCanSpendChanged(member, checked);
                }
            });
        } else {
            holder.canSpendSwitch.setVisibility(View.GONE);
            holder.canSpendLabel.setVisibility(View.VISIBLE);
            boolean canSpend = Group.ROLE_ADMIN.equals(member.getRole()) || member.isCanSpend();
            holder.canSpendLabel.setText(canSpend
                    ? R.string.member_can_spend : R.string.member_view_only);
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
        private final SwitchMaterial canSpendSwitch;
        private final TextView canSpendLabel;

        MemberViewHolder(@NonNull View itemView) {
            super(itemView);
            initials = itemView.findViewById(R.id.memberInitials);
            name = itemView.findViewById(R.id.memberName);
            role = itemView.findViewById(R.id.memberRole);
            joinedAt = itemView.findViewById(R.id.memberJoinedAt);
            canSpendSwitch = itemView.findViewById(R.id.memberCanSpendSwitch);
            canSpendLabel = itemView.findViewById(R.id.memberCanSpendLabel);
        }
    }
}
