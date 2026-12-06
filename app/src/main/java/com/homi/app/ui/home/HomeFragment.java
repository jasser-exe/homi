package com.homi.app.ui.home;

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

import com.homi.app.R;
import com.homi.app.data.models.Group;
import com.homi.app.data.repositories.GroupRepository;
import com.homi.app.ui.groups.GroupSelectionActivity;
import com.homi.app.ui.members.MembersActivity;
import com.homi.app.utils.SessionManager;

public class HomeFragment extends Fragment {
    private final GroupRepository groupRepository = new GroupRepository();
    private SessionManager sessionManager;
    private TextView groupNameText;
    private TextView inviteCodeText;
    private ProgressBar progressIndicator;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        sessionManager = new SessionManager(requireContext());
        groupNameText = view.findViewById(R.id.groupNameText);
        inviteCodeText = view.findViewById(R.id.inviteCodeText);
        progressIndicator = view.findViewById(R.id.progressIndicator);
        view.findViewById(R.id.membersButton).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), MembersActivity.class)));
        view.findViewById(R.id.switchGroupButton).setOnClickListener(v -> switchGroup());
        loadGroup();
        return view;
    }

    private void loadGroup() {
        String groupId = sessionManager.getActiveGroupId();
        if (groupId == null || groupId.trim().isEmpty()) {
            openGroupSelection();
            return;
        }
        progressIndicator.setVisibility(View.VISIBLE);
        groupRepository.getGroup(groupId, new GroupRepository.Callback<Group>() {
            @Override
            public void onSuccess(Group group) {
                if (!isAdded()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                groupNameText.setText(group.getName());
                inviteCodeText.setText(getString(R.string.group_invite_code, group.getInviteCode()));
                sessionManager.saveActiveGroup(group.getId(), group.getName());
            }

            @Override
            public void onError(String friendlyMessage) {
                if (!isAdded()) {
                    return;
                }
                progressIndicator.setVisibility(View.GONE);
                Toast.makeText(requireContext(), friendlyMessage, Toast.LENGTH_LONG).show();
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
        if (!isAdded()) {
            return;
        }
        Intent intent = new Intent(requireContext(), GroupSelectionActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        requireActivity().finish();
    }
}
