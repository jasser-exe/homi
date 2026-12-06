package com.homi.app.ui.shopping;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.homi.app.R;
import com.homi.app.adapters.ShoppingAdapter;
import com.homi.app.data.models.ShoppingItem;
import com.homi.app.data.repositories.ShoppingRepository;
import com.homi.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class ShoppingFragment extends Fragment {
    private final ShoppingRepository shoppingRepository = new ShoppingRepository();
    private ShoppingAdapter toBuyAdapter;
    private ShoppingAdapter purchasedAdapter;
    private View toBuySection;
    private View purchasedSection;
    private TextView emptyState;
    private ProgressBar progressIndicator;
    private MaterialButton clearPurchasedButton;
    private View addItemButton;
    private String groupId;
    private boolean busy;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_shopping, container, false);
        toBuySection = view.findViewById(R.id.toBuySection);
        purchasedSection = view.findViewById(R.id.purchasedSection);
        emptyState = view.findViewById(R.id.emptyState);
        progressIndicator = view.findViewById(R.id.progressIndicator);
        clearPurchasedButton = view.findViewById(R.id.clearPurchasedButton);
        addItemButton = view.findViewById(R.id.addShoppingItemButton);

        RecyclerView toBuyList = view.findViewById(R.id.toBuyList);
        RecyclerView purchasedList = view.findViewById(R.id.purchasedList);
        toBuyList.setLayoutManager(new LinearLayoutManager(requireContext()));
        purchasedList.setLayoutManager(new LinearLayoutManager(requireContext()));
        toBuyAdapter = new ShoppingAdapter(this::togglePurchased, this::openItem);
        purchasedAdapter = new ShoppingAdapter(this::togglePurchased, this::openItem);
        toBuyList.setAdapter(toBuyAdapter);
        purchasedList.setAdapter(purchasedAdapter);

        addItemButton.setOnClickListener(v -> openItem(null));
        clearPurchasedButton.setOnClickListener(v -> confirmClearPurchased());
        return view;
    }

    @Override
    public void onStart() {
        super.onStart();
        groupId = new SessionManager(requireContext()).getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            showError(getString(R.string.error_group_unavailable));
            return;
        }
        progressIndicator.setVisibility(View.VISIBLE);
        emptyState.setVisibility(View.GONE);
        toBuySection.setVisibility(View.GONE);
        purchasedSection.setVisibility(View.GONE);
        shoppingRepository.listenToItems(groupId, new ShoppingRepository.ItemsListener() {
            @Override
            public void onItems(List<ShoppingItem> items) {
                if (!isAdded()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                displayItems(items);
            }

            @Override
            public void onError(String friendlyMessage) {
                if (!isAdded()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                showError(friendlyMessage);
                Toast.makeText(requireContext(), friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    public void onStop() {
        shoppingRepository.removeItemsListener();
        super.onStop();
    }

    private void displayItems(List<ShoppingItem> items) {
        List<ShoppingItem> toBuy = new ArrayList<>();
        List<ShoppingItem> purchased = new ArrayList<>();
        for (ShoppingItem item : items) {
            (item.isPurchased() ? purchased : toBuy).add(item);
        }

        toBuyAdapter.submitItems(toBuy);
        purchasedAdapter.submitItems(purchased);
        boolean hasItems = !items.isEmpty();
        emptyState.setText(R.string.shopping_list_empty);
        emptyState.setVisibility(hasItems ? View.GONE : View.VISIBLE);
        toBuySection.setVisibility(toBuy.isEmpty() ? View.GONE : View.VISIBLE);
        purchasedSection.setVisibility(purchased.isEmpty() ? View.GONE : View.VISIBLE);
        clearPurchasedButton.setVisibility(purchased.isEmpty() ? View.GONE : View.VISIBLE);
        clearPurchasedButton.setEnabled(!busy && !purchased.isEmpty());
    }

    private void togglePurchased(ShoppingItem item, boolean purchased) {
        if (busy || groupId == null) {
            return;
        }
        setBusy(true);
        ShoppingRepository.Callback<Void> callback = new ShoppingRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                setBusy(false);
            }

            @Override
            public void onError(String friendlyMessage) {
                setBusy(false);
                showMessage(friendlyMessage);
            }
        };
        if (purchased) {
            shoppingRepository.markPurchased(groupId, item.getId(), callback);
        } else {
            shoppingRepository.markNotPurchased(groupId, item.getId(), callback);
        }
    }

    private void confirmClearPurchased() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.clear_purchased_title)
                .setMessage(R.string.clear_purchased_confirmation)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.clear_purchased, (dialog, which) -> clearPurchased())
                .show();
    }

    private void clearPurchased() {
        if (busy || groupId == null) {
            return;
        }
        setBusy(true);
        shoppingRepository.clearPurchased(groupId, new ShoppingRepository.Callback<Integer>() {
            @Override
            public void onSuccess(Integer count) {
                setBusy(false);
                if (count != null && count > 0) {
                    if (isAdded()) {
                        Toast.makeText(requireContext(),
                                getString(R.string.purchased_items_cleared, count),
                                Toast.LENGTH_SHORT).show();
                    }
                }
            }

            @Override
            public void onError(String friendlyMessage) {
                setBusy(false);
                showMessage(friendlyMessage);
            }
        });
    }

    private void openItem(ShoppingItem item) {
        Intent intent = new Intent(requireContext(), AddShoppingItemActivity.class);
        if (item != null) {
            intent.putExtra(AddShoppingItemActivity.EXTRA_ITEM_ID, item.getId());
        }
        startActivity(intent);
    }

    private void setBusy(boolean busy) {
        this.busy = busy;
        addItemButton.setEnabled(!busy);
        clearPurchasedButton.setEnabled(!busy && clearPurchasedButton.getVisibility() == View.VISIBLE);
        toBuyAdapter.setBusy(busy);
        purchasedAdapter.setBusy(busy);
    }

    private void showError(String message) {
        emptyState.setText(message);
        emptyState.setVisibility(View.VISIBLE);
        toBuySection.setVisibility(View.GONE);
        purchasedSection.setVisibility(View.GONE);
        clearPurchasedButton.setVisibility(View.GONE);
    }

    private void showMessage(String message) {
        if (isAdded()) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
        }
    }
}
