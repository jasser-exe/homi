package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.homi.app.R;
import com.homi.app.data.models.SpendRequest;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SpendRequestAdapter extends RecyclerView.Adapter<SpendRequestAdapter.RequestViewHolder> {
    public interface DecisionListener {
        void onApprove(SpendRequest request);
        void onDecline(SpendRequest request);
    }

    private final DecisionListener listener;
    private final List<SpendRequest> requests = new ArrayList<>();
    private final Set<String> pendingActions = new HashSet<>();

    public SpendRequestAdapter(DecisionListener listener) {
        this.listener = listener;
    }

    public void submitRequests(List<SpendRequest> updatedRequests) {
        requests.clear();
        requests.addAll(updatedRequests);
        notifyDataSetChanged();
    }

    public void setRequestPending(String requesterId, boolean pending) {
        if (pending) {
            pendingActions.add(requesterId);
        } else {
            pendingActions.remove(requesterId);
        }
        for (int i = 0; i < requests.size(); i++) {
            if (requesterId.equals(requests.get(i).getRequesterId())) {
                notifyItemChanged(i);
                return;
            }
        }
    }

    @NonNull
    @Override
    public RequestViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_spend_request, parent, false);
        return new RequestViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull RequestViewHolder holder, int position) {
        SpendRequest request = requests.get(position);
        String requesterId = request.getRequesterId();
        holder.name.setText(request.getRequesterName() == null
                ? holder.itemView.getContext().getString(R.string.task_unknown_member)
                : request.getRequesterName());
        boolean pending = pendingActions.contains(requesterId);
        holder.approve.setEnabled(!pending);
        holder.decline.setEnabled(!pending);
        holder.approve.setOnClickListener(view -> {
            if (!pendingActions.contains(requesterId)) {
                setRequestPending(requesterId, true);
                listener.onApprove(request);
            }
        });
        holder.decline.setOnClickListener(view -> {
            if (!pendingActions.contains(requesterId)) {
                setRequestPending(requesterId, true);
                listener.onDecline(request);
            }
        });
    }

    @Override
    public int getItemCount() {
        return requests.size();
    }

    static class RequestViewHolder extends RecyclerView.ViewHolder {
        private final TextView name;
        private final MaterialButton approve;
        private final MaterialButton decline;

        RequestViewHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.spendRequestName);
            approve = itemView.findViewById(R.id.approveSpendRequestButton);
            decline = itemView.findViewById(R.id.declineSpendRequestButton);
        }
    }
}
