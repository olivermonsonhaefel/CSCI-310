package com.example.trojan_rideshare;

import android.util.Log;

import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Sending and answering friend requests. Stored in the "friendRequests" collection.
 * The document id is senderId_recipientId, so each sender has one request per recipient.
 *
 * This class does not search users and does not invite anyone to a ride.
 * acceptRequest sets the request to Accepted and writes one row in the "friends" collection
 * ({@link FriendConnection}): connection id, userOneId, userTwoId. It does not load that list.
 * Reading those rows and turning the ids into users belongs to the friends list.
 *
 * getRequests returns Pending requests sent to this user (the ones they can accept or reject).
 * getSentRequests returns every request this user sent, of any status. The invitations-sent screen
 * keeps the ones that are still Pending.
 */
@SuppressWarnings({"unused", "RedundantSuppression"})
public class FriendRequestManager {
    private static final String TAG = "FriendRequestManager";
    private static final String USERS = "users";
    private static final String FRIEND_REQUESTS = "friendRequests";

    static final String MSG_SENT = "Friend request sent.";
    static final String MSG_SELF = "You cannot send a friend request to yourself.";
    static final String MSG_ALREADY_PENDING = "You already sent this user a friend request.";
    static final String MSG_ALREADY_ACCEPTED = "A friend request with this user was already accepted.";
    static final String MSG_ACCEPT_THEIRS = "This user already sent you a friend request. Accept that request instead.";
    static final String MSG_USER_NOT_FOUND = "No user found to send this request to.";
    static final String MSG_SEND_FAILED = "Could not send friend request. Try again.";
    static final String MSG_ONLY_RECIPIENT_ACCEPT = "Only the recipient can accept this request.";
    static final String MSG_ONLY_RECIPIENT_REJECT = "Only the recipient can reject this request.";
    static final String MSG_ALREADY_ANSWERED = "Request was already answered.";

    private final FirebaseFirestore db;

    public FriendRequestManager() {
        db = FirebaseFirestore.getInstance();
    }

