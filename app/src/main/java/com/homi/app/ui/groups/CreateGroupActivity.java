package com.homi.app.ui.groups;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.homi.app.MainActivity;
import com.homi.app.R;
import com.homi.app.data.models.Group;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.utils.SessionManager;

public class CreateGroupActivity extends AppCompatActivity {
    private final GroupRepository groupRepository = new GroupRepository();
    private TextInputLayout nameLayout;
    private TextInputLayout descriptionLayout;
    private TextInputEditText nameInput;
    private TextInputEditText descriptionInput;
    private MaterialButton createButton;
    private ProgressBar progressIndicator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        nameLayout = findViewById(R.id.nameLayout);
        descriptionLayout = findViewById(R.id.descriptionLayout);
        nameInput = findViewById(R.id.nameInput);
        descriptionInput = findViewById(R.id.descriptionInput);
        createButton = findViewById(R.id.createButton);
        progressIndicator = findViewById(R.id.progressIndicator);
        createButton.setOnClickListener(view -> createGroup());
    }

    private void createGroup() {
        nameLayout.setError(null);
        descriptionLayout.setError(null);
        String name = textOf(nameInput).trim();
        String description = textOf(descriptionInput).trim();
        boolean valid = true;
        if (name.isEmpty() || name.length() > 80) {
            nameLayout.setError(getString(R.string.error_group_name));
            valid = false;
        }
        if (description.length() > 500) {
            descriptionLayout.setError(getString(R.string.error_group_description));
            valid = false;
        }
        if (!valid) {
            return;
        }

        setLoading(true);
        groupRepository.createGroup(name, description, new GroupRepository.Callback<Group>() {
            @Override
            public void onSuccess(Group group) {
                setLoading(false);
                new SessionManager(CreateGroupActivity.this)
                        .saveActiveGroup(group.getId(), group.getName());
                openMain();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(CreateGroupActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        createButton.setEnabled(!loading);
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
