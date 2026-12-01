package com.example.trojan_rideshare;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

/** Rules for sending, accepting, and rejecting friend requests. No Firestore needed. */
public class FriendRequestManagerWhiteBoxTest {

    private static final Date NOW = at(2026, Calendar.NOVEMBER, 1, 9, 0);
    private static final Date LATER = at(2026, Calendar.NOVEMBER, 2, 11, 0);
    private static final Date EARLIER = at(2026, Calendar.OCTOBER, 31, 11, 0);

    @Test
    public void firstRequestBetweenTwoUsersIsAllowed() {
        assertNull(FriendRequestManager.checkCanSend("me", "them", null, null));
    }

    @Test
    public void rejectedRequestCanBeSentAgain() {
        assertNull(FriendRequestManager.checkCanSend("me", "them",
                RequestStatus.REJECTED.name(), null));
    }

    @Test
    public void rejectedRequestTheOtherWayDoesNotBlock() {
        assertNull(FriendRequestManager.checkCanSend("me", "them",
                null, RequestStatus.REJECTED.name()));
    }

    @Test
    public void cannotRequestYourself() {
        assertEquals(FriendRequestManager.MSG_SELF,
                FriendRequestManager.checkCanSend("me", "me", null, null));
    }

    @Test
    public void missingUserCannotSend() {
        assertEquals(FriendRequestManager.MSG_SEND_FAILED,
                FriendRequestManager.checkCanSend(null, "them", null, null));
        assertEquals(FriendRequestManager.MSG_SEND_FAILED,
                FriendRequestManager.checkCanSend("me", "", null, null));
    }

    @Test
    public void secondPendingRequestInTheSameDirectionIsBlocked() {
        assertEquals(FriendRequestManager.MSG_ALREADY_PENDING,
                FriendRequestManager.checkCanSend("me", "them", RequestStatus.PENDING.name(), null));
    }

    @Test
    public void acceptedRequestInEitherDirectionIsBlocked() {
        assertEquals(FriendRequestManager.MSG_ALREADY_ACCEPTED,
                FriendRequestManager.checkCanSend("me", "them", RequestStatus.ACCEPTED.name(), null));
        assertEquals(FriendRequestManager.MSG_ALREADY_ACCEPTED,
                FriendRequestManager.checkCanSend("me", "them", null, RequestStatus.ACCEPTED.name()));
    }

    @Test
    public void pendingRequestTheOtherWayAsksTheSenderToAcceptIt() {
        assertEquals(FriendRequestManager.MSG_ACCEPT_THEIRS,
                FriendRequestManager.checkCanSend("me", "them", null, RequestStatus.PENDING.name()));
    }

    @Test
    public void acceptedBeatsAnOutgoingPendingRequest() {
        assertEquals(FriendRequestManager.MSG_ALREADY_ACCEPTED,
                FriendRequestManager.checkCanSend("me", "them",
                        RequestStatus.PENDING.name(), RequestStatus.ACCEPTED.name()));
    }

    @Test
    public void unknownStatusIsNotSent() {
        assertEquals(FriendRequestManager.MSG_SEND_FAILED,
                FriendRequestManager.checkCanSend("me", "them", "LATER", null));
    }

    @Test
    public void recipientCanAcceptPendingRequest() {
        assertNull(FriendRequestManager.checkCanAccept("them", "them", RequestStatus.PENDING.name()));
    }

    @Test
    public void senderCannotAcceptTheirOwnRequest() {
        assertEquals(FriendRequestManager.MSG_ONLY_RECIPIENT_ACCEPT,
                FriendRequestManager.checkCanAccept("me", "them", RequestStatus.PENDING.name()));
    }

    @Test
    public void answeredRequestCannotBeAccepted() {
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanAccept("them", "them", RequestStatus.ACCEPTED.name()));
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanAccept("them", "them", RequestStatus.REJECTED.name()));
    }

    @Test
    public void recipientCanRejectPendingRequest() {
        assertNull(FriendRequestManager.checkCanReject("them", "them", RequestStatus.PENDING.name()));
    }

    @Test
    public void senderCannotRejectTheirOwnRequest() {
        assertEquals(FriendRequestManager.MSG_ONLY_RECIPIENT_REJECT,
                FriendRequestManager.checkCanReject("me", "them", RequestStatus.PENDING.name()));
    }

    @Test
    public void answeredRequestCannotBeRejected() {
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanReject("them", "them", RequestStatus.REJECTED.name()));
    }

    @Test
    public void connectionIdIsTheSameNoMatterWhichUserComesFirst() {
        FriendConnection forward = FriendConnection.between("b", "a");
        FriendConnection reverse = FriendConnection.between("a", "b");

        assertEquals("a_b", forward.getId());
        assertEquals("a", forward.getUserOneId());
        assertEquals("b", forward.getUserTwoId());
        assertEquals(forward.getId(), reverse.getId());
        assertEquals(forward.getUserOneId(), reverse.getUserOneId());
        assertEquals(forward.getUserTwoId(), reverse.getUserTwoId());
    }

    @Test
    public void connectionRequiresTwoDifferentUsers() {
        assertNull(FriendConnection.between("me", "me"));
        assertNull(FriendConnection.between(null, "them"));
        assertNull(FriendConnection.between("me", ""));
    }

    @Test
    public void requestsAreSortedNewestFirst() {
        FriendRequest older = request("older", EARLIER);
        FriendRequest newer = request("newer", LATER);
        FriendRequest middle = request("middle", NOW);
        List<FriendRequest> requests = new ArrayList<>(Arrays.asList(older, newer, middle));

        FriendRequestManager.sortNewestFirst(requests);

        assertEquals("newer", requests.get(0).getId());
        assertEquals("middle", requests.get(1).getId());
        assertEquals("older", requests.get(2).getId());
    }

    private static FriendRequest request(String id, Date when) {
        User sender = new User("me", "me@usc.edu", "", "Me", "me", 2027, 0);
        User recipient = new User("them", "them@usc.edu", "", "Them", "them", 2027, 0);
        return new FriendRequest(id, when, RequestStatus.PENDING, sender, recipient);
    }

    private static Date at(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute);
        return calendar.getTime();
    }
}
