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
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.repositories.AuthRepository;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.utils.FirestoreListenerManager;
import com.homi.app.utils.SessionManager;

import java.util.List;

public class MembersActivity extends AppCompatActivity {
    private final GroupRepository groupRepository = new GroupRepository();
    private SessionManager sessionManager;
    private MemberAdapter memberAdapter;
    private ProgressBar progressIndicator;
    private TextView emptyState;
    private ListenerRegistration membersRegistration;
    private String groupId;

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
        groupId = sessionManager.getActiveGroupId();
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
                        memberAdapter.submitMembers(members, isCurrentUserAdmin(members),
                                MembersActivity.this::changeCanSpend);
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
            FirestoreListenerManager.remove(membersRegistration);
            membersRegistration = null;
        }
        super.onStop();
    }

    private void openGroupSelection() {
        startActivity(new Intent(this, GroupSelectionActivity.class));
        finish();
    }

    private boolean isCurrentUserAdmin(List<GroupMember> members) {
        com.google.firebase.auth.FirebaseUser currentUser =
                new AuthRepository().getCurrentUser();
        if (currentUser == null) {
            return false;
        }
        for (GroupMember member : members) {
            if (currentUser.getUid().equals(member.getUid())) {
                return Group.ROLE_ADMIN.equals(member.getRole());
            }
        }
        return false;
    }

    private void changeCanSpend(GroupMember member, boolean canSpend) {
        groupRepository.setCanSpend(groupId, member.getUid(), canSpend,
                new GroupRepository.Callback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        memberAdapter.finishCanSpendUpdate(member.getUid(), canSpend, true);
                        Toast.makeText(MembersActivity.this, R.string.member_permission_saved,
                                Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String friendlyMessage) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        memberAdapter.finishCanSpendUpdate(member.getUid(), canSpend, false);
                        Toast.makeText(MembersActivity.this, friendlyMessage,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }
}
