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
import com.homi.app.data.models.Task;
import com.homi.app.utils.FirestoreListenerManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TaskRepository {
    private static final String GROUPS_COLLECTION = "groups";
    private static final String TASKS_COLLECTION = "tasks";
    private static final String BUDGET_COLLECTION = "budgetTransactions";
    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final String CLAIM_FAILED = "Someone else already took this task";
    private static final String WRONG_ASSIGNEE = "This task is for someone else";

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final GroupRepository groupRepository = new GroupRepository();
    private final ActivityRepository activityRepository = new ActivityRepository();
    private ListenerRegistration tasksRegistration;

    public interface Callback<T> {
        void onSuccess(T result);
        void onError(String friendlyMessage);
    }

    public void reassignTask(String groupId, String taskId, String newAssignedToOrNull,
                             String name, Callback<Void> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        if (!isValidAssignment(newAssignedToOrNull, name)) {
            callback.onError("Choose a valid group member for this task.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before changing the assignee.");
            return;
        }

        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                GroupMember currentMember = null;
                boolean validAssignee = newAssignedToOrNull == null;
                for (GroupMember member : members) {
                    if (currentUser.getUid().equals(member.getUid())) {
                        currentMember = member;
                    }
                    if (newAssignedToOrNull != null
                            && newAssignedToOrNull.equals(member.getUid())
                            && name.equals(member.getDisplayName())) {
                        validAssignee = true;
                    }
                }
                if (currentMember == null) {
                    callback.onError("Your group profile could not be found.");
                    return;
                }
                if (!validAssignee) {
                    callback.onError("Choose a member of this group.");
                    return;
                }

                GroupMember actor = currentMember;
                DocumentReference reference = taskReference(groupId, taskId);
                firestore.runTransaction(transaction -> {
                    DocumentSnapshot snapshot = transaction.get(reference);
                    if (!snapshot.exists() || !Task.STATUS_TODO.equals(snapshot.getString("status"))) {
                        return "not_todo";
                    }
                    boolean canReassign = currentUser.getUid().equals(snapshot.getString("createdBy"))
                            || Group.ROLE_ADMIN.equals(actor.getRole());
                    if (!canReassign) {
                        return "not_allowed";
                    }
                    transaction.update(reference,
                            "assignedTo", newAssignedToOrNull,
                            "assignedToName", name,
                            "updatedAt", FieldValue.serverTimestamp());
                    return "reassigned";
                }).addOnSuccessListener(result -> {
                    if ("reassigned".equals(result)) {
                        callback.onSuccess(null);
                    } else if ("not_allowed".equals(result)) {
                        callback.onError("Only the task creator or an admin can change its assignee.");
                    } else {
                        callback.onError("Only To Do tasks can be reassigned.");
                    }
                }).addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public interface TasksListener {
        void onTasks(List<Task> tasks);
        void onError(String friendlyMessage);
    }

    private boolean isValidAssignment(String assignedTo, String name) {
        return (assignedTo == null && name == null)
                || (assignedTo != null && !assignedTo.trim().isEmpty()
                && assignedTo.length() <= 128 && name != null
                && !name.trim().isEmpty() && name.length() <= 100);
    }

    public TaskRepository() {
        FirebaseManager firebaseManager = FirebaseManager.getInstance();
        auth = firebaseManager.getAuth();
        firestore = firebaseManager.getFirestore();
    }

    public void createTask(String groupId, Task task, Callback<Task> callback) {
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        String validationError = validateDetails(task);
        if (validationError != null) {
            callback.onError(validationError);
            return;
        }
        if (!isValidAssignment(task.getAssignedTo(), task.getAssignedToName())) {
            callback.onError("Choose a valid group member for this task.");
            return;
        }
        Long estimate = task.getEstimatedAmountInMillimes();
        if (estimate != null && (!task.isPurchase() || estimate <= 0)) {
            callback.onError("Purchase estimates must be positive and belong to purchase tasks.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before creating a task.");
            return;
        }

        withCurrentMember(groupId, new Callback<GroupMember>() {
            @Override
            public void onSuccess(GroupMember member) {
                task.setTitle(task.getTitle().trim());
                task.setDescription(cleanDescription(task.getDescription()));
                task.setCreatedBy(currentUser.getUid());
                task.setCreatedByName(member.getDisplayName());
                task.setStatus(Task.STATUS_TODO);
                task.setClaimedBy(null);
                task.setClaimedByName(null);
                task.setCompletedBy(null);
                task.setCompletedByName(null);
                task.setCompletedAt(null);

                DocumentReference reference = tasksCollection(groupId).document();
                Map<String, Object> data = new HashMap<>();
                data.put("title", task.getTitle());
                data.put("description", task.getDescription());
                data.put("priority", task.getPriority());
                data.put("dueDate", task.getDueDate());
                data.put("status", Task.STATUS_TODO);
                data.put("createdBy", currentUser.getUid());
                data.put("createdByName", member.getDisplayName());
                data.put("assignedTo", task.getAssignedTo());
                data.put("assignedToName", task.getAssignedToName());
                data.put("isPurchase", task.isPurchase());
                data.put("estimatedAmountInMillimes", task.getEstimatedAmountInMillimes());
                data.put("budgetTransactionId", null);
                data.put("claimedBy", null);
                data.put("claimedByName", null);
                data.put("completedBy", null);
                data.put("completedByName", null);
                data.put("completedAt", null);
                data.put("createdAt", FieldValue.serverTimestamp());
                data.put("updatedAt", FieldValue.serverTimestamp());
                reference.set(data)
                        .addOnSuccessListener(unused -> {
                            task.setId(reference.getId());
                            activityRepository.logActivity(groupId, ActivityRepository.TASK_CREATED,
                                    ActivityRepository.limitDescription(member.getDisplayName()
                                            + " created '" + task.getTitle() + "'"));
                            callback.onSuccess(task);
                        })
                        .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void updateTaskDetails(String groupId, Task task, Callback<Task> callback) {
        if (!isValidTaskReference(groupId, task == null ? null : task.getId())) {
            callback.onError("This task could not be found.");
            return;
        }
        String validationError = validateDetails(task);
        if (validationError != null) {
            callback.onError(validationError);
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before editing a task.");
            return;
        }

        withCurrentMember(groupId, new Callback<GroupMember>() {
            @Override
            public void onSuccess(GroupMember member) {
                DocumentReference reference = taskReference(groupId, task.getId());
                reference.get().addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onError("This task could not be found.");
                        return;
                    }
                    boolean canEdit = currentUser.getUid().equals(snapshot.getString("createdBy"))
                            || Group.ROLE_ADMIN.equals(member.getRole());
                    if (!canEdit) {
                        callback.onError("Only the task creator or an admin can edit task details.");
                        return;
                    }
                    if (Task.STATUS_COMPLETED.equals(snapshot.getString("status"))) {
                        callback.onError("Completed tasks can no longer be edited.");
                        return;
                    }

                    Map<String, Object> updates = new HashMap<>();
                    updates.put("title", task.getTitle().trim());
                    updates.put("description", cleanDescription(task.getDescription()));
                    updates.put("priority", task.getPriority());
                    updates.put("dueDate", task.getDueDate());
                    updates.put("updatedAt", FieldValue.serverTimestamp());
                    reference.update(updates)
                            .addOnSuccessListener(unused -> callback.onSuccess(task))
                            .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
                }).addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void claimTask(String groupId, String taskId, Callback<Void> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before taking a task.");
            return;
        }
        withCurrentMember(groupId, new Callback<GroupMember>() {
            @Override
            public void onSuccess(GroupMember member) {
                DocumentReference reference = taskReference(groupId, taskId);
                runClaimTransaction(groupId, taskId, reference, currentUser, member,
                        callback, true);
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void releaseTask(String groupId, String taskId, Callback<Void> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before releasing a task.");
            return;
        }
        withCurrentMember(groupId, new Callback<GroupMember>() {
            @Override
            public void onSuccess(GroupMember member) {
                DocumentReference reference = taskReference(groupId, taskId);
                firestore.runTransaction(transaction -> {
                    DocumentSnapshot snapshot = transaction.get(reference);
                    if (!snapshot.exists()
                            || !Task.STATUS_IN_PROGRESS.equals(snapshot.getString("status"))) {
                        return "not_in_progress";
                    }
                    boolean isClaimer = currentUser.getUid().equals(snapshot.getString("claimedBy"));
                    boolean isAdmin = Group.ROLE_ADMIN.equals(member.getRole());
                    if (!isClaimer && !isAdmin) {
                        return "not_allowed";
                    }
                    transaction.update(reference, "status", Task.STATUS_TODO,
                            "claimedBy", null,
                            "claimedByName", null,
                            "updatedAt", FieldValue.serverTimestamp());
                    return "released";
                }).addOnSuccessListener(result -> {
                    if ("released".equals(result)) {
                        callback.onSuccess(null);
                    } else if ("not_allowed".equals(result)) {
                        callback.onError("Only the member who took this task or an admin can release it.");
                    } else {
                        callback.onError("This task is no longer in progress.");
                    }
                }).addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void completeTask(String groupId, String taskId, Callback<Void> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before completing a task.");
            return;
        }
        withCurrentMember(groupId, new Callback<GroupMember>() {
            @Override
            public void onSuccess(GroupMember member) {
                DocumentReference reference = taskReference(groupId, taskId);
                runCompleteTransaction(groupId, taskId, reference, currentUser, member,
                        callback, true);
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void completePurchaseFromBudget(String groupId, String taskId, long amountInMillimes,
                                           String category, Callback<Void> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        if (amountInMillimes <= 0 || !BudgetTransaction.isSpendingCategory(category)) {
            callback.onError("Enter a valid amount and category.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before completing a task.");
            return;
        }

        withCurrentMember(groupId, new Callback<GroupMember>() {
            @Override
            public void onSuccess(GroupMember member) {
                boolean canSpend = Group.ROLE_ADMIN.equals(member.getRole()) || member.isCanSpend();
                if (!canSpend) {
                    callback.onError("Ask the admin for spending permission.");
                    return;
                }
                new BudgetRepository().getSummary(groupId,
                        new BudgetRepository.Callback<BudgetCalculator.Summary>() {
                            @Override
                            public void onSuccess(BudgetCalculator.Summary summary) {
                                if (amountInMillimes > summary.getRemainingBalance()) {
                                    callback.onError(
                                            "This expense is more than the available budget.");
                                    return;
                                }
                                savePurchaseCompletion(groupId, taskId, currentUser, member,
                                        amountInMillimes, category, callback);
                            }

                            @Override
                            public void onError(String friendlyMessage) {
                                callback.onError(friendlyMessage);
                            }
                        });
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    private void savePurchaseCompletion(String groupId, String taskId, FirebaseUser currentUser,
                                        GroupMember member, long amountInMillimes, String category,
                                        Callback<Void> callback) {
        DocumentReference taskReference = taskReference(groupId, taskId);
        taskReference.get(Source.SERVER).addOnSuccessListener(taskSnapshot -> {
            if (!taskSnapshot.exists()
                    || !Boolean.TRUE.equals(taskSnapshot.getBoolean("isPurchase"))
                    || !Task.STATUS_IN_PROGRESS.equals(taskSnapshot.getString("status"))
                    || !currentUser.getUid().equals(taskSnapshot.getString("claimedBy"))) {
                callback.onError("Only the member who took this purchase task can complete it.");
                return;
            }

            String taskTitle = taskSnapshot.getString("title");
            if (isBlank(taskTitle)) {
                callback.onError("This task could not be found.");
                return;
            }
            DocumentReference transactionReference = firestore.collection(GROUPS_COLLECTION)
                    .document(groupId).collection(BUDGET_COLLECTION).document();
            Timestamp transactionDate = Timestamp.now();
            Map<String, Object> transactionData = new HashMap<>();
            transactionData.put("type", BudgetTransaction.TYPE_SPEND);
            transactionData.put("title", "Task: " + taskTitle);
            transactionData.put("amountInMillimes", amountInMillimes);
            transactionData.put("category", category);
            transactionData.put("date", transactionDate);
            transactionData.put("createdBy", currentUser.getUid());
            transactionData.put("createdByName", member.getDisplayName());
            transactionData.put("taskId", taskId);
            transactionData.put("createdAt", FieldValue.serverTimestamp());

            commitPurchaseCompletion(groupId, taskId, taskTitle, taskReference,
                    transactionReference, transactionData, currentUser, member, callback, true);
        }).addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    private void runClaimTransaction(String groupId, String taskId, DocumentReference reference,
                                     FirebaseUser currentUser, GroupMember member,
                                     Callback<Void> callback, boolean includeActivity) {
        firestore.runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(reference);
            if (!snapshot.exists()
                    || !Task.STATUS_TODO.equals(snapshot.getString("status"))
                    || snapshot.getString("claimedBy") != null) {
                return CLAIM_FAILED;
            }
            String assignedTo = snapshot.getString("assignedTo");
            if (assignedTo != null && !currentUser.getUid().equals(assignedTo)) {
                return WRONG_ASSIGNEE;
            }
            transaction.update(reference, "status", Task.STATUS_IN_PROGRESS,
                    "claimedBy", currentUser.getUid(),
                    "claimedByName", member.getDisplayName(),
                    "updatedAt", FieldValue.serverTimestamp());
            if (includeActivity) {
                String taskTitle = snapshot.getString("title");
                String description = ActivityRepository.limitDescription(
                        member.getDisplayName() + " took '"
                                + (taskTitle == null ? "a task" : taskTitle) + "'");
                activityRepository.addToTransaction(transaction, groupId, currentUser.getUid(),
                        member.getDisplayName(), ActivityRepository.TASK_TAKEN, description);
            }
            return "claimed";
        }).addOnSuccessListener(result -> {
            if (CLAIM_FAILED.equals(result)) {
                callback.onError(CLAIM_FAILED);
            } else if (WRONG_ASSIGNEE.equals(result)) {
                callback.onError(WRONG_ASSIGNEE);
            } else {
                callback.onSuccess(null);
            }
        }).addOnFailureListener(exception -> {
            if (includeActivity) {
                runClaimTransaction(groupId, taskId, reference, currentUser, member,
                        callback, false);
            } else {
                callback.onError(friendlyMessage(exception));
            }
        });
    }

    private void runCompleteTransaction(String groupId, String taskId, DocumentReference reference,
                                        FirebaseUser currentUser, GroupMember member,
                                        Callback<Void> callback, boolean includeActivity) {
        firestore.runTransaction(transaction -> {
            DocumentSnapshot snapshot = transaction.get(reference);
            if (!snapshot.exists()
                    || !Task.STATUS_IN_PROGRESS.equals(snapshot.getString("status"))
                    || !currentUser.getUid().equals(snapshot.getString("claimedBy"))) {
                return "not_claimed";
            }
            transaction.update(reference, "status", Task.STATUS_COMPLETED,
                    "completedBy", currentUser.getUid(),
                    "completedByName", member.getDisplayName(),
                    "completedAt", FieldValue.serverTimestamp(),
                    "updatedAt", FieldValue.serverTimestamp());
            if (includeActivity) {
                String taskTitle = snapshot.getString("title");
                String description = ActivityRepository.limitDescription(
                        member.getDisplayName() + " completed '"
                                + (taskTitle == null ? "a task" : taskTitle) + "'");
                activityRepository.addToTransaction(transaction, groupId, currentUser.getUid(),
                        member.getDisplayName(), ActivityRepository.TASK_COMPLETED, description);
            }
            return "completed";
        }).addOnSuccessListener(result -> {
            if ("completed".equals(result)) {
                callback.onSuccess(null);
            } else {
                callback.onError("Only the member who took this task can mark it as done.");
            }
        }).addOnFailureListener(exception -> {
            if (includeActivity) {
                runCompleteTransaction(groupId, taskId, reference, currentUser, member,
                        callback, false);
            } else {
                callback.onError(friendlyMessage(exception));
            }
        });
    }

    private void commitPurchaseCompletion(String groupId, String taskId, String taskTitle,
                                          DocumentReference taskReference,
                                          DocumentReference transactionReference,
                                          Map<String, Object> transactionData,
                                          FirebaseUser currentUser, GroupMember member,
                                          Callback<Void> callback, boolean includeActivity) {
        com.google.firebase.firestore.WriteBatch batch = firestore.batch();
        batch.update(taskReference,
                "status", Task.STATUS_COMPLETED,
                "completedBy", currentUser.getUid(),
                "completedByName", member.getDisplayName(),
                "completedAt", FieldValue.serverTimestamp(),
                "budgetTransactionId", transactionReference.getId(),
                "updatedAt", FieldValue.serverTimestamp());
        batch.set(transactionReference, transactionData);
        if (includeActivity) {
            String taskDescription = ActivityRepository.limitDescription(
                    member.getDisplayName() + " completed '" + taskTitle + "'");
            String expenseDescription = ActivityRepository.limitDescription(
                    member.getDisplayName() + " added an expense for '" + taskTitle + "'");
            activityRepository.addToBatch(batch, groupId, currentUser.getUid(),
                    member.getDisplayName(), ActivityRepository.TASK_COMPLETED, taskDescription);
            activityRepository.addToBatch(batch, groupId, currentUser.getUid(),
                    member.getDisplayName(), ActivityRepository.EXPENSE_ADDED, expenseDescription);
        }
        batch.commit().addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(exception -> {
                    if (includeActivity) {
                        commitPurchaseCompletion(groupId, taskId, taskTitle, taskReference,
                                transactionReference, transactionData, currentUser, member,
                                callback, false);
                    } else {
                        callback.onError(friendlyMessage(exception));
                    }
                });
    }

    public void getTask(String groupId, String taskId, Callback<Task> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        taskReference(groupId, taskId).get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onError("This task could not be found.");
                        return;
                    }
                    callback.onSuccess(mapTask(snapshot));
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void listenToTasks(String groupId, TasksListener listener) {
        removeTasksListener();
        if (!isValidGroupId(groupId)) {
            listener.onError("This group could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            listener.onError("Please log in again to view tasks.");
            return;
        }
        tasksRegistration = FirestoreListenerManager.track(tasksCollection(groupId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                    } else if (snapshot == null) {
                        listener.onError("Tasks could not be loaded. Please try again.");
                    } else {
                        listener.onTasks(mapTasks(snapshot));
                    }
                }));
    }

    public void removeTasksListener() {
        if (tasksRegistration != null) {
            FirestoreListenerManager.remove(tasksRegistration);
            tasksRegistration = null;
        }
    }

    private void withCurrentMember(String groupId, Callback<GroupMember> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again to continue.");
            return;
        }
        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                for (GroupMember member : members) {
                    if (currentUser.getUid().equals(member.getUid())) {
                        callback.onSuccess(member);
                        return;
                    }
                }
                callback.onError("Your group profile could not be found.");
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    private String validateDetails(Task task) {
        if (task == null || isBlank(task.getTitle())) {
            return "Enter a task title.";
        }
        if (task.getTitle().trim().length() > MAX_TITLE_LENGTH) {
            return "Task titles must be 120 characters or fewer.";
        }
        if (task.getDescription() != null
                && task.getDescription().trim().length() > MAX_DESCRIPTION_LENGTH) {
            return "Task descriptions must be 1000 characters or fewer.";
        }
        if (!isValidPriority(task.getPriority())) {
            return "Choose a valid task priority.";
        }
        return null;
    }

    private String cleanDescription(String description) {
        return description == null ? "" : description.trim();
    }

    private boolean isValidPriority(String priority) {
        return Task.PRIORITY_LOW.equals(priority)
                || Task.PRIORITY_MEDIUM.equals(priority)
                || Task.PRIORITY_HIGH.equals(priority);
    }

    private boolean isValidGroupId(String groupId) {
        return !isBlank(groupId) && !groupId.contains("/");
    }

    private boolean isValidTaskReference(String groupId, String taskId) {
        return isValidGroupId(groupId) && !isBlank(taskId) && !taskId.contains("/");
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    private com.google.firebase.firestore.CollectionReference tasksCollection(String groupId) {
        return firestore.collection(GROUPS_COLLECTION).document(groupId).collection(TASKS_COLLECTION);
    }

    private DocumentReference taskReference(String groupId, String taskId) {
        return tasksCollection(groupId).document(taskId);
    }

    private List<Task> mapTasks(QuerySnapshot snapshot) {
        List<Task> tasks = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            tasks.add(mapTask(document));
        }
        return tasks;
    }

    private Task mapTask(DocumentSnapshot document) {
        Task task = new Task();
        task.setId(document.getId());
        task.setTitle(document.getString("title"));
        task.setDescription(document.getString("description"));
        task.setPriority(document.getString("priority"));
        task.setStatus(document.getString("status"));
        task.setCreatedBy(document.getString("createdBy"));
        task.setCreatedByName(document.getString("createdByName"));
        task.setAssignedTo(document.getString("assignedTo"));
        task.setAssignedToName(document.getString("assignedToName"));
        Boolean isPurchase = document.getBoolean("isPurchase");
        task.setPurchase(Boolean.TRUE.equals(isPurchase));
        task.setEstimatedAmountInMillimes(document.getLong("estimatedAmountInMillimes"));
        task.setBudgetTransactionId(document.getString("budgetTransactionId"));
        task.setClaimedBy(document.getString("claimedBy"));
        task.setClaimedByName(document.getString("claimedByName"));
        task.setCompletedBy(document.getString("completedBy"));
        task.setCompletedByName(document.getString("completedByName"));
        task.setDueDate(document.getTimestamp("dueDate"));
        task.setCompletedAt(document.getTimestamp("completedAt"));
        task.setCreatedAt(document.getTimestamp("createdAt"));
        task.setUpdatedAt(document.getTimestamp("updatedAt"));
        return task;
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
                return "You do not have permission to change this task.";
            }
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                    || firestoreException.getCode() == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return "A network error occurred. Check your connection and try again.";
            }
        }
        return "The task could not be saved. Please try again.";
    }
}
