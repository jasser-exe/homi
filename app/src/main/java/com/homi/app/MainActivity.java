package com.homi.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.homi.app.data.models.Group;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.ui.members.MembersActivity;
import com.homi.app.utils.SessionManager;

public class MainActivity extends AppCompatActivity {
    private final GroupRepository groupRepository = new GroupRepository();
    private SessionManager sessionManager;
    private TextView groupNameText;
    private TextView inviteCodeText;
    private ProgressBar progressIndicator;
    private MaterialButton membersButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        sessionManager = new SessionManager(this);
        groupNameText = findViewById(R.id.groupNameText);
        inviteCodeText = findViewById(R.id.inviteCodeText);
        progressIndicator = findViewById(R.id.progressIndicator);
        membersButton = findViewById(R.id.membersButton);
        membersButton.setEnabled(false);
        membersButton.setOnClickListener(view ->
                startActivity(new Intent(this, MembersActivity.class)));
        findViewById(R.id.switchGroupButton).setOnClickListener(view -> switchGroup());

        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            openGroupSelection();
            return;
        }
        groupNameText.setText(sessionManager.getActiveGroupName());
        loadActiveGroup(groupId);
    }

    private void loadActiveGroup(String groupId) {
        progressIndicator.setVisibility(View.VISIBLE);
        groupRepository.getGroup(groupId, new GroupRepository.Callback<Group>() {
            @Override
            public void onSuccess(Group group) {
                progressIndicator.setVisibility(View.GONE);
                groupNameText.setText(group.getName());
                inviteCodeText.setText(getString(R.string.group_invite_code, group.getInviteCode()));
                sessionManager.saveActiveGroup(group.getId(), group.getName());
                membersButton.setEnabled(true);
            }

            @Override
            public void onError(String friendlyMessage) {
                progressIndicator.setVisibility(View.GONE);
                Toast.makeText(MainActivity.this,
                        friendlyMessage, Toast.LENGTH_LONG).show();
                sessionManager.clearActiveGroup();
                openGroupSelection();
            }
        });
    }

    private void switchGroup() {
        sessionManager.clearActiveGroup();
        openGroupSelection();
    }

    private void openGroupSelection() {
        Intent intent = new Intent(this, GroupSelectionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
