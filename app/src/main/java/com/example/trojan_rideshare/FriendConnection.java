package com.example.trojan_rideshare;

/**
 * One friendship between two users. Stored in the "friends" collection.
 *
 * id is the connection id. userOneId and userTwoId are the two people.
 * userOneId is the smaller id and userTwoId is the larger, so each pair is stored once.
 * A person can show up in either field. Listing someone's friends means querying both
 * fields, then loading those ids from "users". That query is not in this class.
 */
@SuppressWarnings({"unused", "RedundantSuppression"})
public class FriendConnection {
    public static final String COLLECTION = "friends";

    private final String id;
    private final String userOneId;
    private final String userTwoId;

    public FriendConnection(String id, String userOneId, String userTwoId) {
        this.id = id;
        this.userOneId = userOneId;
        this.userTwoId = userTwoId;
    }

    /**
     * The single connection for this pair. Argument order does not matter.
     * Returns null when an id is missing or both ids are the same user.
     */
    public static FriendConnection between(String userA, String userB) {
        if (userA == null || userA.isEmpty() || userB == null || userB.isEmpty() || userA.equals(userB)) {
            return null;
        }
        String userOneId = userA.compareTo(userB) <= 0 ? userA : userB;
        String userTwoId = userA.compareTo(userB) <= 0 ? userB : userA;
        return new FriendConnection(userOneId + "_" + userTwoId, userOneId, userTwoId);
    }

    public String getId() { return id; }
    public String getUserOneId() { return userOneId; }
    public String getUserTwoId() { return userTwoId; }
}
