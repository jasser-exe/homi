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

import java.util.Locale;

public class JoinGroupActivity extends AppCompatActivity {
    private final GroupRepository groupRepository = new GroupRepository();
    private TextInputLayout inviteCodeLayout;
    private TextInputEditText inviteCodeInput;
    private MaterialButton joinButton;
    private ProgressBar progressIndicator;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_join_group);

        inviteCodeLayout = findViewById(R.id.inviteCodeLayout);
        inviteCodeInput = findViewById(R.id.inviteCodeInput);
        joinButton = findViewById(R.id.joinButton);
        progressIndicator = findViewById(R.id.progressIndicator);
        joinButton.setOnClickListener(view -> joinGroup());
    }

    private void joinGroup() {
        inviteCodeLayout.setError(null);
        String code = textOf(inviteCodeInput).trim().toUpperCase(Locale.ROOT);
        if (!GroupRepository.isValidInviteCode(code)) {
            inviteCodeLayout.setError(getString(R.string.error_invite_code));
            return;
        }

        setLoading(true);
        groupRepository.joinGroup(code, new GroupRepository.Callback<Group>() {
            @Override
            public void onSuccess(Group group) {
                setLoading(false);
                new SessionManager(JoinGroupActivity.this)
                        .saveActiveGroup(group.getId(), group.getName());
                openMain();
            }

            @Override
            public void onError(String friendlyMessage) {
                setLoading(false);
                Toast.makeText(JoinGroupActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setLoading(boolean loading) {
        progressIndicator.setVisibility(loading ? View.VISIBLE : View.GONE);
        joinButton.setEnabled(!loading);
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
