package com.homi.app.data.repositories;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;
import com.homi.app.data.firebase.FirebaseManager;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.utils.FirestoreListenerManager;
import com.homi.app.utils.ValidationUtils;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class GroupRepository {
    private static final String INVITE_CHARACTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int INVITE_CODE_LENGTH = 6;
    private static final int MAX_INVITE_ATTEMPTS = 5;
    private static final String GROUPS_COLLECTION = "groups";
    private static final String USERS_COLLECTION = "users";
    private static final String INVITE_CODES_COLLECTION = "inviteCodes";

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final ActivityRepository activityRepository = new ActivityRepository();
    private final SecureRandom secureRandom = new SecureRandom();
    private ListenerRegistration myGroupsRegistration;

    public interface Callback<T> {
        void onSuccess(T result);

        void onError(String friendlyMessage);
    }

    public interface GroupsListener {
        void onGroups(List<Group> groups);

        void onError(String friendlyMessage);
    }

    public interface MembersListener {
        void onMembers(List<GroupMember> members);

        void onError(String friendlyMessage);
    }

    public GroupRepository() {
        FirebaseManager firebaseManager = FirebaseManager.getInstance();
        auth = firebaseManager.getAuth();
        firestore = firebaseManager.getFirestore();
    }

    public void createGroup(String name, String description, Callback<Group> callback) {
        String cleanName = name == null ? "" : name.trim();
        String cleanDescription = description == null ? "" : description.trim();
        if (!ValidationUtils.isValidName(cleanName) || cleanName.length() > 80) {
            callback.onError("Enter a group name of 1 to 80 characters.");
            return;
        }
        if (cleanDescription.length() > 500) {
            callback.onError("The description must be 500 characters or fewer.");
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before creating a group.");
            return;
        }

        loadProfileName(currentUser, new Callback<String>() {
            @Override
            public void onSuccess(String displayName) {
                findUniqueInviteCode(cleanName, cleanDescription, currentUser,
                        displayName, callback, 0);
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void joinGroup(String inviteCode, Callback<Group> callback) {
        String code = inviteCode == null ? "" : inviteCode.trim().toUpperCase(Locale.ROOT);
        if (!isValidInviteCode(code)) {
            callback.onError("Enter a valid 6-character invite code.");
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before joining a group.");
            return;
        }

        firestore.collection(INVITE_CODES_COLLECTION)
                .document(code)
                .get()
                .addOnSuccessListener(inviteDocument -> {
                    if (!inviteDocument.exists()) {
                        callback.onError("That invite code was not found.");
                        return;
                    }
                    String groupId = inviteDocument.getString("groupId");
                    String groupName = inviteDocument.getString("name");
                    if (!isValidGroupReference(groupId) || !ValidationUtils.isValidName(groupName)) {
                        callback.onError("That invite code is no longer valid.");
                        return;
                    }
                    addMemberToGroup(currentUser, groupId, groupName.trim(), code, callback);
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void setCanSpend(String groupId, String memberUid, boolean canSpend,
                            Callback<Void> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before changing spending permission.");
            return;
        }
        if (!isValidGroupReference(groupId) || !isValidGroupReference(memberUid)) {
            callback.onError("This group member could not be found.");
            return;
        }

        CollectionReference members = firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection("members");
        members.document(currentUser.getUid()).get()
                .addOnSuccessListener(currentMember -> {
                    if (!currentMember.exists()
                            || !Group.ROLE_ADMIN.equals(currentMember.getString("role"))) {
                        callback.onError("Only the group admin can change spending permission.");
                        return;
                    }
                    members.document(memberUid).get().addOnSuccessListener(targetMember -> {
                        if (!targetMember.exists()
                                || !Group.ROLE_MEMBER.equals(targetMember.getString("role"))) {
                            callback.onError("Spending permission can only be changed for members.");
                            return;
                        }
                        members.document(memberUid).update("canSpend", canSpend)
                                .addOnSuccessListener(unused -> callback.onSuccess(null))
                                .addOnFailureListener(exception ->
                                        callback.onError(friendlyMessage(exception)));
                    }).addOnFailureListener(exception ->
                            callback.onError(friendlyMessage(exception)));
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void listenToMyGroups(GroupsListener listener) {
        removeMyGroupsListener();
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            listener.onError("Please log in again to view your groups.");
            return;
        }

        myGroupsRegistration = FirestoreListenerManager.track(firestore.collection(USERS_COLLECTION)
                .document(currentUser.getUid())
                .collection("groups")
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError("Your groups could not be loaded. Please try again.");
                        return;
                    }
                    listener.onGroups(mapGroups(snapshot));
                }));
    }

    public void removeMyGroupsListener() {
        if (myGroupsRegistration != null) {
            FirestoreListenerManager.remove(myGroupsRegistration);
            myGroupsRegistration = null;
        }
    }

    public void getMembers(String groupId, Callback<List<GroupMember>> callback) {
        if (!isValidGroupReference(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again to view group members.");
            return;
        }

        firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection("members")
                .get()
                .addOnSuccessListener(snapshot -> callback.onSuccess(mapMembers(snapshot)))
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public ListenerRegistration listenToMembers(String groupId, MembersListener listener) {
        if (!isValidGroupReference(groupId)) {
            listener.onError("This group could not be found.");
            return null;
        }
        if (auth.getCurrentUser() == null) {
            listener.onError("Please log in again to view group members.");
            return null;
        }

        return FirestoreListenerManager.track(firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection("members")
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError("Group members could not be loaded. Please try again.");
                        return;
                    }
                    listener.onMembers(mapMembers(snapshot));
                }));
    }

    public void getGroup(String groupId, Callback<Group> callback) {
        if (!isValidGroupReference(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }

        firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onError("This group could not be found.");
                        return;
                    }
                    callback.onSuccess(mapGroup(snapshot));
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public static boolean isValidInviteCode(String code) {
        if (code == null || code.length() != INVITE_CODE_LENGTH) {
            return false;
        }
        for (int i = 0; i < code.length(); i++) {
            if (INVITE_CHARACTERS.indexOf(code.charAt(i)) < 0) {
                return false;
            }
        }
        return true;
    }

    private void findUniqueInviteCode(String name, String description, FirebaseUser user,
                                      String displayName, Callback<Group> callback, int attempt) {
        if (attempt >= MAX_INVITE_ATTEMPTS) {
            callback.onError("A unique invite code could not be created. Please try again.");
            return;
        }

        String code = createInviteCode();
        firestore.collection(INVITE_CODES_COLLECTION)
                .document(code)
                .get()
                .addOnSuccessListener(existingCode -> {
                    if (existingCode.exists()) {
                        findUniqueInviteCode(name, description, user, displayName,
                                callback, attempt + 1);
                    } else {
                        writeNewGroup(name, description, user, displayName, code, callback);
                    }
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    private void writeNewGroup(String name, String description, FirebaseUser user,
                               String displayName, String code, Callback<Group> callback) {
        DocumentReference groupReference = firestore.collection(GROUPS_COLLECTION).document();
        DocumentReference memberReference = groupReference.collection("members")
                .document(user.getUid());
        DocumentReference inviteReference = firestore.collection(INVITE_CODES_COLLECTION)
                .document(code);
        DocumentReference userGroupReference = firestore.collection(USERS_COLLECTION)
                .document(user.getUid())
                .collection("groups")
                .document(groupReference.getId());

        Map<String, Object> groupData = new HashMap<>();
        groupData.put("name", name);
        groupData.put("description", description);
        groupData.put("createdBy", user.getUid());
        groupData.put("inviteCode", code);
        groupData.put("currency", "TND");
        groupData.put("createdAt", FieldValue.serverTimestamp());

        Map<String, Object> memberData = memberData(displayName, Group.ROLE_ADMIN);
        Map<String, Object> inviteData = new HashMap<>();
        inviteData.put("groupId", groupReference.getId());
        inviteData.put("name", name);
        Map<String, Object> userGroupData = userGroupData(name, Group.ROLE_ADMIN, code);

        WriteBatch batch = firestore.batch();
        batch.set(groupReference, groupData);
        batch.set(memberReference, memberData);
        batch.set(inviteReference, inviteData);
        batch.set(userGroupReference, userGroupData);
        batch.commit()
                .addOnSuccessListener(unused -> callback.onSuccess(
                        createResult(groupReference.getId(), name, description,
                                user.getUid(), code, Group.ROLE_ADMIN))
                )
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    private void addMemberToGroup(FirebaseUser user, String groupId, String groupName,
                                  String inviteCode, Callback<Group> callback) {
        DocumentReference userGroupReference = firestore.collection(USERS_COLLECTION)
                .document(user.getUid())
                .collection("groups")
                .document(groupId);

        userGroupReference.get()
                .addOnSuccessListener(existingMembership -> {
                    if (existingMembership.exists()) {
                        callback.onError("You are already a member of this group.");
                        return;
                    }
                    loadProfileName(user, new Callback<String>() {
                        @Override
                        public void onSuccess(String displayName) {
                            writeMembership(user, groupId, groupName, displayName, inviteCode, callback);
                        }

                        @Override
                        public void onError(String friendlyMessage) {
                            callback.onError(friendlyMessage);
                        }
                    });
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    private void writeMembership(FirebaseUser user, String groupId, String groupName,
                                 String displayName, String inviteCode, Callback<Group> callback) {
        DocumentReference groupReference = firestore.collection(GROUPS_COLLECTION).document(groupId);
        DocumentReference memberReference = groupReference.collection("members").document(user.getUid());
        DocumentReference userGroupReference = firestore.collection(USERS_COLLECTION)
                .document(user.getUid())
                .collection("groups")
                .document(groupId);

        Map<String, Object> memberData = memberData(displayName, Group.ROLE_MEMBER);
        Map<String, Object> groupIndexData = userGroupData(groupName, Group.ROLE_MEMBER, inviteCode);

        commitMembership(user, groupId, groupName, inviteCode, displayName,
                memberReference, userGroupReference, memberData, groupIndexData, callback, true);
    }

    private void commitMembership(FirebaseUser user, String groupId, String groupName,
                                 String inviteCode, String displayName,
                                 DocumentReference memberReference,
                                 DocumentReference userGroupReference,
                                 Map<String, Object> memberData,
                                 Map<String, Object> groupIndexData,
                                 Callback<Group> callback, boolean includeActivity) {
        WriteBatch batch = firestore.batch();
        batch.set(memberReference, memberData);
        batch.set(userGroupReference, groupIndexData);
        if (includeActivity) {
            activityRepository.addToBatch(batch, groupId, user.getUid(), displayName,
                    ActivityRepository.MEMBER_JOINED,
                    ActivityRepository.limitDescription(displayName + " joined the group"));
        }
        batch.commit().addOnSuccessListener(unused -> callback.onSuccess(
                        createResult(groupId, groupName, "", "", inviteCode, Group.ROLE_MEMBER)))
                .addOnFailureListener(exception -> {
                    if (includeActivity) {
                        commitMembership(user, groupId, groupName, inviteCode, displayName,
                                memberReference, userGroupReference, memberData, groupIndexData,
                                callback, false);
                    } else {
                        callback.onError(friendlyMessage(exception));
                    }
                });
    }

    private void loadProfileName(FirebaseUser user, Callback<String> callback) {
        firestore.collection(USERS_COLLECTION)
                .document(user.getUid())
                .get()
                .addOnSuccessListener(profile -> {
                    String name = profile.getString("name");
                    if (!profile.exists() || !ValidationUtils.isValidName(name)) {
                        callback.onError("Your profile is incomplete. Please sign in again.");
                        return;
                    }
                    callback.onSuccess(name.trim());
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    private String createInviteCode() {
        StringBuilder code = new StringBuilder(INVITE_CODE_LENGTH);
        for (int i = 0; i < INVITE_CODE_LENGTH; i++) {
            code.append(INVITE_CHARACTERS.charAt(secureRandom.nextInt(INVITE_CHARACTERS.length())));
        }
        return code.toString();
    }

    private Map<String, Object> memberData(String displayName, String role) {
        Map<String, Object> data = new HashMap<>();
        data.put("displayName", displayName);
        data.put("role", role);
        data.put("canSpend", Group.ROLE_ADMIN.equals(role));
        data.put("joinedAt", FieldValue.serverTimestamp());
        return data;
    }

    private Map<String, Object> userGroupData(String name, String role, String inviteCode) {
        Map<String, Object> data = new HashMap<>();
        data.put("name", name);
        data.put("role", role);
        data.put("joinedAt", FieldValue.serverTimestamp());
        data.put("inviteCode", inviteCode);
        return data;
    }

    private Group createResult(String id, String name, String description, String createdBy,
                               String inviteCode, String role) {
        Group group = new Group();
        group.setId(id);
        group.setName(name);
        group.setDescription(description);
        group.setCreatedBy(createdBy);
        group.setInviteCode(inviteCode);
        group.setCurrency("TND");
        group.setRole(role);
        return group;
    }

    private List<Group> mapGroups(QuerySnapshot snapshot) {
        List<Group> groups = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            Group group = new Group();
            group.setId(document.getId());
            group.setName(document.getString("name"));
            group.setRole(document.getString("role"));
            group.setJoinedAt(document.getTimestamp("joinedAt"));
            groups.add(group);
        }
        return groups;
    }

    private List<GroupMember> mapMembers(QuerySnapshot snapshot) {
        List<GroupMember> members = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            GroupMember member = new GroupMember();
            member.setUid(document.getId());
            member.setDisplayName(document.getString("displayName"));
            member.setRole(document.getString("role"));
            member.setJoinedAt(document.getTimestamp("joinedAt"));
            member.setCanSpend(Boolean.TRUE.equals(document.getBoolean("canSpend")));
            members.add(member);
        }
        return members;
    }

    private Group mapGroup(DocumentSnapshot document) {
        Group group = new Group();
        group.setId(document.getId());
        group.setName(document.getString("name"));
        group.setDescription(document.getString("description"));
        group.setCreatedBy(document.getString("createdBy"));
        group.setInviteCode(document.getString("inviteCode"));
        group.setCurrency(document.getString("currency"));
        group.setCreatedAt(document.getTimestamp("createdAt"));
        return group;
    }

    private boolean isValidGroupReference(String groupId) {
        return groupId != null && !groupId.trim().isEmpty() && !groupId.contains("/");
    }

    private String friendlyMessage(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "A network error occurred. Check your connection and try again.";
        }
        if (exception instanceof FirebaseTooManyRequestsException) {
            return "Too many requests. Please wait a moment and try again.";
        }
        if (exception instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException firestoreException = (FirebaseFirestoreException) exception;
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return "You do not have permission to access this group.";
            }
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                    || firestoreException.getCode() == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return "A network error occurred. Check your connection and try again.";
            }
        }
        return "The request could not be completed. Please try again.";
    }
}
