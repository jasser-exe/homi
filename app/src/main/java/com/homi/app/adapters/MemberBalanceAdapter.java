package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.homi.app.R;
import com.homi.app.data.models.GroupMember;
import com.homi.app.utils.CurrencyUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class MemberBalanceAdapter
        extends RecyclerView.Adapter<MemberBalanceAdapter.BalanceViewHolder> {
    private final List<GroupMember> members = new ArrayList<>();
    private Map<String, Long> balances = java.util.Collections.emptyMap();

    public void submitBalances(List<GroupMember> groupMembers, Map<String, Long> memberBalances) {
        members.clear();
        members.addAll(groupMembers);
        members.sort(Comparator.comparing(GroupMember::getDisplayName,
                String.CASE_INSENSITIVE_ORDER));
        balances = memberBalances;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BalanceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_member_balance, parent, false);
        return new BalanceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BalanceViewHolder holder, int position) {
        GroupMember member = members.get(position);
        long balance = balances.getOrDefault(member.getUid(), 0L);
        holder.name.setText(member.getDisplayName());
        holder.balance.setText((balance > 0 ? "+" : "")
                + CurrencyUtils.formatMillimes(balance));
        int colorResource = balance > 0 ? R.color.success
                : balance < 0 ? R.color.error : R.color.text_secondary;
        holder.balance.setTextColor(holder.itemView.getContext().getColor(colorResource));
    }

    @Override
    public int getItemCount() {
        return members.size();
    }

    static class BalanceViewHolder extends RecyclerView.ViewHolder {
        private final TextView name;
        private final TextView balance;

        BalanceViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.memberBalanceName);
            balance = itemView.findViewById(R.id.memberBalanceAmount);
        }
    }
}
