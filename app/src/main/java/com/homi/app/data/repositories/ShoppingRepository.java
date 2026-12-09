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
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.WriteBatch;
import com.homi.app.data.firebase.FirebaseManager;
import com.homi.app.data.models.ShoppingItem;
import com.homi.app.utils.FirestoreListenerManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ShoppingRepository {
    private static final String GROUPS_COLLECTION = "groups";
    private static final String ITEMS_COLLECTION = "shoppingItems";
    private static final String USERS_COLLECTION = "users";
    private static final int MAX_BATCH_SIZE = 500;
    private static final int MAX_NAME_LENGTH = 120;

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final ActivityRepository activityRepository = new ActivityRepository();
    private ListenerRegistration itemsRegistration;

    public interface Callback<T> {
        void onSuccess(T result);

        void onError(String friendlyMessage);
    }

    public interface ItemsListener {
        void onItems(List<ShoppingItem> items);

        void onError(String friendlyMessage);
    }

    public ShoppingRepository() {
        FirebaseManager firebaseManager = FirebaseManager.getInstance();
        auth = firebaseManager.getAuth();
        firestore = firebaseManager.getFirestore();
    }

    public void addItem(String groupId, ShoppingItem item, Callback<ShoppingItem> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before adding a shopping item.");
            return;
        }
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        String validationError = validateItem(item);
        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        loadCurrentUserName(currentUser, new Callback<String>() {
            @Override
            public void onSuccess(String displayName) {
                DocumentReference itemReference = itemsCollection(groupId).document();
                Map<String, Object> itemData = new HashMap<>();
                itemData.put("name", item.getName().trim());
                itemData.put("quantity", item.getQuantity());
                itemData.put("unit", item.getUnit());
                itemData.put("addedBy", currentUser.getUid());
                itemData.put("addedByName", displayName);
                itemData.put("isPurchased", false);
                itemData.put("purchasedBy", null);
                itemData.put("purchasedByName", null);
                itemData.put("createdAt", FieldValue.serverTimestamp());
                itemData.put("updatedAt", FieldValue.serverTimestamp());

                itemReference.set(itemData)
                        .addOnSuccessListener(unused -> {
                            item.setId(itemReference.getId());
                            item.setName(item.getName().trim());
                            item.setAddedBy(currentUser.getUid());
                            item.setAddedByName(displayName);
                            item.setPurchased(false);
                            item.setPurchasedBy(null);
                            item.setPurchasedByName(null);
                            activityRepository.logActivity(groupId, ActivityRepository.SHOPPING_ADDED,
                                    ActivityRepository.limitDescription(displayName + " added '"
                                            + item.getName().trim() + "' to shopping"));
                            callback.onSuccess(item);
                        })
                        .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void updateItem(String groupId, ShoppingItem item, Callback<ShoppingItem> callback) {
        if (!isValidItemReference(groupId, item == null ? null : item.getId())) {
            callback.onError("This shopping item could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again before updating a shopping item.");
            return;
        }
        String validationError = validateItem(item);
        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("name", item.getName().trim());
        updates.put("quantity", item.getQuantity());
        updates.put("unit", item.getUnit());
        updates.put("updatedAt", FieldValue.serverTimestamp());
        itemReference(groupId, item.getId()).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(item))
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void markPurchased(String groupId, String itemId, Callback<Void> callback) {
        if (!isValidItemReference(groupId, itemId)) {
            callback.onError("This shopping item could not be found.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before updating a shopping item.");
            return;
        }

        loadCurrentUserName(currentUser, new Callback<String>() {
            @Override
            public void onSuccess(String displayName) {
                Map<String, Object> updates = new HashMap<>();
                updates.put("isPurchased", true);
                updates.put("purchasedBy", currentUser.getUid());
                updates.put("purchasedByName", displayName);
                updates.put("updatedAt", FieldValue.serverTimestamp());
                itemReference(groupId, itemId).update(updates)
                        .addOnSuccessListener(unused -> {
                            activityRepository.logActivity(groupId,
                                    ActivityRepository.SHOPPING_PURCHASED,
                                    displayName + " purchased a shopping item");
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

    public void markNotPurchased(String groupId, String itemId, Callback<Void> callback) {
        if (!isValidItemReference(groupId, itemId)) {
            callback.onError("This shopping item could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again before updating a shopping item.");
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("isPurchased", false);
        updates.put("purchasedBy", null);
        updates.put("purchasedByName", null);
        updates.put("updatedAt", FieldValue.serverTimestamp());
        itemReference(groupId, itemId).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void deleteItem(String groupId, String itemId, Callback<Void> callback) {
        if (!isValidItemReference(groupId, itemId)) {
            callback.onError("This shopping item could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again before deleting a shopping item.");
            return;
        }

        itemReference(groupId, itemId).delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void clearPurchased(String groupId, Callback<Integer> callback) {
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again before clearing purchased items.");
            return;
        }

        itemsCollection(groupId).whereEqualTo("isPurchased", true).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        callback.onSuccess(0);
                        return;
                    }
                    if (snapshot.size() > MAX_BATCH_SIZE) {
                        callback.onError("There are too many purchased items to clear in one batch.");
                        return;
                    }
                    WriteBatch batch = firestore.batch();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        batch.delete(document.getReference());
                    }
                    batch.commit()
                            .addOnSuccessListener(unused -> callback.onSuccess(snapshot.size()))
                            .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void getItem(String groupId, String itemId, Callback<ShoppingItem> callback) {
        if (!isValidItemReference(groupId, itemId)) {
            callback.onError("This shopping item could not be found.");
            return;
        }
        itemReference(groupId, itemId).get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onError("This shopping item could not be found.");
                        return;
                    }
                    callback.onSuccess(mapItem(snapshot));
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void listenToItems(String groupId, ItemsListener listener) {
        removeItemsListener();
        if (!isValidGroupId(groupId)) {
            listener.onError("This group could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            listener.onError("Please log in again to view the shopping list.");
            return;
        }

        itemsRegistration = FirestoreListenerManager.track(itemsCollection(groupId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError("The shopping list could not be loaded. Please try again.");
                        return;
                    }
                    List<ShoppingItem> items = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        items.add(mapItem(document));
                    }
                    listener.onItems(items);
                }));
    }

    public void removeItemsListener() {
        if (itemsRegistration != null) {
            FirestoreListenerManager.remove(itemsRegistration);
            itemsRegistration = null;
        }
    }

    private void loadCurrentUserName(FirebaseUser user, Callback<String> callback) {
        firestore.collection(USERS_COLLECTION).document(user.getUid()).get()
                .addOnSuccessListener(profile -> {
                    String name = profile.getString("name");
                    if (!profile.exists() || name == null || name.trim().isEmpty()) {
                        callback.onError("Your profile is incomplete. Please sign in again.");
                        return;
                    }
                    callback.onSuccess(name.trim());
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    private String validateItem(ShoppingItem item) {
        if (item == null || item.getName() == null || item.getName().trim().isEmpty()) {
            return "Enter a product name.";
        }
        if (item.getName().trim().length() > MAX_NAME_LENGTH) {
            return "Product names must be 120 characters or fewer.";
        }
        if (!Double.isFinite(item.getQuantity()) || item.getQuantity() <= 0) {
            return "Enter a quantity greater than zero.";
        }
        if (!ShoppingItem.isValidUnit(item.getUnit())) {
            return "Choose a valid unit.";
        }
        return null;
    }

    private com.google.firebase.firestore.CollectionReference itemsCollection(String groupId) {
        return firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection(ITEMS_COLLECTION);
    }

    private DocumentReference itemReference(String groupId, String itemId) {
        return itemsCollection(groupId).document(itemId);
    }

    private boolean isValidGroupId(String groupId) {
        return groupId != null && !groupId.trim().isEmpty() && !groupId.contains("/");
    }

    private boolean isValidItemReference(String groupId, String itemId) {
        return isValidGroupId(groupId)
                && itemId != null
                && !itemId.trim().isEmpty()
                && !itemId.contains("/");
    }

    private ShoppingItem mapItem(DocumentSnapshot document) {
        ShoppingItem item = new ShoppingItem();
        item.setId(document.getId());
        item.setName(document.getString("name"));
        Object quantity = document.get("quantity");
        item.setQuantity(quantity instanceof Number ? ((Number) quantity).doubleValue() : 0);
        item.setUnit(document.getString("unit"));
        item.setAddedBy(document.getString("addedBy"));
        item.setAddedByName(document.getString("addedByName"));
        item.setPurchased(Boolean.TRUE.equals(document.getBoolean("isPurchased")));
        item.setPurchasedBy(document.getString("purchasedBy"));
        item.setPurchasedByName(document.getString("purchasedByName"));
        item.setCreatedAt(document.getTimestamp("createdAt"));
        item.setUpdatedAt(document.getTimestamp("updatedAt"));
        return item;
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
                return "You do not have permission to change this shopping list.";
            }
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                    || firestoreException.getCode() == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return "A network error occurred. Check your connection and try again.";
            }
        }
        return "The shopping list could not be saved. Please try again.";
    }
}
