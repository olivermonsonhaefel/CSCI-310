package com.example.trojan_rideshare;

import android.util.Log;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

final class RideInvitationManager {
    private static final String TAG = "RideInvitationManager";
    private static final String INVITATIONS = "rideInvitations";
    private static final String RIDES = "rides";
    private static final String USERS = "users";
    private static final String PENDING = RequestStatus.PENDING.name();

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    static String signedInId() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        return user == null ? null : user.getUid();
    }

    static boolean isOpen(Ride ride) {
        return checkSeat(ride, null) == 0;
    }

    static int checkSeat(Ride ride, String inviteeId) {
        if (RideManager.isFinished(ride) || ride.getDepartureTime() == null
                || !ride.getDepartureTime().after(new Date())) {
            return R.string.error_ride_unavailable;
        }
        if (inviteeId != null && ride.getRiders().contains(inviteeId)) {
            return R.string.ride_invite_already_joined;
        }
        return CapacityStatus.OPEN.name().equals(ride.getCapacityStatus()) ? 0 : R.string.ride_invite_full;
    }

    /** Load accepted friends from either side of the existing friendship records. */
    void loadFriends(Consumer<List<User>> callback) {
        String uid = signedInId();
        if (uid == null) {
            callback.accept(null);
            return;
        }

        Task<QuerySnapshot> first = db.collection(FriendConnection.COLLECTION).whereEqualTo("userOneId", uid).get();
        Task<QuerySnapshot> second = db.collection(FriendConnection.COLLECTION).whereEqualTo("userTwoId", uid).get();
        Tasks.whenAll(first, second).onSuccessTask(ignored -> {
            Set<String> ids = new HashSet<>();
            for (DocumentSnapshot friend : first.getResult().getDocuments()) {
                ids.add(friend.getString("userTwoId"));
            }
            for (DocumentSnapshot friend : second.getResult().getDocuments()) {
                ids.add(friend.getString("userOneId"));
            }
            List<Task<DocumentSnapshot>> reads = new ArrayList<>();
            for (String id : ids) {
                if (id != null && !id.isEmpty() && !uid.equals(id)) {
                    reads.add(db.collection(USERS).document(id).get());
                }
            }
            return Tasks.<DocumentSnapshot>whenAllSuccess(reads);
        }).addOnSuccessListener(snapshots -> {
            List<User> friends = new ArrayList<>();
            for (DocumentSnapshot snapshot : snapshots) {
                if (snapshot.exists()) {
                    friends.add(ProfileManager.toUser(snapshot));
                }
            }
            friends.sort(Comparator.comparing(User::getFullName, String.CASE_INSENSITIVE_ORDER));
            callback.accept(friends);
        }).addOnFailureListener(error -> loadFailed(error, callback));
    }

    void loadPendingInvitees(String rideId, Consumer<Set<String>> callback) {
        String uid = signedInId();
        if (uid == null) {
            callback.accept(null);
            return;
        }
        db.collection(INVITATIONS).whereEqualTo("organizerId", uid).get()
                .addOnSuccessListener(snapshot -> {
                    Set<String> invitees = new HashSet<>();
                    for (DocumentSnapshot invite : snapshot.getDocuments()) {
                        if (rideId.equals(invite.getString("rideId")) && PENDING.equals(invite.getString("status"))) {
                            invitees.add(invite.getString("inviteeId"));
                        }
                    }
                    callback.accept(invitees);
                })
                .addOnFailureListener(error -> loadFailed(error, callback));
    }

    void send(String rideId, String inviteeId, Consumer<Integer> callback) {
        String uid = signedInId();
        if (uid == null) {
            callback.accept(R.string.ride_invite_sign_in);
            return;
        }
        FriendConnection friendship = FriendConnection.between(uid, inviteeId);
        if (friendship == null) {
            callback.accept(R.string.ride_invite_friends_only);
            return;
        }

        DocumentReference rideRef = db.collection(RIDES).document(rideId);
        DocumentReference inviteRef = db.collection(INVITATIONS).document(rideId + "_" + inviteeId);
        DocumentReference friendRef = db.collection(FriendConnection.COLLECTION).document(friendship.getId());
        db.runTransaction(transaction -> {
            DocumentSnapshot rideDocument = transaction.get(rideRef);
            if (!rideDocument.exists()) {
                return R.string.error_ride_unavailable;
            }
            Ride ride = RideManager.toRide(rideDocument);
            if (!uid.equals(ride.getOrganizer().getId())) {
                return R.string.ride_invite_organizer_only;
            }
            int error = checkSeat(ride, inviteeId);
            if (error != 0) {
                return error;
            }
            if (!transaction.get(friendRef).exists()) {
                return R.string.ride_invite_friends_only;
            }
            DocumentSnapshot invitation = transaction.get(inviteRef);
            if (PENDING.equals(invitation.getString("status")) && uid.equals(invitation.getString("organizerId"))) {
                return R.string.ride_invite_already_pending;
            }

            Map<String, Object> fields = new HashMap<>();
            fields.put("rideId", rideId);
            fields.put("organizerId", uid);
            fields.put("inviteeId", inviteeId);
            fields.put("status", PENDING);
            fields.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(inviteRef, fields);
            return R.string.ride_invite_sent;
        }).addOnSuccessListener(callback::accept)
                .addOnFailureListener(error -> writeFailed(error, R.string.ride_invite_send_failed, callback));
    }

    void loadIncoming(Consumer<List<RideInvitation>> callback) {
        String uid = signedInId();
        if (uid == null) {
            callback.accept(null);
            return;
        }
        db.collection(INVITATIONS).whereEqualTo("inviteeId", uid).get()
                .onSuccessTask(snapshot -> {
                    List<DocumentSnapshot> pending = new ArrayList<>();
                    for (DocumentSnapshot invite : snapshot.getDocuments()) {
                        if (PENDING.equals(invite.getString("status"))) {
                            pending.add(invite);
                        }
                    }
                    pending.sort(Comparator.comparing(invite -> invite.getDate("createdAt"),
                            Comparator.nullsLast(Comparator.reverseOrder())));
                    List<Task<RideInvitation>> reads = new ArrayList<>();
                    for (DocumentSnapshot invite : pending) {
                        reads.add(loadInvitation(invite));
                    }
                    return Tasks.<RideInvitation>whenAllSuccess(reads);
                })
                .addOnSuccessListener(callback::accept)
                .addOnFailureListener(error -> loadFailed(error, callback));
    }

    private Task<RideInvitation> loadInvitation(DocumentSnapshot invite) {
        String rideId = invite.getString("rideId");
        String organizerId = invite.getString("organizerId");
        if (rideId == null || rideId.isEmpty()) {
            return Tasks.forResult(new RideInvitation(invite.getId(), organizerId, null));
        }
        return db.collection(RIDES).document(rideId).get().continueWith(task -> {
            DocumentSnapshot snapshot = task.getResult();
            Ride ride = snapshot.exists() ? RideManager.toRide(snapshot) : null;
            return new RideInvitation(invite.getId(), organizerId, ride);
        });
    }

    void respond(String invitationId, boolean accept, Consumer<Integer> callback) {
        String uid = signedInId();
        if (uid == null) {
            callback.accept(R.string.ride_invite_sign_in);
            return;
        }
        DocumentReference inviteRef = db.collection(INVITATIONS).document(invitationId);
        db.runTransaction(transaction -> {
            DocumentSnapshot invitation = transaction.get(inviteRef);
            if (!PENDING.equals(invitation.getString("status"))) {
                return R.string.ride_invite_answered;
            }
            if (!uid.equals(invitation.getString("inviteeId"))) {
                return R.string.ride_invite_recipient_only;
            }
            if (!accept) {
                transaction.update(inviteRef, "status", RequestStatus.REJECTED.name());
                return R.string.ride_invite_declined;
            }

            String rideId = invitation.getString("rideId");
            if (rideId == null || rideId.isEmpty()) {
                return R.string.error_ride_unavailable;
            }
            DocumentReference rideRef = db.collection(RIDES).document(rideId);
            DocumentSnapshot rideDocument = transaction.get(rideRef);
            if (!rideDocument.exists()) {
                return R.string.error_ride_unavailable;
            }
            Ride ride = RideManager.toRide(rideDocument);
            if (!ride.getOrganizer().getId().equals(invitation.getString("organizerId"))) {
                return R.string.error_ride_unavailable;
            }
            int error = checkSeat(ride, uid);
            if (error != 0) {
                return error;
            }

            List<String> riders = new ArrayList<>(ride.getRiders());
            riders.add(uid);
            CapacityStatus capacity = riders.size() >= ride.getMaxRiders() ? CapacityStatus.FULL : CapacityStatus.OPEN;
            transaction.update(rideRef, "riders", riders, "numOfRiders", riders.size(), "capacityStatus", capacity.name());
            transaction.update(inviteRef, "status", RequestStatus.ACCEPTED.name());
            return R.string.ride_invite_accepted;
        }).addOnSuccessListener(callback::accept)
                .addOnFailureListener(error -> writeFailed(error, R.string.ride_invite_response_failed, callback));
    }

    private static void writeFailed(Exception error, int fallback, Consumer<Integer> callback) {
        Log.e(TAG, "Could not save ride invitation", error);
        if (error instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) error).getCode() == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            callback.accept(R.string.ride_invite_permission_denied);
        } else {
            callback.accept(fallback);
        }
    }

    private static <T> void loadFailed(Exception error, Consumer<T> callback) {
        Log.e(TAG, "Could not load ride invitation data", error);
        callback.accept(null);
    }
}
