package com.example.trojan_rideshare;

import java.util.Date;

/**
 * A request from one user to become friends with another.
 * Status uses {@link RequestStatus}. Accepting a request also writes one {@link FriendConnection}.
 */
@SuppressWarnings({"unused", "RedundantSuppression"})
public class FriendRequest {
    private final String id;
    private final Date dateRequested;
    private final RequestStatus status;
    private final User sender;
    private final User recipient;

    public FriendRequest(String id, Date dateRequested, RequestStatus status, User sender, User recipient) {
        this.id = id;
        this.dateRequested = dateRequested;
        this.status = status;
        this.sender = sender;
        this.recipient = recipient;
    }

    public String getStatus() { return status.name(); }

    public String getId() { return id; }
    public Date getDateRequested() { return dateRequested; }
    public User getSender() { return sender; }
    public User getRecipient() { return recipient; }
}
