package com.homi.app.ui.shopping;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.homi.app.R;
import com.homi.app.data.models.ShoppingItem;
import com.homi.app.data.repositories.ShoppingRepository;
import com.homi.app.utils.SessionManager;

public class AddShoppingItemActivity extends AppCompatActivity {
    public static final String EXTRA_ITEM_ID = "shopping_item_id";

    private final ShoppingRepository shoppingRepository = new ShoppingRepository();
    private TextInputLayout nameLayout;
    private TextInputEditText nameInput;
    private TextInputLayout quantityLayout;
    private TextInputEditText quantityInput;
    private TextInputLayout unitLayout;
    private MaterialAutoCompleteTextView unitInput;
    private MaterialButton saveButton;
    private MaterialButton deleteButton;
    private ProgressBar progressIndicator;
    private String groupId;
    private String itemId;
    private boolean loading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_shopping_item);

        nameLayout = findViewById(R.id.shoppingNameLayout);
        nameInput = findViewById(R.id.shoppingNameInput);
        quantityLayout = findViewById(R.id.shoppingQuantityLayout);
        quantityInput = findViewById(R.id.shoppingQuantityInput);
        unitLayout = findViewById(R.id.shoppingUnitLayout);
        unitInput = findViewById(R.id.shoppingUnitInput);
        saveButton = findViewById(R.id.saveShoppingItemButton);
        deleteButton = findViewById(R.id.deleteShoppingItemButton);
        progressIndicator = findViewById(R.id.progressIndicator);

        String[] unitLabels = getResources().getStringArray(R.array.shopping_unit_labels);
        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, unitLabels);
        unitInput.setAdapter(unitAdapter);

        itemId = getIntent().getStringExtra(EXTRA_ITEM_ID);
        boolean editing = itemId != null && !itemId.trim().isEmpty();
        if (!editing) {
            itemId = null;
        }
        ((android.widget.TextView) findViewById(R.id.shoppingScreenTitle))
                .setText(editing ? R.string.edit_shopping_item : R.string.add_shopping_item);
        saveButton.setText(editing ? R.string.save_changes : R.string.add_shopping_item);
        deleteButton.setVisibility(editing ? View.VISIBLE : View.GONE);
        saveButton.setOnClickListener(view -> saveItem());
        deleteButton.setOnClickListener(view -> confirmDelete());

        groupId = new SessionManager(this).getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_group_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        if (editing) {
            setLoading(true);
            loadItem(unitLabels);
        }
    }

    private void loadItem(String[] unitLabels) {
        shoppingRepository.getItem(groupId, itemId, new ShoppingRepository.Callback<ShoppingItem>() {
            @Override
            public void onSuccess(ShoppingItem item) {
                setLoading(false);
                nameInput.setText(item.getName());
                quantityInput.setText(Double.toString(item.getQuantity()));
                if (!ShoppingItem.isValidUnit(item.getUnit())) {
                    Toast.makeText(AddShoppingItemActivity.this,
                            R.string.error_shopping_unit, Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                int unitPosition = ShoppingItem.positionForUnit(item.getUnit());
                unitInput.setText(unitLabels[unitPosition], false);
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(AddShoppingItemActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private void saveItem() {
        if (loading) {
            return;
        }
        nameLayout.setError(null);
        quantityLayout.setError(null);
        unitLayout.setError(null);

        String name = textOf(nameInput).trim();
        if (name.isEmpty()) {
            nameLayout.setError(getString(R.string.error_shopping_name_required));
            return;
        }
        if (name.length() > 120) {
            nameLayout.setError(getString(R.string.error_shopping_name_too_long));
            return;
        }

        double quantity;
        try {
            quantity = Double.parseDouble(textOf(quantityInput).trim().replace(',', '.'));
        } catch (NumberFormatException exception) {
            quantityLayout.setError(getString(R.string.error_shopping_quantity));
            return;
        }
        if (!Double.isFinite(quantity) || quantity <= 0) {
            quantityLayout.setError(getString(R.string.error_shopping_quantity));
            return;
        }

        String unit = unitForLabel(unitInput.getText() == null
                ? "" : unitInput.getText().toString());
        if (unit == null) {
            unitLayout.setError(getString(R.string.error_shopping_unit));
            return;
        }

        ShoppingItem item = new ShoppingItem();
        item.setId(itemId);
        item.setName(name);
        item.setQuantity(quantity);
        item.setUnit(unit);
        setLoading(true);
        if (itemId == null || itemId.trim().isEmpty()) {
            shoppingRepository.addItem(groupId, item, new SaveCallback());
        } else {
            shoppingRepository.updateItem(groupId, item, new SaveCallback());
        }
    }

    private String unitForLabel(String selectedLabel) {
        String[] labels = getResources().getStringArray(R.array.shopping_unit_labels);
        for (int i = 0; i < labels.length; i++) {
            if (labels[i].equals(selectedLabel)) {
                return ShoppingItem.unitForPosition(i);
            }
        }
        return null;
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_shopping_item_title)
                .setMessage(R.string.delete_shopping_item_confirmation)
                .setNegativeButton(R.string.cancel, (dialog, which) -> dialog.dismiss())
                .setPositiveButton(R.string.delete, (dialog, which) -> deleteItem())
                .show();
    }

    private void deleteItem() {
        if (loading || itemId == null) {
            return;
        }
        setLoading(true);
        shoppingRepository.deleteItem(groupId, itemId, new ShoppingRepository.Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
                Toast.makeText(AddShoppingItemActivity.this,
                        R.string.shopping_item_deleted, Toast.LENGTH_SHORT).show();
                finish();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(AddShoppingItemActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        this.loading = loading;
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!loading);
        deleteButton.setEnabled(!loading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private class SaveCallback implements ShoppingRepository.Callback<ShoppingItem> {
        @Override
        public void onSuccess(ShoppingItem item) {
            Toast.makeText(AddShoppingItemActivity.this,
                    itemId == null ? R.string.shopping_item_added : R.string.shopping_item_updated,
                    Toast.LENGTH_SHORT).show();
            finish();
        }

        @Override
        public void onError(String friendlyMessage) {
            setLoading(false);
            Toast.makeText(AddShoppingItemActivity.this,
                    friendlyMessage, Toast.LENGTH_LONG).show();
        }
    }
}
