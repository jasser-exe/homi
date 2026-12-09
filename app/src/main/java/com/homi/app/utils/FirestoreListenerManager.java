package com.homi.app.utils;

import com.google.firebase.firestore.ListenerRegistration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Tracks active Firestore listeners so logout can stop them together. */
public final class FirestoreListenerManager {
    private static final Set<ListenerRegistration> LISTENERS =
            Collections.newSetFromMap(new IdentityHashMap<>());

    private FirestoreListenerManager() {
    }

    public static synchronized ListenerRegistration track(ListenerRegistration registration) {
        LISTENERS.add(registration);
        return registration;
    }

    public static void remove(ListenerRegistration registration) {
        if (registration == null) {
            return;
        }
        synchronized (FirestoreListenerManager.class) {
            LISTENERS.remove(registration);
        }
        registration.remove();
    }

    public static void removeAll() {
        List<ListenerRegistration> registrations;
        synchronized (FirestoreListenerManager.class) {
            registrations = new ArrayList<>(LISTENERS);
            LISTENERS.clear();
        }
        for (ListenerRegistration registration : registrations) {
            registration.remove();
        }
    }
}
