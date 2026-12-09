package com.homi.app.data.repositories;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;
import com.homi.app.data.firebase.FirebaseManager;
import com.homi.app.data.models.ActivityEntry;
import com.homi.app.utils.FirestoreListenerManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ActivityRepository {
    public static final String TASK_CREATED = "TASK_CREATED";
    public static final String TASK_TAKEN = "TASK_TAKEN";
    public static final String TASK_COMPLETED = "TASK_COMPLETED";
    public static final String SHOPPING_ADDED = "SHOPPING_ADDED";
    public static final String SHOPPING_PURCHASED = "SHOPPING_PURCHASED";
    public static final String FUNDS_ADDED = "FUNDS_ADDED";
    public static final String EXPENSE_ADDED = "EXPENSE_ADDED";
    public static final String PERMISSION_REQUESTED = "PERMISSION_REQUESTED";
    public static final String PERMISSION_APPROVED = "PERMISSION_APPROVED";
    public static final String PERMISSION_DECLINED = "PERMISSION_DECLINED";
    public static final String MEMBER_JOINED = "MEMBER_JOINED";
    public static final int RECENT_ENTRY_LIMIT = 10;
    public static final int MAX_DESCRIPTION_LENGTH = 200;

    private static final String GROUPS_COLLECTION = "groups";
    private static final String ACTIVITY_COLLECTION = "activity";
    private static final Set<String> ALLOWED_ACTIONS = new HashSet<>(Arrays.asList(
            TASK_CREATED, TASK_TAKEN, TASK_COMPLETED, SHOPPING_ADDED, SHOPPING_PURCHASED,
            FUNDS_ADDED, EXPENSE_ADDED, PERMISSION_REQUESTED, PERMISSION_APPROVED,
            PERMISSION_DECLINED, MEMBER_JOINED));

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private ListenerRegistration activityRegistration;

    public interface Callback<T> {
        void onSuccess(T result);

        void onError(String friendlyMessage);
    }

    public interface ActivityListener {
        void onEntries(List<ActivityEntry> entries);

        void onError(String friendlyMessage);
    }

    public ActivityRepository() {
        FirebaseManager manager = FirebaseManager.getInstance();
        auth = manager.getAuth();
        firestore = manager.getFirestore();
    }

    public static String limitDescription(String description) {
        if (description == null) {
            return "";
        }
        String cleanDescription = description.trim();
        if (cleanDescription.length() <= MAX_DESCRIPTION_LENGTH) {
            return cleanDescription;
        }
        return cleanDescription.substring(0, MAX_DESCRIPTION_LENGTH - 3) + "...";
    }

    public void logActivity(String groupId, String actionType, String description) {
        logActivity(groupId, actionType, description, new Callback<Void>() {
            @Override
            public void onSuccess(Void result) {
            }

            @Override
            public void onError(String friendlyMessage) {
                // Activity history is best-effort and must not interrupt the primary action.
            }
        });
    }

    public void logActivity(String groupId, String actionType, String description,
                            Callback<Void> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (!isValidGroupId(groupId) || currentUser == null) {
            callback.onError("Activity could not be recorded. Please sign in and try again.");
            return;
        }
        if (!isValidAction(actionType) || !isValidDescription(description)) {
            callback.onError("Activity details are invalid.");
            return;
        }

        firestore.collection(GROUPS_COLLECTION).document(groupId)
                .collection("members").document(currentUser.getUid()).get()
                .addOnSuccessListener(memberSnapshot -> {
                String actorName = memberSnapshot.getString("displayName");
                if (!memberSnapshot.exists() || !isValidActorName(actorName)) {
                    callback.onError("Your group profile could not be found.");
                    return;
                }
                DocumentReference reference = activityCollection(groupId).document();
                reference.set(activityData(currentUser.getUid(), actorName,
                                actionType, description))
                        .addOnSuccessListener(unused -> callback.onSuccess(null))
                        .addOnFailureListener(exception ->
                                callback.onError(friendlyMessage(exception)));
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public boolean addToBatch(WriteBatch batch, String groupId, String actorId, String actorName,
                             String actionType, String description) {
        Map<String, Object> data = activityDataIfValid(
                actorId, actorName, actionType, description);
        if (batch == null || !isValidGroupId(groupId) || data == null) {
            return false;
        }
        batch.set(activityCollection(groupId).document(), data);
        return true;
    }

    public boolean addToTransaction(Transaction transaction, String groupId, String actorId,
                                    String actorName, String actionType, String description) {
        Map<String, Object> data = activityDataIfValid(
                actorId, actorName, actionType, description);
        if (transaction == null || !isValidGroupId(groupId) || data == null) {
            return false;
        }
        transaction.set(activityCollection(groupId).document(), data);
        return true;
    }

    public void listenToRecentActivity(String groupId, ActivityListener listener) {
        removeListener();
        if (!isValidGroupId(groupId)) {
            listener.onError("This group's activity could not be loaded.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            listener.onError("Please log in again to view group activity.");
            return;
        }
        activityRegistration = FirestoreListenerManager.track(activityCollection(groupId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(RECENT_ENTRY_LIMIT)
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                    } else if (snapshot == null) {
                        listener.onError("Recent activity could not be loaded.");
                    } else {
                        listener.onEntries(mapEntries(snapshot));
                    }
                }));
    }

    public void removeListener() {
        if (activityRegistration != null) {
            FirestoreListenerManager.remove(activityRegistration);
            activityRegistration = null;
        }
    }

    private Map<String, Object> activityData(String actorId, String actorName,
                                             String actionType, String description) {
        Map<String, Object> data = activityDataIfValid(actorId, actorName, actionType, description);
        if (data == null) {
            throw new IllegalArgumentException("Invalid activity entry.");
        }
        return data;
    }

    private Map<String, Object> activityDataIfValid(String actorId, String actorName,
                                                    String actionType, String description) {
        if (actorId == null || actorId.trim().isEmpty() || actorId.length() > 128
                || !isValidActorName(actorName) || !isValidAction(actionType)
                || !isValidDescription(description)) {
            return null;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("actorId", actorId);
        data.put("actorName", actorName.trim());
        data.put("actionType", actionType);
        data.put("description", description.trim());
        data.put("createdAt", FieldValue.serverTimestamp());
        return data;
    }

    private List<ActivityEntry> mapEntries(QuerySnapshot snapshot) {
        List<ActivityEntry> entries = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            ActivityEntry entry = new ActivityEntry();
            entry.setId(document.getId());
            entry.setActorId(document.getString("actorId"));
            entry.setActorName(document.getString("actorName"));
            entry.setActionType(document.getString("actionType"));
            entry.setDescription(document.getString("description"));
            Timestamp createdAt = document.getTimestamp("createdAt");
            entry.setCreatedAt(createdAt);
            entries.add(entry);
        }
        return entries;
    }

    private boolean isValidGroupId(String groupId) {
        return groupId != null && !groupId.trim().isEmpty() && !groupId.contains("/");
    }

    private boolean isValidAction(String actionType) {
        return ALLOWED_ACTIONS.contains(actionType);
    }

    private boolean isValidDescription(String description) {
        return description != null && !description.trim().isEmpty()
                && description.trim().length() <= MAX_DESCRIPTION_LENGTH;
    }

    private boolean isValidActorName(String name) {
        return name != null && !name.trim().isEmpty() && name.trim().length() <= 100;
    }

    private com.google.firebase.firestore.CollectionReference activityCollection(String groupId) {
        return firestore.collection(GROUPS_COLLECTION).document(groupId)
                .collection(ACTIVITY_COLLECTION);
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
                return "You do not have permission to view or record group activity.";
            }
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                    || firestoreException.getCode()
                    == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return "A network error occurred. Check your connection and try again.";
            }
        }
        return "Activity could not be saved. Please try again.";
    }
}
