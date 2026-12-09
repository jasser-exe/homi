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
import com.homi.app.data.models.GroupMember;
import com.homi.app.data.models.Task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TaskRepository {
    private static final String GROUPS_COLLECTION = "groups";
    private static final String TASKS_COLLECTION = "tasks";
    private static final int MAX_TITLE_LENGTH = 120;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;

    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;
    private final GroupRepository groupRepository = new GroupRepository();
    private ListenerRegistration tasksRegistration;

    public interface Callback<T> {
        void onSuccess(T result);

        void onError(String friendlyMessage);
    }

    public interface TasksListener {
        void onTasks(List<Task> tasks);

        void onError(String friendlyMessage);
    }

    public TaskRepository() {
        FirebaseManager firebaseManager = FirebaseManager.getInstance();
        auth = firebaseManager.getAuth();
        firestore = firebaseManager.getFirestore();
    }

    public void addTask(String groupId, Task task, Callback<Task> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before adding a task.");
            return;
        }
        if (!isValidGroupId(groupId)) {
            callback.onError("This group could not be found.");
            return;
        }
        String validationError = validateTask(task, false);
        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        task.setTitle(task.getTitle().trim());
        task.setDescription(task.getDescription() == null ? "" : task.getDescription().trim());
        task.setCreatedBy(currentUser.getUid());
        task.setStatus(Task.STATUS_TODO);

        DocumentReference taskReference = firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection(TASKS_COLLECTION)
                .document();
        Map<String, Object> taskData = new HashMap<>();
        taskData.put("title", task.getTitle());
        taskData.put("description", task.getDescription());
        taskData.put("assignedTo", task.getAssignedTo());
        taskData.put("assignedToName", task.getAssignedToName());
        taskData.put("createdBy", currentUser.getUid());
        taskData.put("priority", task.getPriority());
        taskData.put("status", Task.STATUS_TODO);
        taskData.put("dueDate", task.getDueDate());
        taskData.put("createdAt", FieldValue.serverTimestamp());
        taskData.put("updatedAt", FieldValue.serverTimestamp());

        taskReference.set(taskData)
                .addOnSuccessListener(unused -> {
                    task.setId(taskReference.getId());
                    callback.onSuccess(task);
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void updateTask(String groupId, Task task, Callback<Task> callback) {
        if (!isValidTaskReference(groupId, task == null ? null : task.getId())) {
            callback.onError("This task could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again before updating a task.");
            return;
        }
        String validationError = validateTask(task, true);
        if (validationError != null) {
            callback.onError(validationError);
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("title", task.getTitle().trim());
        updates.put("description", task.getDescription() == null ? "" : task.getDescription().trim());
        updates.put("assignedTo", task.getAssignedTo());
        updates.put("assignedToName", task.getAssignedToName());
        updates.put("priority", task.getPriority());
        updates.put("dueDate", task.getDueDate());
        updates.put("updatedAt", FieldValue.serverTimestamp());

        taskReference(groupId, task.getId()).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(task))
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void changeStatus(String groupId, String taskId, String status, Callback<Void> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        if (!isValidStatus(status)) {
            callback.onError("Choose a valid task status.");
            return;
        }
        if (Task.STATUS_COMPLETED.equals(status)) {
            markTaskCompleted(groupId, taskId, callback);
            return;
        }
        if (Task.STATUS_TODO.equals(status)) {
            reopenTask(groupId, taskId, callback);
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again before updating a task.");
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", status);
        updates.put("completedAt", FieldValue.delete());
        updates.put("completedBy", FieldValue.delete());
        updates.put("completedByName", FieldValue.delete());
        updates.put("updatedAt", FieldValue.serverTimestamp());
        taskReference(groupId, taskId).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void markTaskCompleted(String groupId, String taskId, Callback<Void> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again before completing a task.");
            return;
        }

        groupRepository.getMembers(groupId, new GroupRepository.Callback<List<GroupMember>>() {
            @Override
            public void onSuccess(List<GroupMember> members) {
                String memberName = null;
                for (GroupMember member : members) {
                    if (currentUser.getUid().equals(member.getUid())) {
                        memberName = member.getDisplayName();
                        break;
                    }
                }
                if (isBlank(memberName)) {
                    callback.onError("Your group profile could not be found.");
                    return;
                }

                Map<String, Object> updates = new HashMap<>();
                updates.put("status", Task.STATUS_COMPLETED);
                updates.put("completedAt", FieldValue.serverTimestamp());
                updates.put("completedBy", currentUser.getUid());
                updates.put("completedByName", memberName);
                updates.put("updatedAt", FieldValue.serverTimestamp());
                taskReference(groupId, taskId).update(updates)
                        .addOnSuccessListener(unused -> callback.onSuccess(null))
                        .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
            }

            @Override
            public void onError(String friendlyMessage) {
                callback.onError(friendlyMessage);
            }
        });
    }

    public void reopenTask(String groupId, String taskId, Callback<Void> callback) {
        if (!isValidTaskReference(groupId, taskId)) {
            callback.onError("This task could not be found.");
            return;
        }
        if (auth.getCurrentUser() == null) {
            callback.onError("Please log in again before reopening a task.");
            return;
        }

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", Task.STATUS_TODO);
        updates.put("completedAt", FieldValue.delete());
        updates.put("completedBy", FieldValue.delete());
        updates.put("completedByName", FieldValue.delete());
        updates.put("updatedAt", FieldValue.serverTimestamp());
        taskReference(groupId, taskId).update(updates)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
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

        tasksRegistration = firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection(TASKS_COLLECTION)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, exception) -> {
                    if (exception != null) {
                        listener.onError(friendlyMessage(exception));
                        return;
                    }
                    if (snapshot == null) {
                        listener.onError("Tasks could not be loaded. Please try again.");
                        return;
                    }
                    listener.onTasks(mapTasks(snapshot));
                });
    }

    public void removeTasksListener() {
        if (tasksRegistration != null) {
            tasksRegistration.remove();
            tasksRegistration = null;
        }
    }

    private DocumentReference taskReference(String groupId, String taskId) {
        return firestore.collection(GROUPS_COLLECTION)
                .document(groupId)
                .collection(TASKS_COLLECTION)
                .document(taskId);
    }

    private String validateTask(Task task, boolean requireStatus) {
        if (task == null || task.getTitle() == null || task.getTitle().trim().isEmpty()) {
            return "Enter a task title.";
        }
        if (task.getTitle().trim().length() > MAX_TITLE_LENGTH) {
            return "Task titles must be 120 characters or fewer.";
        }
        if (task.getDescription() != null
                && task.getDescription().trim().length() > MAX_DESCRIPTION_LENGTH) {
            return "Task descriptions must be 1000 characters or fewer.";
        }
        if (isBlank(task.getAssignedTo()) || isBlank(task.getAssignedToName())) {
            return "Choose a group member for this task.";
        }
        if (!isValidPriority(task.getPriority())) {
            return "Choose a valid task priority.";
        }
        if (requireStatus && !isValidStatus(task.getStatus())) {
            return "Choose a valid task status.";
        }
        return null;
    }

    private boolean isValidPriority(String priority) {
        return Task.PRIORITY_LOW.equals(priority)
                || Task.PRIORITY_MEDIUM.equals(priority)
                || Task.PRIORITY_HIGH.equals(priority);
    }

    private boolean isValidStatus(String status) {
        return Task.STATUS_TODO.equals(status)
                || Task.STATUS_IN_PROGRESS.equals(status)
                || Task.STATUS_COMPLETED.equals(status);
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
        task.setAssignedTo(document.getString("assignedTo"));
        task.setAssignedToName(document.getString("assignedToName"));
        task.setCreatedBy(document.getString("createdBy"));
        task.setPriority(document.getString("priority"));
        task.setStatus(document.getString("status"));
        task.setDueDate(document.getTimestamp("dueDate"));
        task.setCreatedAt(document.getTimestamp("createdAt"));
        task.setUpdatedAt(document.getTimestamp("updatedAt"));
        task.setCompletedAt(document.getTimestamp("completedAt"));
        task.setCompletedBy(document.getString("completedBy"));
        task.setCompletedByName(document.getString("completedByName"));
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
