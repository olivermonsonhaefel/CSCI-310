package com.example.trojan_rideshare;

import android.util.Log;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Finds users by name so they can be added as friends.
 *
 * Firestore cannot do case-insensitive "contains" queries, so this loads the "users" collection
 * and filters on the device. A user matches when their full name or nickname contains the query,
 * ignoring case. The current user is never returned.
 */
public class UserSearchManager {
    private static final String TAG = "UserSearchManager";
    private static final String USERS = "users";

    private final FirebaseFirestore db;

    public UserSearchManager() {
        db = FirebaseFirestore.getInstance();
    }

    /** Users whose name matches the query, sorted by full name. Passes null on failure. */
    public void searchUsersByName(String query, User currentUser, Consumer<List<User>> callback) {
        if (isBlank(query)) {
            callback.accept(new ArrayList<>());
            return;
        }
        db.collection(USERS).get()
                .addOnSuccessListener(snapshot -> {
                    List<User> users = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        users.add(ProfileManager.toUser(document));
                    }
                    callback.accept(filter(users, query, currentUser != null ? currentUser.getId() : null));
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "searchUsersByName failed", e);
                    callback.accept(null);
                });
    }

    /** Keeps the users that match the query, leaves out currentUserId, and sorts by full name. */
    static List<User> filter(List<User> users, String query, String currentUserId) {
        List<User> results = new ArrayList<>();
        for (User user : users) {
            if (user == null || (currentUserId != null && currentUserId.equals(user.getId()))) {
                continue;
            }
            if (matches(user, query)) {
                results.add(user);
            }
        }
        results.sort((a, b) -> lower(a.getFullName()).compareTo(lower(b.getFullName())));
        return results;
    }

    /** True when the full name or nickname contains the query, ignoring case. A blank query matches no one. */
    static boolean matches(User user, String query) {
        if (user == null || isBlank(query)) {
            return false;
        }
        String needle = lower(query.trim());
        return lower(user.getFullName()).contains(needle) || lower(user.getNickname()).contains(needle);
    }

    private static String lower(String value) {
        return value == null ? "" : value.toLowerCase(Locale.US);
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
