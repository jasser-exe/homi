package com.homi.app.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.checkbox.MaterialCheckBox;
import com.homi.app.R;
import com.homi.app.data.models.ShoppingItem;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ShoppingAdapter extends RecyclerView.Adapter<ShoppingAdapter.ShoppingItemViewHolder> {
    public interface OnPurchaseToggleListener {
        void onPurchaseToggle(ShoppingItem item, boolean purchased);
    }

    public interface OnItemClickListener {
        void onItemClick(ShoppingItem item);
    }

    private final OnPurchaseToggleListener purchaseToggleListener;
    private final OnItemClickListener itemClickListener;
    private final List<ShoppingItem> items = new ArrayList<>();
    private boolean busy;

    public ShoppingAdapter(OnPurchaseToggleListener purchaseToggleListener,
                           OnItemClickListener itemClickListener) {
        this.purchaseToggleListener = purchaseToggleListener;
        this.itemClickListener = itemClickListener;
    }

    public void submitItems(List<ShoppingItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    public void setBusy(boolean busy) {
        this.busy = busy;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ShoppingItemViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_shopping, parent, false);
        return new ShoppingItemViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ShoppingItemViewHolder holder, int position) {
        ShoppingItem item = items.get(position);
        holder.name.setText(item.getName());
        holder.quantity.setText(holder.itemView.getContext().getString(
                R.string.shopping_quantity_unit, formatQuantity(item.getQuantity()),
                unitLabel(holder.itemView.getContext(), item)));
        holder.addedBy.setText(holder.itemView.getContext().getString(
                R.string.shopping_added_by, item.getAddedByName()));
        holder.purchasedBy.setVisibility(item.isPurchased() ? View.VISIBLE : View.GONE);
        if (item.isPurchased()) {
            holder.purchasedBy.setText(holder.itemView.getContext().getString(
                    R.string.shopping_purchased_by, item.getPurchasedByName()));
        }

        holder.purchasedCheckBox.setOnCheckedChangeListener(null);
        holder.purchasedCheckBox.setChecked(item.isPurchased());
        holder.purchasedCheckBox.setEnabled(!busy);
        holder.purchasedCheckBox.setOnCheckedChangeListener((button, checked) ->
                purchaseToggleListener.onPurchaseToggle(item, checked));
        holder.itemView.setOnClickListener(view -> itemClickListener.onItemClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String formatQuantity(double quantity) {
        DecimalFormat format = new DecimalFormat("0.##",
                DecimalFormatSymbols.getInstance(Locale.getDefault()));
        return format.format(quantity);
    }

    private String unitLabel(android.content.Context context, ShoppingItem item) {
        if (ShoppingItem.UNIT_KILOGRAM.equals(item.getUnit())) {
            return context.getString(R.string.unit_kilogram);
        }
        if (ShoppingItem.UNIT_GRAM.equals(item.getUnit())) {
            return context.getString(R.string.unit_gram);
        }
        if (ShoppingItem.UNIT_LITER.equals(item.getUnit())) {
            return context.getString(R.string.unit_liter);
        }
        if (ShoppingItem.UNIT_MILLILITER.equals(item.getUnit())) {
            return context.getString(R.string.unit_milliliter);
        }
        if (ShoppingItem.UNIT_PACKAGE.equals(item.getUnit())) {
            return context.getString(R.string.unit_package);
        }
        if (ShoppingItem.UNIT_OTHER.equals(item.getUnit())) {
            return context.getString(R.string.unit_other);
        }
        return context.getString(R.string.unit_piece);
    }

    static class ShoppingItemViewHolder extends RecyclerView.ViewHolder {
        private final MaterialCheckBox purchasedCheckBox;
        private final TextView name;
        private final TextView quantity;
        private final TextView addedBy;
        private final TextView purchasedBy;

        ShoppingItemViewHolder(@NonNull View itemView) {
            super(itemView);
            purchasedCheckBox = itemView.findViewById(R.id.purchasedCheckBox);
            name = itemView.findViewById(R.id.shoppingItemName);
            quantity = itemView.findViewById(R.id.shoppingItemQuantity);
            addedBy = itemView.findViewById(R.id.shoppingItemAddedBy);
            purchasedBy = itemView.findViewById(R.id.shoppingItemPurchasedBy);
        }
    }
}
