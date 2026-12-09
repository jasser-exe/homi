package com.homi.app.data.repositories;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QuerySnapshot;
import com.homi.app.data.firebase.FirebaseManager;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.SpendRequest;
import com.homi.app.utils.FirestoreListenerManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SpendRequestRepository {
    private static final String GROUPS_COLLECTION = "groups";
    private static final String MEMBERS_COLLECTION = "members";
    private static final String REQUESTS_COLLECTION = "spendRequests";

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final GroupRepository groupRepository = new GroupRepository();
    private final ActivityRepository activityRepository = new ActivityRepository();
    private ListenerRegistration myRequestRegistration;
    private ListenerRegistration pendingRequestsRegistration;
    private int pendingListenerGeneration;

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(String friendlyMessage);
    }

    public interface MyRequestListener {
        void onRequest(SpendRequest request);
        void onError(String friendlyMessage);
    }

    public interface PendingRequestsListener {
        void onRequests(List<SpendRequest> requests);
        void onError(String friendlyMessage);
    }

    public SpendRequestRepository() {
        FirebaseManager manager = FirebaseManager.getInstance();
        auth = manager.getAuth();
        firestore = manager.getFirestore();
    }

    public void requestPermission(String groupId, Callback<Void> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before requesting permission.");
            return;
        }
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }

        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                GroupMember requester = findMember(members, currentUser.getUid());
                if (requester == null || !Group.ROLE_MEMBER.equals(requester.getRole())) {
                    callback.onError("Only a group member can request spending permission.");
                    return;
                }
                if (requester.isCanSpend()) {
                    callback.onError("You already have permission to spend.");
                    return;
                }
                String name = requester.getDisplayName();
                if (name == null || name.trim().isEmpty()) {
                    callback.onError("Your group profile is missing a display name.");
                    return;
                }

                Map<String, Object> data = new HashMap<>();
                data.put("requesterId", currentUser.getUid());
                data.put("requesterName", name);
                data.put("status", SpendRequest.STATUS_PENDING);
                data.put("decidedBy", null);
                data.put("decidedByName", null);
                data.put("createdAt", FieldValue.serverTimestamp());
                data.put("decidedAt", null);
                requestReference(groupId, currentUser.getUid()).set(data)
                        .addOnSuccessListener(unused -> {
                            activityRepository.logActivity(groupId,
                                    ActivityRepository.PERMISSION_REQUESTED,
                                    ActivityRepository.limitDescription(
                                            name + " requested spending permission"));
                            callback.onSuccess(null);
                        })
                        .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void approve(String groupId, String requesterId, Callback<Void> callback) {
        decide(groupId, requesterId, SpendRequest.STATUS_APPROVED, callback);
    }

    public void decline(String groupId, String requesterId, Callback<Void> callback) {
        decide(groupId, requesterId, SpendRequest.STATUS_DECLINED, callback);
    }

    private void decide(String groupId, String requesterId, String decision,
                        Callback<Void> callback) {
        if (!isValidGroupId(groupId) || !isValidUserId(requesterId)) {
            callback.onError("This permission request could not be found.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before answering a request.");
            return;
        }

        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                GroupMember admin = findMember(members, currentUser.getUid());
                GroupMember requester = findMember(members, requesterId);
                if (admin == null || !Group.ROLE_ADMIN.equals(admin.getRole())) {
                    callback.onError("Only the group admin can answer permission requests.");
                    return;
                }
                if (requester == null || !Group.ROLE_MEMBER.equals(requester.getRole())) {
                    callback.onError("This group member could not be found.");
                    return;
                }
                String adminName = admin.getDisplayName();
                if (adminName == null || adminName.trim().isEmpty()) {
                    callback.onError("Your group profile is missing a display name.");
                    return;
                }

                DocumentReference request = requestReference(groupId, requesterId);
                request.get().addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()
                            || !SpendRequest.STATUS_PENDING.equals(snapshot.getString("status"))) {
                        callback.onError("This request is no longer waiting for an answer.");
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("status", decision);
                    updates.put("decidedBy", currentUser.getUid());
                    updates.put("decidedByName", adminName);
                    updates.put("decidedAt", FieldValue.serverTimestamp());
                    if (SpendRequest.STATUS_APPROVED.equals(decision)) {
                        // Approval and the lasting permission change must succeed together.
                        commitApproval(groupId, request, memberReference(groupId, requesterId),
                                updates, currentUser.getUid(), adminName,
                                requester.getDisplayName(), callback, true);
                    } else {
                        request.update(updates)
                                .addOnSuccessListener(unused -> {
                                    activityRepository.logActivity(groupId,
                                            ActivityRepository.PERMISSION_DECLINED,
                                            ActivityRepository.limitDescription(adminName
                                                    + " declined "
                                                    + requester.getDisplayName()
                                                    + "'s spending permission"));
                                    callback.onSuccess(null);
                                })
                                .addOnFailureListener(exception ->
                                        callback.onError(friendlyMessage(exception)));
                    }
                }).addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    private void commitApproval(String groupId, DocumentReference request,
                                DocumentReference member, Map<String, Object> updates,
                                String actorId, String actorName, String requesterName,
                                Callback<Void> callback, boolean includeActivity) {
        com.google.firebase.firestore.WriteBatch batch = firestore.batch();
        batch.update(request, updates);
        batch.update(member, "canSpend", true);
        if (includeActivity) {
            activityRepository.addToBatch(batch, groupId, actorId, actorName,
                    ActivityRepository.PERMISSION_APPROVED,
                    ActivityRepository.limitDescription(actorName + " approved "
                            + requesterName + "'s spending permission"));
        }
        batch.commit().addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(exception -> {
                    if (includeActivity) {
                        commitApproval(groupId, request, member, updates, actorId, actorName,
                                requesterName, callback, false);
                    } else {
                        callback.onError(friendlyMessage(exception));
                    }
                });
    }

    public void listenToMyRequest(String groupId, String requesterId, MyRequestListener listener) {
        removeMyRequestListener();
        if (!isValidGroupId(groupId) || !isValidUserId(requesterId)) {
            listener.onError("This permission request could not be loaded.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null || !requesterId.equals(currentUser.getUid())) {
            listener.onError("Please log in again to view your request.");
            return;
        }

        myRequestRegistration = FirestoreListenerManager.track(
                requestReference(groupId, requesterId).addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                    } else if (snapshot == null) {
                        listener.onError("Your permission request could not be loaded.");
                    } else {
                        listener.onRequest(snapshot.exists() ? mapRequest(snapshot) : null);
                    }
                }));
    }

    public void listenToPendingRequests(String groupId, PendingRequestsListener listener) {
        removePendingRequestsListener();
        if (!isValidGroupId(groupId)) {
            listener.onError("This group could not be found.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            listener.onError("Please log in again to view permission requests.");
            return;
        }

        int generation = pendingListenerGeneration;
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                if (generation != pendingListenerGeneration) {
                    return;
                }
                GroupMember admin = findMember(members, currentUser.getUid());
                if (admin == null || !Group.ROLE_ADMIN.equals(admin.getRole())) {
                    listener.onError("Only the group admin can view permission requests.");
                    return;
                }
                pendingRequestsRegistration = FirestoreListenerManager.track(
                        requestsCollection(groupId)
                                .whereEqualTo("status", SpendRequest.STATUS_PENDING)
                                .addSnapshotListener((snapshot, exception) -> {
                                    if (exception != null) {
                                        listener.onError(friendlyMessage(exception));
                                    } else if (snapshot == null) {
                                        listener.onError("Permission requests could not be loaded.");
                                    } else {
                                        listener.onRequests(mapRequests(snapshot));
                                    }
                                }));
            }

            @Override
            public void onError(String friendlyMessage) {
                if (generation == pendingListenerGeneration) {
                    listener.onError(friendlyMessage);
                }
            }
        });
    }

    public void removeMyRequestListener() {
        if (myRequestRegistration != null) {
            FirestoreListenerManager.remove(myRequestRegistration);
            myRequestRegistration = null;
        }
    }

    public void removePendingRequestsListener() {
        pendingListenerGeneration++;
        if (pendingRequestsRegistration != null) {
            FirestoreListenerManager.remove(pendingRequestsRegistration);
            pendingRequestsRegistration = null;
        }
    }

    public void removeListeners() {
        removeMyRequestListener();
        removePendingRequestsListener();
    }

    private List<SpendRequest> mapRequests(QuerySnapshot snapshot) {
        List<SpendRequest> requests = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            requests.add(mapRequest(document));
        }
        return requests;
    }

    private SpendRequest mapRequest(DocumentSnapshot document) {
        SpendRequest request = new SpendRequest();
        request.setRequesterId(document.getString("requesterId"));
        request.setRequesterName(document.getString("requesterName"));
        request.setStatus(document.getString("status"));
        request.setDecidedBy(document.getString("decidedBy"));
        request.setDecidedByName(document.getString("decidedByName"));
        request.setCreatedAt(document.getTimestamp("createdAt"));
        request.setDecidedAt(document.getTimestamp("decidedAt"));
        return request;
    }

    private GroupMember findMember(List<GroupMember> members, String uid) {
        for (GroupMember member : members) {
            if (uid.equals(member.getUid())) {
                return member;
            }
        }
        return null;
    }

    private DocumentReference requestReference(String groupId, String requesterId) {
        return requestsCollection(groupId).document(requesterId);
    }

    private DocumentReference memberReference(String groupId, String uid) {
        return firestore.collection(GROUPS_COLLECTION).document(groupId)
                .collection(MEMBERS_COLLECTION).document(uid);
    }

    private com.google.firebase.firestore.CollectionReference requestsCollection(String groupId) {
        return firestore.collection(GROUPS_COLLECTION).document(groupId)
                .collection(REQUESTS_COLLECTION);
    }

    private boolean isValidGroupId(String groupId) {
        return groupId != null && !groupId.trim().isEmpty() && !groupId.contains("/");
    }

    private boolean isValidUserId(String uid) {
        return uid != null && !uid.trim().isEmpty() && !uid.contains("/") && uid.length() <= 128;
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
                return "You do not have permission to change this request.";
            }
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                    || firestoreException.getCode()
                    == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return "A network error occurred. Check your connection and try again.";
            }
        }
        return "The permission request could not be saved. Please try again.";
    }
}
