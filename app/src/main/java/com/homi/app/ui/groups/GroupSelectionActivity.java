package com.homi.app.ui.groups;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseUser;
import com.homi.app.MainActivity;
import com.homi.app.R;
import com.homi.app.adapters.GroupAdapter;
import com.homi.app.data.models.Group;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.ui.auth.LoginActivity;
import com.homi.app.utils.SessionManager;

import java.util.List;

public class GroupSelectionActivity extends AppCompatActivity {
    private final AuthRepository authRepository = new AuthRepository();
    private final GroupRepository groupRepository = new GroupRepository();
    private SessionManager sessionManager;
    private GroupAdapter groupAdapter;
    private ProgressBar progressIndicator;
    private TextView welcomeText;
    private TextView emptyState;
    private MaterialButton createGroupButton;
    private MaterialButton joinGroupButton;
    private boolean hasLoadedGroups;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_selection);

        sessionManager = new SessionManager(this);
        welcomeText = findViewById(R.id.welcomeText);
        RecyclerView groupList = findViewById(R.id.groupList);
        groupList.setLayoutManager(new LinearLayoutManager(this));
        groupAdapter = new GroupAdapter(this::selectGroup);
        groupList.setAdapter(groupAdapter);

        progressIndicator = findViewById(R.id.progressIndicator);
        emptyState = findViewById(R.id.emptyState);
        createGroupButton = findViewById(R.id.createGroupButton);
        joinGroupButton = findViewById(R.id.joinGroupButton);
        createGroupButton.setOnClickListener(view ->
                startActivity(new Intent(this, CreateGroupActivity.class)));
        joinGroupButton.setOnClickListener(view ->
                startActivity(new Intent(this, JoinGroupActivity.class)));
        findViewById(R.id.logoutButton).setOnClickListener(view -> logout());
        setGroupActionsEnabled(false);
    }

    @Override
    protected void onStart() {
        super.onStart();
        FirebaseUser currentUser = authRepository.getCurrentUser();
        if (currentUser == null) {
            sessionManager.clearActiveGroup();
            openLogin();
            return;
        }

        String displayName = currentUser.getDisplayName();
        if (displayName == null || displayName.trim().isEmpty()) {
            displayName = currentUser.getEmail();
        }
        welcomeText.setText(getString(R.string.welcome_user,
                displayName == null ? "" : displayName));

        hasLoadedGroups = false;
        progressIndicator.setVisibility(View.VISIBLE);
        setGroupActionsEnabled(false);
        groupRepository.listenToMyGroups(new GroupRepository.GroupsListener() {
            @Override
            public void onGroups(List<Group> groups) {
                hasLoadedGroups = true;
                progressIndicator.setVisibility(View.GONE);
                groupAdapter.submitGroups(groups);
                emptyState.setText(R.string.empty_groups);
                emptyState.setVisibility(groups.isEmpty() ? View.VISIBLE : View.GONE);
                setGroupActionsEnabled(true);
            }

            @Override
            public void onError(String friendlyMessage) {
                progressIndicator.setVisibility(View.GONE);
                setGroupActionsEnabled(true);
                if (!hasLoadedGroups) {
                    emptyState.setText(friendlyMessage);
                    emptyState.setVisibility(View.VISIBLE);
                }
                Toast.makeText(GroupSelectionActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    @Override
    protected void onStop() {
        groupRepository.removeMyGroupsListener();
        super.onStop();
    }

    private void selectGroup(Group group) {
        if (group.getId() == null || group.getName() == null) {
            Toast.makeText(this, R.string.error_group_unavailable, Toast.LENGTH_LONG).show();
            return;
        }
        sessionManager.saveActiveGroup(group.getId(), group.getName());
        openMain();
    }

    private void logout() {
        sessionManager.clearActiveGroup();
        authRepository.logout();
        openLogin();
    }

    private void setGroupActionsEnabled(boolean enabled) {
        createGroupButton.setEnabled(enabled);
        joinGroupButton.setEnabled(enabled);
    }

    private void openMain() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void openLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
