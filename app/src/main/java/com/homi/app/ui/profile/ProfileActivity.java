package com.homi.app.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.homi.app.R;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.ui.auth.LogoutHelper;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.utils.SessionManager;

import java.util.Locale;

public class ProfileActivity extends AppCompatActivity {
    private final AuthRepository authRepository = new AuthRepository();
    private SessionManager sessionManager;
    private ProgressBar progressIndicator;
    private TextView initialsText;
    private TextView nameText;
    private TextView emailText;
    private TextView profileError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        sessionManager = new SessionManager(this);
        MaterialToolbar toolbar = findViewById(R.id.profileToolbar);
        toolbar.setNavigationOnClickListener(view -> finish());

        initialsText = findViewById(R.id.profileInitials);
        nameText = findViewById(R.id.profileName);
        emailText = findViewById(R.id.profileEmail);
        profileError = findViewById(R.id.profileError);
        progressIndicator = findViewById(R.id.profileProgress);

        String groupName = sessionManager.getActiveGroupName();
        TextView activeGroupName = findViewById(R.id.profileActiveGroupName);
        activeGroupName.setText(groupName == null || groupName.trim().isEmpty()
                ? getString(R.string.profile_no_active_group) : groupName);
        findViewById(R.id.profileSwitchGroupButton).setOnClickListener(view -> switchGroup());
        findViewById(R.id.profileLogoutButton).setOnClickListener(view ->
                LogoutHelper.showConfirmation(this, authRepository, sessionManager));

        loadProfile();
    }

    private void loadProfile() {
        progressIndicator.setVisibility(View.VISIBLE);
        profileError.setVisibility(View.GONE);
        authRepository.loadCurrentUserProfile(new AuthRepository.ProfileCallback() {
            @Override
            public void onSuccess(String name, String email) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                nameText.setText(name);
                emailText.setText(email);
                initialsText.setText(createInitials(name));
            }

            @Override
            public void onError(String friendlyMessage) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                profileError.setText(friendlyMessage);
                profileError.setVisibility(View.VISIBLE);
                Toast.makeText(ProfileActivity.this, friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void switchGroup() {
        startActivity(new Intent(this, GroupSelectionActivity.class));
        finish();
    }

    private String createInitials(String name) {
        if (name == null || name.trim().isEmpty()) {
            return getString(R.string.profile_initials_unavailable);
        }
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) {
            String singleName = parts[0];
            return singleName.substring(0, Math.min(2, singleName.length()))
                    .toUpperCase(Locale.ROOT);
        }
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1))
                .toUpperCase(Locale.ROOT);
    }
}
