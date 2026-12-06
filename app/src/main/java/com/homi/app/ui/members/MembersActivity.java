package com.homi.app.ui.members;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.firestore.ListenerRegistration;
import com.homi.app.R;
import com.homi.app.adapters.MemberAdapter;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.utils.SessionManager;

import java.util.List;

public class MembersActivity extends AppCompatActivity {
    private final GroupRepository groupRepository = new GroupRepository();
    private SessionManager sessionManager;
    private MemberAdapter memberAdapter;
    private ProgressBar progressIndicator;
    private TextView emptyState;
    private ListenerRegistration membersRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_members);

        sessionManager = new SessionManager(this);
        TextView title = findViewById(R.id.membersTitle);
        String groupName = sessionManager.getActiveGroupName();
        title.setText(groupName == null ? getString(R.string.members_title) : groupName);

        RecyclerView memberList = findViewById(R.id.memberList);
        memberList.setLayoutManager(new LinearLayoutManager(this));
        memberAdapter = new MemberAdapter();
        memberList.setAdapter(memberAdapter);
        progressIndicator = findViewById(R.id.progressIndicator);
        emptyState = findViewById(R.id.emptyState);
    }

    @Override
    protected void onStart() {
        super.onStart();
        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            openGroupSelection();
            return;
        }

        progressIndicator.setVisibility(View.VISIBLE);
        membersRegistration = groupRepository.listenToMembers(groupId,
                new GroupRepository.MembersListener() {
                    @Override
                    public void onMembers(List<GroupMember> members) {
                        progressIndicator.setVisibility(View.GONE);
                        memberAdapter.submitMembers(members);
                        emptyState.setText(R.string.empty_members);
                        emptyState.setVisibility(members.isEmpty() ? View.VISIBLE : View.GONE);
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        progressIndicator.setVisibility(View.GONE);
                        emptyState.setText(friendlyMessage);
                        emptyState.setVisibility(View.VISIBLE);
                        Toast.makeText(MembersActivity.this,
                                friendlyMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    @Override
    protected void onStop() {
        if (membersRegistration != null) {
            membersRegistration.remove();
            membersRegistration = null;
        }
        super.onStop();
    }

    private void openGroupSelection() {
        startActivity(new Intent(this, GroupSelectionActivity.class));
        finish();
    }
}