    /**
     * Sends a Pending request from sender to recipient. The recipient must already be a user document.
     * Finding that user by name is not done here. The callback gets MSG_SENT, or a message for the rule that failed.
     */
    public void sendRequest(User sender, User recipient, Consumer<String> callback) {
        String early = checkCanSend(idOf(sender), idOf(recipient), null, null);
        if (early != null) {
            if (sender == null || recipient == null) {
                Log.e(TAG, "sendRequest failed: sender and recipient are required");
            }
            callback.accept(early);
            return;
        }
        db.collection(USERS).document(recipient.getId()).get()
                .addOnSuccessListener(userDoc -> {
                    if (!userDoc.exists()) {
                        callback.accept(MSG_USER_NOT_FOUND);
                        return;
                    }
                    writeRequest(sender, recipient, callback);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "sendRequest failed", e);
                    callback.accept(MSG_SEND_FAILED);
                });
    }

    /**
     * Pending requests sent to this user, newest first. These are the requests acceptRequest and
     * rejectRequest can answer. Passes null on failure.
     */
    public void getRequests(User user, Consumer<List<FriendRequest>> callback) {
        if (user == null || isBlank(user.getId())) {
            Log.e(TAG, "getRequests failed: no user");
            callback.accept(null);
            return;
        }
        db.collection(FRIEND_REQUESTS)
                .whereEqualTo("recipientId", user.getId())
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<FriendRequest> requests = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        if (RequestStatus.PENDING.name().equals(document.getString("status"))) {
                            requests.add(toFriendRequest(document));
                        }
                    }
                    sortNewestFirst(requests);
                    callback.accept(requests);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "getRequests failed", e);
                    callback.accept(null);
                });
    }

    /**
     * Every request this user sent, any status, newest first. Passes null on failure.
     * Pending rows are the invitations this user is still waiting on.
     */
    public void getSentRequests(User user, Consumer<List<FriendRequest>> callback) {
        if (user == null || isBlank(user.getId())) {
            Log.e(TAG, "getSentRequests failed: no user");
            callback.accept(null);
            return;
        }
        db.collection(FRIEND_REQUESTS)
                .whereEqualTo("senderId", user.getId())
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<FriendRequest> requests = new ArrayList<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        requests.add(toFriendRequest(document));
                    }
                    sortNewestFirst(requests);
                    callback.accept(requests);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "getSentRequests failed", e);
                    callback.accept(null);
                });
    }

    /**
     * Only the recipient may accept, and only while the request is Pending.
     * Sets status to Accepted and writes the friend connection for the two users.
     * The callback gets false on failure. Call checkCanAccept first to show why a request cannot be accepted.
     */
    public void acceptRequest(FriendRequest request, User user, Consumer<Boolean> callback) {
        if (user == null || request == null || isBlank(request.getId())) {
            fail(callback, "acceptRequest failed: request and user are required");
            return;
        }
        DocumentReference ref = db.collection(FRIEND_REQUESTS).document(request.getId());
        db.runTransaction(transaction -> {
                    DocumentSnapshot snapshot = requireRequest(transaction.get(ref));
                    String error = checkCanAccept(user.getId(), snapshot.getString("recipientId"),
                            snapshot.getString("status"));
                    if (error != null) {
                        throw abort(error);
                    }
                    FriendConnection connection = FriendConnection.between(snapshot.getString("senderId"),
                            snapshot.getString("recipientId"));
                    if (connection == null) {
                        throw abort("Friend connection could not be created");
                    }
                    // Read before writing. The id is the pair, so accepting twice stores one row.
                    DocumentReference friendRef = db.collection(FriendConnection.COLLECTION).document(connection.getId());
                    transaction.get(friendRef);
                    transaction.update(ref, "status", RequestStatus.ACCEPTED.name());
                    transaction.set(friendRef, toConnectionMap(connection));
                    return null;
                }).addOnSuccessListener(result -> callback.accept(true))
                .addOnFailureListener(e -> {
                    Log.e(TAG, "acceptRequest failed", e);
                    callback.accept(false);
                });
    }

    /**
     * Only the recipient may reject, and only while the request is Pending.
     * Sets status to Rejected. A rejected request can be sent again later. The callback gets false on failure.
     */
    public void rejectRequest(FriendRequest request, User user, Consumer<Boolean> callback) {
        if (user == null || request == null || isBlank(request.getId())) {
            fail(callback, "rejectRequest failed: request and user are required");
            return;
        }
        DocumentReference ref = db.collection(FRIEND_REQUESTS).document(request.getId());
        db.runTransaction(transaction -> {
                    DocumentSnapshot snapshot = requireRequest(transaction.get(ref));
                    String error = checkCanReject(user.getId(), snapshot.getString("recipientId"),
                            snapshot.getString("status"));
                    if (error != null) {
                        throw abort(error);
                    }
                    transaction.update(ref, "status", RequestStatus.REJECTED.name());
                    return null;
                }).addOnSuccessListener(result -> callback.accept(true))
                .addOnFailureListener(e -> {
                    Log.e(TAG, "rejectRequest failed", e);
                    callback.accept(false);
                });
    }

    // ---- Checks (separate from Firestore so they can be unit tested) ----

    /**
     * Returns the first rule that blocks a request, or null if it may be sent.
     * sameDirectionStatus is the request from sender to recipient. reverseStatus is the request the other way.
     * A missing request is a null status. Rejected does not block a new send.
     */
    static String checkCanSend(String senderId, String recipientId, String sameDirectionStatus, String reverseStatus) {
        if (isBlank(senderId) || isBlank(recipientId)) {
            return MSG_SEND_FAILED;
        }
        if (senderId.equals(recipientId)) {
            return MSG_SELF;
        }
        if (RequestStatus.ACCEPTED.name().equals(sameDirectionStatus)
                || RequestStatus.ACCEPTED.name().equals(reverseStatus)) {
            return MSG_ALREADY_ACCEPTED;
        }
        if (RequestStatus.PENDING.name().equals(sameDirectionStatus)) {
            return MSG_ALREADY_PENDING;
        }
        if (RequestStatus.PENDING.name().equals(reverseStatus)) {
            return MSG_ACCEPT_THEIRS;
        }
        if (sameDirectionStatus != null && !RequestStatus.REJECTED.name().equals(sameDirectionStatus)) {
            return MSG_SEND_FAILED;
        }
        if (reverseStatus != null && !RequestStatus.REJECTED.name().equals(reverseStatus)) {
            return MSG_SEND_FAILED;
        }
        return null;
    }

    /** Returns why this user cannot accept the request, or null if they can. */
    static String checkCanAccept(String actorId, String recipientId, String status) {
        if (isBlank(actorId)) {
            return MSG_ONLY_RECIPIENT_ACCEPT;
        }
        if (recipientId == null || !actorId.equals(recipientId)) {
            return MSG_ONLY_RECIPIENT_ACCEPT;
        }
        if (!RequestStatus.PENDING.name().equals(status)) {
            return MSG_ALREADY_ANSWERED;
        }
        return null;
    }

    /** Returns why this user cannot reject the request, or null if they can. */
    static String checkCanReject(String actorId, String recipientId, String status) {
        if (isBlank(actorId)) {
            return MSG_ONLY_RECIPIENT_REJECT;
        }
        if (recipientId == null || !actorId.equals(recipientId)) {
            return MSG_ONLY_RECIPIENT_REJECT;
        }
        if (!RequestStatus.PENDING.name().equals(status)) {
            return MSG_ALREADY_ANSWERED;
        }
        return null;
    }

    /**
     * The requests whose status matches, in the same order. Used by the friend invitations screen
     * to keep only the invitations that are still Pending. A null list gives an empty list.
     */
    static List<FriendRequest> filterByStatus(List<FriendRequest> requests, RequestStatus status) {
        List<FriendRequest> matching = new ArrayList<>();
        if (requests == null || status == null) {
            return matching;
        }
        for (FriendRequest request : requests) {
            if (request != null && status.name().equals(request.getStatus())) {
                matching.add(request);
            }
        }
        return matching;
    }

    static void sortNewestFirst(List<FriendRequest> requests) {
        requests.sort((a, b) -> {
            Date first = a.getDateRequested();
            Date second = b.getDateRequested();
            if (first == null || second == null) {
                return first == null ? (second == null ? 0 : 1) : -1;
            }
            return second.compareTo(first);
        });
    }

    private void writeRequest(User sender, User recipient, Consumer<String> callback) {
        DocumentReference sameRef = db.collection(FRIEND_REQUESTS)
                .document(documentId(sender.getId(), recipient.getId()));
        DocumentReference reverseRef = db.collection(FRIEND_REQUESTS)
                .document(documentId(recipient.getId(), sender.getId()));
        db.runTransaction(transaction -> {
                    DocumentSnapshot same = transaction.get(sameRef);
                    DocumentSnapshot reverse = transaction.get(reverseRef);
                    String error = checkCanSend(sender.getId(), recipient.getId(), statusOf(same), statusOf(reverse));
                    if (error != null) {
                        return error;
                    }
                    transaction.set(sameRef, toMap(sameRef.getId(), sender, recipient, new Date()));
                    return MSG_SENT;
                }).addOnSuccessListener(callback::accept)
                .addOnFailureListener(e -> {
                    Log.e(TAG, "sendRequest failed", e);
                    callback.accept(MSG_SEND_FAILED);
                });
    }

    private static String idOf(User user) {
        return user != null ? user.getId() : null;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isEmpty();
    }

    static String documentId(String senderId, String recipientId) {
        return senderId + "_" + recipientId;
    }

    private static String statusOf(DocumentSnapshot snapshot) {
        if (snapshot == null || !snapshot.exists()) {
            return null;
        }
        return snapshot.getString("status");
    }

    private static DocumentSnapshot requireRequest(DocumentSnapshot snapshot) throws FirebaseFirestoreException {
        if (!snapshot.exists()) {
            throw abort("Request not found");
        }
        return snapshot;
    }

    private static FirebaseFirestoreException abort(String message) {
        return new FirebaseFirestoreException(message, FirebaseFirestoreException.Code.ABORTED);
    }

    private static void fail(Consumer<Boolean> callback, String reason) {
        Log.e(TAG, reason);
        callback.accept(false);
    }

    /** Stores name fields only, the same way a join request stores its requester. No password. */
    private static Map<String, Object> toMap(String id, User sender, User recipient, Date dateRequested) {
        Map<String, Object> requestMap = new HashMap<>();
        requestMap.put("id", id);
        requestMap.put("senderId", sender.getId());
        requestMap.put("recipientId", recipient.getId());
        requestMap.put("sender", userSnapshot(sender));
        requestMap.put("recipient", userSnapshot(recipient));
        requestMap.put("dateRequested", dateRequested);
        requestMap.put("status", RequestStatus.PENDING.name());
        return requestMap;
    }

    private static Map<String, Object> toConnectionMap(FriendConnection connection) {
        Map<String, Object> connectionMap = new HashMap<>();
        connectionMap.put("id", connection.getId());
        connectionMap.put("userOneId", connection.getUserOneId());
        connectionMap.put("userTwoId", connection.getUserTwoId());
        return connectionMap;
    }

    private static Map<String, Object> userSnapshot(User user) {
        Map<String, Object> snapshot = new HashMap<>();
        snapshot.put("id", user.getId());
        snapshot.put("email", user.getEmail());
        snapshot.put("fullName", user.getFullName());
        snapshot.put("nickname", user.getNickname());
        return snapshot;
    }

    @SuppressWarnings("unchecked")
    private static FriendRequest toFriendRequest(DocumentSnapshot document) {
        String senderId = text(document.getString("senderId"));
        String recipientId = text(document.getString("recipientId"));
        RequestStatus status;
        try {
            status = RequestStatus.valueOf(document.getString("status"));
        } catch (IllegalArgumentException | NullPointerException e) {
            status = RequestStatus.PENDING;
        }
        return new FriendRequest(document.getId(), document.getDate("dateRequested"), status,
                userFrom(document.get("sender"), senderId), userFrom(document.get("recipient"), recipientId));
    }

    @SuppressWarnings("unchecked")
    private static User userFrom(Object raw, String fallbackId) {
        if (raw instanceof Map) {
            Map<String, Object> map = (Map<String, Object>) raw;
            String id = text(map.get("id"));
            if (id.isEmpty()) {
                id = fallbackId;
            }
            return new User(id, text(map.get("email")), "", text(map.get("fullName")),
                    text(map.get("nickname")), 0, 0);
        }
        return new User(fallbackId, "", "", "Unknown", "", 0, 0);
    }

    private static String text(Object value) {
        return value != null ? String.valueOf(value) : "";
    }
}