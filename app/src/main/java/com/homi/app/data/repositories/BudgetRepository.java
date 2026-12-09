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
import com.google.firebase.firestore.Source;
import com.homi.app.data.firebase.FirebaseManager;
import com.homi.app.data.models.BudgetTransaction;
import com.homi.app.data.models.Group;
import com.homi.app.data.models.GroupMember;
import com.homi.app.utils.FirestoreListenerManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BudgetRepository {
    private static final String GROUPS_COLLECTION = "groups";
    private static final String BUDGET_COLLECTION = "budgetTransactions";
    private static final int MAX_TITLE_LENGTH = 160;

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final GroupRepository groupRepository = new GroupRepository();
    private final ActivityRepository activityRepository = new ActivityRepository();
    private ListenerRegistration transactionsRegistration;

    public interface Callback<T> {
        void onSuccess(T result);

        void onError(String friendlyMessage);
    }

    public interface TransactionsListener {
        void onTransactions(List<BudgetTransaction> transactions);

        void onError(String friendlyMessage);
    }

    public BudgetRepository() {
        FirebaseManager firebaseManager = FirebaseManager.getInstance();
        auth = firebaseManager.getAuth();
        firestore = firebaseManager.getFirestore();
    }

    public void addDeposit(String groupId, String title, long amountInMillimes, Timestamp date,
                           Callback<BudgetTransaction> callback) {
        saveTransaction(groupId, BudgetTransaction.TYPE_DEPOSIT, title, amountInMillimes,
                BudgetTransaction.CATEGORY_FUNDS, date, callback);
    }

    public void addSpending(String groupId, String title, long amountInMillimes, String category,
                            Timestamp date, Callback<BudgetTransaction> callback) {
        saveTransaction(groupId, BudgetTransaction.TYPE_SPEND, title, amountInMillimes,
                category, date, callback);
    }

    public void getSummary(String groupId, Callback<BudgetCalculator.Summary> callback) {
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again to view the group budget.");
            return;
        }
        budgetCollection(groupId).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    try {
                        callback.onSuccess(BudgetCalculator.calculate(mapTransactions(snapshot)));
                    } catch (ArithmeticException | IllegalArgumentException exception) {
                        callback.onError("The current budget could not be calculated.");
                    }
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void listenToTransactions(String groupId, TransactionsListener listener) {
        removeTransactionsListener();
        if (!isValidGroupId(groupId)) {
            listener.onError("This group could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            listener.onError("Please log in again to view the group budget.");
            return;
        }

        transactionsRegistration = FirestoreListenerManager.track(budgetCollection(groupId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError("The budget history could not be loaded.");
                        return;
                    }
                    try {
                        listener.onTransactions(mapTransactions(snapshot));
                    } catch (IllegalArgumentException exceptionWhileMapping) {
                        listener.onError("The budget history contains invalid data.");
                    }
                }));
    }

    public void removeTransactionsListener() {
        if (transactionsRegistration != null) {
            FirestoreListenerManager.remove(transactionsRegistration);
            transactionsRegistration = null;
        }
    }

    private void saveTransaction(String groupId, String type, String title, long amountInMillimes,
                                 String category, Timestamp date,
                                 Callback<BudgetTransaction> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before recording a budget transaction.");
            return;
        }
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        String cleanTitle = title == null ? "" : title.trim();
        if (cleanTitle.isEmpty() || cleanTitle.length() > MAX_TITLE_LENGTH) {
            callback.onError("Enter a description of 1 to 160 characters.");
            return;
        }
        if (amountInMillimes <= 0) {
            callback.onError("Enter an amount greater than zero.");
            return;
        }
        if (date == null) {
            callback.onError("Choose a transaction date.");
            return;
        }
        if (!isValidTypeAndCategory(type, category)) {
            callback.onError("Choose a valid budget transaction category.");
            return;
        }

        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                GroupMember currentMember = findMember(members, currentUser.getUid());
                if (currentMember == null) {
                    callback.onError("You must be a group member to use this budget.");
                    return;
                }
                String memberName = currentMember.getDisplayName();
                if (memberName == null || memberName.trim().isEmpty()) {
                    callback.onError("Your group profile is missing a display name.");
                    return;
                }
                boolean isAdmin = Group.ROLE_ADMIN.equals(currentMember.getRole());
                boolean isMember = Group.ROLE_MEMBER.equals(currentMember.getRole());
                if (!isAdmin && !isMember) {
                    callback.onError("You do not have permission to use this budget.");
                    return;
                }
                if (BudgetTransaction.TYPE_DEPOSIT.equals(type) && !isAdmin) {
                    callback.onError("Only the group admin can add funds.");
                    return;
                }
                if (BudgetTransaction.TYPE_SPEND.equals(type)
                        && !isAdmin && !currentMember.isCanSpend()) {
                    callback.onError("Ask the admin for spending permission.");
                    return;
                }

                BudgetTransaction transaction = new BudgetTransaction();
                transaction.setType(type);
                transaction.setTitle(cleanTitle);
                transaction.setAmountInMillimes(amountInMillimes);
                transaction.setCategory(category);
                transaction.setDate(date);
                transaction.setCreatedBy(currentUser.getUid());
                transaction.setCreatedByName(memberName.trim());
                if (BudgetTransaction.TYPE_SPEND.equals(type)) {
                    checkBalanceThenWrite(groupId, transaction, callback);
                } else {
                    writeTransaction(groupId, transaction, callback);
                }
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    private void checkBalanceThenWrite(String groupId, BudgetTransaction transaction,
                                       Callback<BudgetTransaction> callback) {
        // Check the server history before spending; rules cannot calculate this total.
        budgetCollection(groupId).get(Source.SERVER)
                .addOnSuccessListener(snapshot -> {
                    try {
                        BudgetCalculator.Summary summary =
                                BudgetCalculator.calculate(mapTransactions(snapshot));
                        if (transaction.getAmountInMillimes() > summary.getRemainingBalance()) {
                            callback.onError("This expense is more than the remaining budget.");
                            return;
                        }
                        writeTransaction(groupId, transaction, callback);
                    } catch (ArithmeticException | IllegalArgumentException exception) {
                        callback.onError("The current budget could not be calculated.");
                    }
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    private void writeTransaction(String groupId, BudgetTransaction transaction,
                                  Callback<BudgetTransaction> callback) {
        DocumentReference reference = budgetCollection(groupId).document();
        Map<String, Object> data = new HashMap<>();
        data.put("type", transaction.getType());
        data.put("title", transaction.getTitle());
        data.put("amountInMillimes", transaction.getAmountInMillimes());
        data.put("category", transaction.getCategory());
        data.put("date", transaction.getDate());
        data.put("createdBy", transaction.getCreatedBy());
        data.put("createdByName", transaction.getCreatedByName());
        if (transaction.getTaskId() != null) {
            data.put("taskId", transaction.getTaskId());
        }
        data.put("createdAt", FieldValue.serverTimestamp());

        reference.set(data)
                .addOnSuccessListener(unused -> {
                    transaction.setId(reference.getId());
                    boolean deposit = BudgetTransaction.TYPE_DEPOSIT.equals(transaction.getType());
                    String description = ActivityRepository.limitDescription(
                            transaction.getCreatedByName()
                                    + (deposit ? " added funds: '" : " recorded expense: '")
                                    + transaction.getTitle() + "'");
                    activityRepository.logActivity(groupId,
                            deposit ? ActivityRepository.FUNDS_ADDED
                                    : ActivityRepository.EXPENSE_ADDED,
                            description);
                    callback.onSuccess(transaction);
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    private List<BudgetTransaction> mapTransactions(QuerySnapshot snapshot) {
        List<BudgetTransaction> transactions = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            Long amount = document.getLong("amountInMillimes");
            if (amount == null) {
                throw new IllegalArgumentException("Invalid budget amount.");
            }
            BudgetTransaction transaction = new BudgetTransaction();
            transaction.setId(document.getId());
            transaction.setType(document.getString("type"));
            transaction.setTitle(document.getString("title"));
            transaction.setAmountInMillimes(amount);
            transaction.setCategory(document.getString("category"));
            transaction.setDate(document.getTimestamp("date"));
            transaction.setCreatedBy(document.getString("createdBy"));
            transaction.setCreatedByName(document.getString("createdByName"));
            transaction.setTaskId(document.getString("taskId"));
            transaction.setCreatedAt(document.getTimestamp("createdAt"));
            transactions.add(transaction);
        }
        return transactions;
    }

    private GroupMember findMember(List<GroupMember> members, String uid) {
        for (GroupMember member : members) {
            if (uid.equals(member.getUid())) {
                return member;
            }
        }
        return null;
    }

    private boolean isValidTypeAndCategory(String type, String category) {
        return BudgetTransaction.TYPE_DEPOSIT.equals(type)
                ? BudgetTransaction.CATEGORY_FUNDS.equals(category)
                : BudgetTransaction.TYPE_SPEND.equals(type)
                && BudgetTransaction.isSpendingCategory(category);
    }

    private boolean isValidGroupId(String groupId) {
        return groupId != null && !groupId.trim().isEmpty() && !groupId.contains("/");
    }

    private com.google.firebase.firestore.CollectionReference budgetCollection(String groupId) {
        return firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection(BUDGET_COLLECTION);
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
                return "You do not have permission to change this budget.";
            }
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                    || firestoreException.getCode()
                    == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return "A network error occurred. Check your connection and try again.";
            }
        }
        return "The budget transaction could not be saved. Please try again.";
    }
}
