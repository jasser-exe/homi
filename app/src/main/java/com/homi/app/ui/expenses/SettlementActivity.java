package com.homi.app.ui.expenses;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;
import com.homi.app.R;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.Settlement;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.ExpenseRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.utils.CurrencyUtils;
import com.homi.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

public class SettlementActivity extends AppCompatActivity {
    private final ExpenseRepository expenseRepository = new ExpenseRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private final List<GroupMember> members = new ArrayList<>();
    private TextInputLayout fromLayout;
    private MaterialAutoCompleteTextView fromInput;
    private TextInputLayout toLayout;
    private MaterialAutoCompleteTextView toInput;
    private TextInputLayout amountLayout;
    private TextInputEditText amountInput;
    private ProgressBar progressIndicator;
    private MaterialButton saveButton;
    private String selectedFromUid;
    private String selectedToUid;
    private String groupId;
    private boolean loading;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settlement);

        fromLayout = findViewById(R.id.settlementFromLayout);
        fromInput = findViewById(R.id.settlementFromInput);
        toLayout = findViewById(R.id.settlementToLayout);
        toInput = findViewById(R.id.settlementToInput);
        amountLayout = findViewById(R.id.settlementAmountLayout);
        amountInput = findViewById(R.id.settlementAmountInput);
        progressIndicator = findViewById(R.id.progressIndicator);
        saveButton = findViewById(R.id.saveSettlementButton);
        saveButton.setOnClickListener(v -> saveSettlement());

        fromInput.setOnItemClickListener((parent, view, position, id) -> {
            selectedFromUid = members.get(position).getUid();
            fromLayout.setError(null);
        });
        toInput.setOnItemClickListener((parent, view, position, id) -> {
            selectedToUid = members.get(position).getUid();
            toLayout.setError(null);
        });

        groupId = new SessionManager(this).getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            Toast.makeText(this, R.string.error_group_unavailable, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        setLoading(true);
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> result) {
                if (isFinishing()) {
                    return;
                }
                members.clear();
                members.addAll(result);
                setupMembers();
                setLoading(false);
                if (members.size() < 2) {
                    Toast.makeText(SettlementActivity.this,
                            R.string.settlement_error_members, Toast.LENGTH_LONG).show();
                    saveButton.setEnabled(false);
                }
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(SettlementActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    private void setupMembers() {
        List<String> names = new ArrayList<>();
        FirebaseUser currentUser = new AuthRepository().getCurrentUser();
        int currentUserPosition = -1;
        for (int i = 0; i < members.size(); i++) {
            names.add(members.get(i).getDisplayName());
            if (currentUser != null && currentUser.getUid().equals(members.get(i).getUid())) {
                currentUserPosition = i;
            }
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_list_item_1, names);
        fromInput.setAdapter(adapter);
        toInput.setAdapter(adapter);
        if (members.isEmpty()) {
            return;
        }

        int fromPosition = currentUserPosition >= 0 ? currentUserPosition : 0;
        selectedFromUid = members.get(fromPosition).getUid();
        fromInput.setText(names.get(fromPosition), false);
        int toPosition = fromPosition == 0 ? 1 : 0;
        if (toPosition < members.size()) {
            selectedToUid = members.get(toPosition).getUid();
            toInput.setText(names.get(toPosition), false);
        }
    }

    private void saveSettlement() {
        if (loading) {
            return;
        }
        fromLayout.setError(null);
        toLayout.setError(null);
        amountLayout.setError(null);
        if (selectedFromUid == null) {
            fromLayout.setError(getString(R.string.settlement_error_from));
            return;
        }
        if (selectedToUid == null) {
            toLayout.setError(getString(R.string.settlement_error_to));
            return;
        }
        if (selectedFromUid.equals(selectedToUid)) {
            toLayout.setError(getString(R.string.settlement_error_members));
            return;
        }

        long amountInMillimes;
        try {
            amountInMillimes = CurrencyUtils.parseToMillimes(textOf(amountInput));
        } catch (IllegalArgumentException exception) {
            amountLayout.setError(getString(R.string.settlement_error_amount));
            return;
        }

        Settlement settlement = new Settlement();
        settlement.setFromUser(selectedFromUid);
        settlement.setToUser(selectedToUid);
        settlement.setAmountInMillimes(amountInMillimes);
        setLoading(true);
        expenseRepository.addSettlement(groupId, settlement,
                new ExpenseRepository.Callback<Settlement>() {
                    @Override
                    public void onSuccess(Settlement result) {
                        Toast.makeText(SettlementActivity.this,
                                R.string.settlement_saved, Toast.LENGTH_SHORT).show();
                        finish();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        setLoading(false);
                        Toast.makeText(SettlementActivity.this,
                                friendlyMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void setLoading(boolean loading) {
        this.loading = loading;
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(!loading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }
}
