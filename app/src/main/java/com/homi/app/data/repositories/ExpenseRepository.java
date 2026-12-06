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
import com.google.firebase.firestore.QuerySnapshot;
import com.homi.app.data.firebase.FirebaseManager;
import com.homi.app.data.models.Expense;
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.Settlement;
import com.homi.app.utils.CurrencyUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ExpenseRepository {
    private static final String GROUPS_COLLECTION = "groups";
    private static final String EXPENSES_COLLECTION = "expenses";
    private static final String SETTLEMENTS_COLLECTION = "settlements";
    private static final int MAX_TITLE_LENGTH = 160;

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final GroupRepository groupRepository = new GroupRepository();
    private ListenerRegistration expensesRegistration;
    private ListenerRegistration settlementsRegistration;

    public interface Callback<T> {
        void onSuccess(T result);

        void onError(String friendlyMessage);
    }

    public interface ExpensesListener {
        void onExpenses(List<Expense> expenses);

        void onError(String friendlyMessage);
    }

    public interface SettlementsListener {
        void onSettlements(List<Settlement> settlements);

        void onError(String friendlyMessage);
    }

    public ExpenseRepository() {
        FirebaseManager firebaseManager = FirebaseManager.getInstance();
        auth = firebaseManager.getAuth();
        firestore = firebaseManager.getFirestore();
    }

    public void addExpense(String groupId, Expense expense, Callback<Expense> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before adding an expense.");
            return;
        }
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        String validationError = validateExpense(expense);
        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                Map<String, String> memberNames = memberNames(members);
                if (!memberNames.containsKey(currentUser.getUid())) {
                    callback.onError("You must be a group member to add an expense.");
                    return;
                }
                String payerName = memberNames.get(expense.getPaidBy());
                if (payerName == null) {
                    callback.onError("Choose a group member who paid for this expense.");
                    return;
                }
                for (String participantUid : expense.getParticipants()) {
                    if (!memberNames.containsKey(participantUid)) {
                        callback.onError("All participants must belong to this group.");
                        return;
                    }
                }

                DocumentReference expenseReference = expensesCollection(groupId).document();
                expense.setId(expenseReference.getId());
                expense.setPaidByName(payerName);
                expense.setCreatedBy(currentUser.getUid());
                Map<String, Object> expenseData = new HashMap<>();
                expenseData.put("title", expense.getTitle().trim());
                expenseData.put("amountInMillimes", expense.getAmountInMillimes());
                expenseData.put("category", expense.getCategory());
                expenseData.put("paidBy", expense.getPaidBy());
                expenseData.put("paidByName", payerName);
                expenseData.put("participants", new ArrayList<>(expense.getParticipants()));
                expenseData.put("shares", new HashMap<>(expense.getShares()));
                expenseData.put("date", expense.getDate());
                expenseData.put("createdAt", FieldValue.serverTimestamp());
                expenseData.put("createdBy", currentUser.getUid());
                expenseReference.set(expenseData)
                        .addOnSuccessListener(unused -> callback.onSuccess(expense))
                        .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void deleteExpense(String groupId, String expenseId, Callback<Void> callback) {
        if (!isValidExpenseReference(groupId, expenseId)) {
            callback.onError("This expense could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again before deleting an expense.");
            return;
        }

        expenseReference(groupId, expenseId).delete()
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void getExpense(String groupId, String expenseId, Callback<Expense> callback) {
        if (!isValidExpenseReference(groupId, expenseId)) {
            callback.onError("This expense could not be found.");
            return;
        }
        expenseReference(groupId, expenseId).get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onError("This expense could not be found.");
                        return;
                    }
                    try {
                        callback.onSuccess(mapExpense(snapshot));
                    } catch (IllegalArgumentException exception) {
                        callback.onError("This expense has invalid saved data.");
                    }
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void addSettlement(String groupId, Settlement settlement, Callback<Settlement> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before recording a settlement.");
            return;
        }
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        String validationError = validateSettlement(settlement);
        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                Set<String> memberUids = memberUids(members);
                if (!memberUids.contains(currentUser.getUid())) {
                    callback.onError("You must be a group member to record a settlement.");
                    return;
                }
                if (!memberUids.contains(settlement.getFromUser())
                        || !memberUids.contains(settlement.getToUser())) {
                    callback.onError("Both people in a settlement must belong to this group.");
                    return;
                }

                DocumentReference settlementReference = settlementsCollection(groupId).document();
                settlement.setId(settlementReference.getId());
                settlement.setCreatedBy(currentUser.getUid());
                Map<String, Object> settlementData = new HashMap<>();
                settlementData.put("fromUser", settlement.getFromUser());
                settlementData.put("toUser", settlement.getToUser());
                settlementData.put("amountInMillimes", settlement.getAmountInMillimes());
                settlementData.put("createdAt", FieldValue.serverTimestamp());
                settlementData.put("createdBy", currentUser.getUid());
                settlementReference.set(settlementData)
                        .addOnSuccessListener(unused -> callback.onSuccess(settlement))
                        .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void listenToExpenses(String groupId, ExpensesListener listener) {
        removeExpensesListener();
        if (!isValidGroupId(groupId)) {
            listener.onError("This group could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            listener.onError("Please log in again to view expenses.");
            return;
        }

        expensesRegistration = expensesCollection(groupId)
                .orderBy("date", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError("Expenses could not be loaded. Please try again.");
                        return;
                    }
                    try {
                        listener.onExpenses(mapExpenses(snapshot));
                    } catch (IllegalArgumentException invalidData) {
                        listener.onError("An expense has invalid saved data.");
                    }
                });
    }

    public void listenToSettlements(String groupId, SettlementsListener listener) {
        removeSettlementsListener();
        if (!isValidGroupId(groupId)) {
            listener.onError("This group could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            listener.onError("Please log in again to view settlements.");
            return;
        }

        settlementsRegistration = settlementsCollection(groupId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError("Settlements could not be loaded. Please try again.");
                        return;
                    }
                    try {
                        listener.onSettlements(mapSettlements(snapshot));
                    } catch (IllegalArgumentException invalidData) {
                        listener.onError("A settlement has invalid saved data.");
                    }
                });
    }

    public void removeExpensesListener() {
        if (expensesRegistration != null) {
            expensesRegistration.remove();
            expensesRegistration = null;
        }
    }

    public void removeSettlementsListener() {
        if (settlementsRegistration != null) {
            settlementsRegistration.remove();
            settlementsRegistration = null;
        }
    }

    public static Map<String, Long> calculateBalances(List<Expense> expenses,
                                                       List<Settlement> settlements) {
        // Positive balances are owed to a member; negative balances are owed by a member.
        Map<String, Long> balances = new HashMap<>();
        if (expenses != null) {
            for (Expense expense : expenses) {
                if (expense.getAmountInMillimes() <= 0
                        || expense.getParticipants().isEmpty()
                        || !expense.getShares().keySet()
                                .equals(new HashSet<>(expense.getParticipants()))) {
                    throw new IllegalArgumentException("An expense has inconsistent shares.");
                }
                long shareTotal = 0;
                addBalance(balances, expense.getPaidBy(), expense.getAmountInMillimes());
                for (Map.Entry<String, Long> share : expense.getShares().entrySet()) {
                    if (share.getValue() == null || share.getValue() < 0) {
                        throw new IllegalArgumentException("An expense has an invalid share.");
                    }
                    shareTotal = Math.addExact(shareTotal, share.getValue());
                    addBalance(balances, share.getKey(), Math.negateExact(share.getValue()));
                }
                if (shareTotal != expense.getAmountInMillimes()) {
                    throw new IllegalArgumentException("An expense's shares do not match its total.");
                }
            }
        }
        if (settlements != null) {
            for (Settlement settlement : settlements) {
                if (settlement.getAmountInMillimes() <= 0
                        || settlement.getFromUser() == null
                        || settlement.getToUser() == null
                        || settlement.getFromUser().equals(settlement.getToUser())) {
                    throw new IllegalArgumentException("A settlement has invalid data.");
                }
                addBalance(balances, settlement.getFromUser(), settlement.getAmountInMillimes());
                addBalance(balances, settlement.getToUser(),
                        Math.negateExact(settlement.getAmountInMillimes()));
            }
        }
        return balances;
    }

    private static void addBalance(Map<String, Long> balances, String userId, long change) {
        if (userId == null || userId.trim().isEmpty()) {
            throw new IllegalArgumentException("A balance entry is missing its member ID.");
        }
        balances.put(userId, Math.addExact(balances.getOrDefault(userId, 0L), change));
    }

    private String validateExpense(Expense expense) {
        if (expense == null || isBlank(expense.getTitle())) {
            return "Enter an expense description.";
        }
        if (expense.getTitle().trim().length() > MAX_TITLE_LENGTH) {
            return "Expense descriptions must be 160 characters or fewer.";
        }
        if (expense.getAmountInMillimes() <= 0) {
            return "Enter an amount greater than zero.";
        }
        if (!isValidCategory(expense.getCategory())) {
            return "Choose an expense category.";
        }
        if (isBlank(expense.getPaidBy())) {
            return "Choose who paid for this expense.";
        }
        if (expense.getDate() == null) {
            return "Choose the expense date.";
        }
        List<String> participants = expense.getParticipants();
        Map<String, Long> shares = expense.getShares();
        if (participants == null || participants.isEmpty() || shares == null
                || shares.size() != participants.size()) {
            return "Choose at least one participant.";
        }
        Set<String> participantUids = new HashSet<>(participants);
        if (participantUids.size() != participants.size() || !participantUids.equals(shares.keySet())) {
            return "Expense shares must match the selected participants.";
        }
        long totalShares = 0;
        try {
            for (Long share : shares.values()) {
                if (share == null || share < 0) {
                    return "Expense shares must not be negative.";
                }
                totalShares = Math.addExact(totalShares, share);
            }
        } catch (ArithmeticException exception) {
            return "The expense amount is too large.";
        }
        if (totalShares != expense.getAmountInMillimes()) {
            return "Expense shares must add up to the total amount.";
        }
        return null;
    }

    private String validateSettlement(Settlement settlement) {
        if (settlement == null || isBlank(settlement.getFromUser())
                || isBlank(settlement.getToUser())) {
            return "Choose who paid and who received the settlement.";
        }
        if (settlement.getFromUser().equals(settlement.getToUser())) {
            return "Choose two different group members.";
        }
        if (settlement.getAmountInMillimes() <= 0) {
            return "Enter an amount greater than zero.";
        }
        return null;
    }

    private boolean isValidCategory(String category) {
        return Expense.CATEGORY_GROCERIES.equals(category)
                || Expense.CATEGORY_BILLS.equals(category)
                || Expense.CATEGORY_TRANSPORT.equals(category)
                || Expense.CATEGORY_RENT.equals(category)
                || Expense.CATEGORY_HOUSEHOLD.equals(category)
                || Expense.CATEGORY_ENTERTAINMENT.equals(category)
                || Expense.CATEGORY_OTHER.equals(category);
    }

    private Map<String, String> memberNames(List<GroupMember> members) {
        Map<String, String> names = new HashMap<>();
        for (GroupMember member : members) {
            if (!isBlank(member.getUid()) && !isBlank(member.getDisplayName())) {
                names.put(member.getUid(), member.getDisplayName());
            }
        }
        return names;
    }

    private Set<String> memberUids(List<GroupMember> members) {
        Set<String> uids = new HashSet<>();
        for (GroupMember member : members) {
            if (!isBlank(member.getUid())) {
                uids.add(member.getUid());
            }
        }
        return uids;
    }

    private List<Expense> mapExpenses(QuerySnapshot snapshot) {
        List<Expense> expenses = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            expenses.add(mapExpense(document));
        }
        return expenses;
    }

    private Expense mapExpense(DocumentSnapshot document) {
        Expense expense = new Expense();
        expense.setId(document.getId());
        expense.setTitle(document.getString("title"));
        expense.setAmountInMillimes(requireInteger(document.get("amountInMillimes")));
        expense.setCategory(document.getString("category"));
        expense.setPaidBy(document.getString("paidBy"));
        expense.setPaidByName(document.getString("paidByName"));
        expense.setParticipants(readStringList(document.get("participants")));
        expense.setShares(readShares(document.get("shares")));
        expense.setDate(document.getTimestamp("date"));
        expense.setCreatedAt(document.getTimestamp("createdAt"));
        expense.setCreatedBy(document.getString("createdBy"));
        return expense;
    }

    private List<Settlement> mapSettlements(QuerySnapshot snapshot) {
        List<Settlement> settlements = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            Settlement settlement = new Settlement();
            settlement.setId(document.getId());
            settlement.setFromUser(document.getString("fromUser"));
            settlement.setToUser(document.getString("toUser"));
            settlement.setAmountInMillimes(requireInteger(document.get("amountInMillimes")));
            settlement.setCreatedAt(document.getTimestamp("createdAt"));
            settlement.setCreatedBy(document.getString("createdBy"));
            settlements.add(settlement);
        }
        return settlements;
    }

    private long requireInteger(Object value) {
        if (value instanceof Long || value instanceof Integer) {
            return ((Number) value).longValue();
        }
        throw new IllegalArgumentException("Expected an integer money amount.");
    }

    private List<String> readStringList(Object value) {
        if (!(value instanceof List<?>)) {
            throw new IllegalArgumentException("Expected a list of member IDs.");
        }
        List<String> result = new ArrayList<>();
        for (Object item : (List<?>) value) {
            if (!(item instanceof String)) {
                throw new IllegalArgumentException("Expected a list of member IDs.");
            }
            result.add((String) item);
        }
        return result;
    }

    private Map<String, Long> readShares(Object value) {
        if (!(value instanceof Map<?, ?>)) {
            throw new IllegalArgumentException("Expected a map of expense shares.");
        }
        Map<String, Long> result = new HashMap<>();
        for (Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
            if (!(entry.getKey() instanceof String)) {
                throw new IllegalArgumentException("Invalid expense share member.");
            }
            result.put((String) entry.getKey(), requireInteger(entry.getValue()));
        }
        return result;
    }

    private com.google.firebase.firestore.CollectionReference expensesCollection(String groupId) {
        return firestore.collection(GROUPS_COLLECTION).document(groupId)
                .collection(EXPENSES_COLLECTION);
    }

    private com.google.firebase.firestore.CollectionReference settlementsCollection(String groupId) {
        return firestore.collection(GROUPS_COLLECTION).document(groupId)
                .collection(SETTLEMENTS_COLLECTION);
    }

    private DocumentReference expenseReference(String groupId, String expenseId) {
        return expensesCollection(groupId).document(expenseId);
    }

    private boolean isValidGroupId(String groupId) {
        return !isBlank(groupId) && !groupId.contains("/");
    }

    private boolean isValidExpenseReference(String groupId, String expenseId) {
        return isValidGroupId(groupId) && !isBlank(expenseId) && !expenseId.contains("/");
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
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
                return "You do not have permission to change these group expenses.";
            }
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                    || firestoreException.getCode() == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return "A network error occurred. Check your connection and try again.";
            }
        }
        return "The expense request could not be completed. Please try again.";
    }
}
