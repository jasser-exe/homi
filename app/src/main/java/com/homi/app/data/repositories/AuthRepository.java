package com.homi.app.data.repositories;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.homi.app.data.firebase.FirebaseManager;
import com.homi.app.utils.FirestoreListenerManager;

import java.util.HashMap;
import java.util.Map;

public class AuthRepository {
    private final FirebaseAuth auth;
    private final FirebaseFirestore firestore;

    public interface Callback {
        void onSuccess();

        void onError(String friendlyMessage);
    }

    public interface ProfileCallback {
        void onSuccess(String name, String email);

        void onError(String friendlyMessage);
    }

    public AuthRepository() {
        FirebaseManager firebaseManager = FirebaseManager.getInstance();
        auth = firebaseManager.getAuth();
        firestore = firebaseManager.getFirestore();
    }

    public void register(String name, String email, String password, Callback callback) {
        auth.createUserWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> {
                    FirebaseUser user = result.getUser();
                    if (user == null) {
                        callback.onError("Your account could not be created. Please try again.");
                        return;
                    }

                    UserProfileChangeRequest profile = new UserProfileChangeRequest.Builder()
                            .setDisplayName(name.trim())
                            .build();
                    user.updateProfile(profile)
                            .addOnSuccessListener(unused -> saveUserProfile(user, name, email, callback))
                            .addOnFailureListener(exception -> {
                                auth.signOut();
                                callback.onError(friendlyMessage(exception));
                            });
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void login(String email, String password, Callback callback) {
        auth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener(result -> callback.onSuccess())
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public void sendPasswordReset(String email, Callback callback) {
        auth.sendPasswordResetEmail(email.trim())
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(exception -> {
                    if (exception instanceof FirebaseAuthInvalidUserException) {
                        callback.onError("No account was found with that email.");
                    } else {
                        callback.onError(friendlyMessage(exception));
                    }
                });
    }

    public void logout() {
        FirestoreListenerManager.removeAll();
        auth.signOut();
    }

    public void loadCurrentUserProfile(ProfileCallback callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onError("Please log in again to view your profile.");
            return;
        }

        firestore.collection("users")
                .document(currentUser.getUid())
                .get()
                .addOnSuccessListener(profile -> {
                    String name = profile.getString("name");
                    if (name == null || name.trim().isEmpty()) {
                        name = currentUser.getDisplayName();
                    }
                    String email = profile.getString("email");
                    if (email == null || email.trim().isEmpty()) {
                        email = currentUser.getEmail();
                    }
                    callback.onSuccess(name == null ? "" : name.trim(),
                            email == null ? "" : email.trim());
                })
                .addOnFailureListener(exception -> callback.onError(friendlyMessage(exception)));
    }

    public FirebaseUser getCurrentUser() {
        return auth.getCurrentUser();
    }

    public boolean isLoggedIn() {
        return getCurrentUser() != null;
    }

    private void saveUserProfile(FirebaseUser user, String name, String email, Callback callback) {
        Map<String, Object> profileData = new HashMap<>();
        profileData.put("name", name.trim());
        profileData.put("email", email.trim());
        profileData.put("photoUrl", null);
        profileData.put("createdAt", FieldValue.serverTimestamp());

        firestore.collection("users")
                .document(user.getUid())
                .set(profileData)
                .addOnSuccessListener(unused -> callback.onSuccess())
                .addOnFailureListener(exception -> {
                    auth.signOut();
                    callback.onError(profileSaveFailure(exception));
                });
    }

    private String profileSaveFailure(Exception exception) {
        if (exception instanceof FirebaseNetworkException
                || (exception instanceof FirebaseFirestoreException
                && (((FirebaseFirestoreException) exception).getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                || ((FirebaseFirestoreException) exception).getCode() == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED))) {
            return "Your account was created, but its profile could not be saved because of a network error. Please sign in again.";
        }
        return "Your account was created, but its profile could not be saved. Please sign in again.";
    }

    private String friendlyMessage(Exception exception) {
        if (exception instanceof FirebaseNetworkException) {
            return "A network error occurred. Check your connection and try again.";
        }
        if (exception instanceof FirebaseTooManyRequestsException) {
            return "Too many attempts. Please wait a moment and try again.";
        }
        if (exception instanceof FirebaseAuthUserCollisionException) {
            return "An account with this email already exists.";
        }
        if (exception instanceof FirebaseAuthWeakPasswordException) {
            return "Choose a stronger password with at least 6 characters.";
        }
        if (exception instanceof FirebaseAuthInvalidCredentialsException
                || exception instanceof FirebaseAuthInvalidUserException) {
            return "The email or password is incorrect.";
        }
        if (exception instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException firestoreException = (FirebaseFirestoreException) exception;
            if (firestoreException.getCode() == FirebaseFirestoreException.Code.UNAVAILABLE
                    || firestoreException.getCode() == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
                return "A network error occurred. Check your connection and try again.";
            }
            return "We could not save your information. Please try again.";
        }
        if (exception instanceof FirebaseAuthException) {
            String errorCode = ((FirebaseAuthException) exception).getErrorCode();
            if (errorCode.contains("EMAIL_ALREADY_IN_USE")) {
                return "An account with this email already exists.";
            }
            if (errorCode.contains("WEAK_PASSWORD")) {
                return "Choose a stronger password with at least 6 characters.";
            }
            if (errorCode.contains("INVALID_CREDENTIAL")
                    || errorCode.contains("WRONG_PASSWORD")
                    || errorCode.contains("USER_NOT_FOUND")) {
                return "The email or password is incorrect.";
            }
        }
        return "Something went wrong. Please try again.";
    }
}
