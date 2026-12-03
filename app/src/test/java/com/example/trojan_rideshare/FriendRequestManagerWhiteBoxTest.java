package com.example.trojan_rideshare;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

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
                FriendRequestManager.checkCanSend("", "them", null, null));
        assertEquals(FriendRequestManager.MSG_SEND_FAILED,
                FriendRequestManager.checkCanSend("me", "", null, null));
        assertEquals(FriendRequestManager.MSG_SEND_FAILED,
                FriendRequestManager.checkCanSend("me", null, null, null));
    }

    @Test
    public void selfRequestIsBlockedBeforeAnyExistingStatus() {
        assertEquals(FriendRequestManager.MSG_SELF,
                FriendRequestManager.checkCanSend("me", "me", RequestStatus.PENDING.name(), null));
    }

    @Test
    public void bothRejectedStillAllowsANewRequest() {
        assertNull(FriendRequestManager.checkCanSend("me", "them",
                RequestStatus.REJECTED.name(), RequestStatus.REJECTED.name()));
    }

    @Test
    public void outgoingPendingWinsWhenBothDirectionsArePending() {
        assertEquals(FriendRequestManager.MSG_ALREADY_PENDING,
                FriendRequestManager.checkCanSend("me", "them",
                        RequestStatus.PENDING.name(), RequestStatus.PENDING.name()));
    }

    @Test
    public void rejectedOutgoingStillAsksTheSenderToAcceptTheirs() {
        assertEquals(FriendRequestManager.MSG_ACCEPT_THEIRS,
                FriendRequestManager.checkCanSend("me", "them",
                        RequestStatus.REJECTED.name(), RequestStatus.PENDING.name()));
    }

    @Test
    public void unknownStatusTheOtherWayIsNotSent() {
        assertEquals(FriendRequestManager.MSG_SEND_FAILED,
                FriendRequestManager.checkCanSend("me", "them", null, "LATER"));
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
    public void acceptRequiresARealRecipient() {
        assertEquals(FriendRequestManager.MSG_ONLY_RECIPIENT_ACCEPT,
                FriendRequestManager.checkCanAccept("", "them", RequestStatus.PENDING.name()));
        assertEquals(FriendRequestManager.MSG_ONLY_RECIPIENT_ACCEPT,
                FriendRequestManager.checkCanAccept(null, "them", RequestStatus.PENDING.name()));
        assertEquals(FriendRequestManager.MSG_ONLY_RECIPIENT_ACCEPT,
                FriendRequestManager.checkCanAccept("them", null, RequestStatus.PENDING.name()));
    }

    @Test
    public void answeredRequestCannotBeAccepted() {
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanAccept("them", "them", RequestStatus.ACCEPTED.name()));
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanAccept("them", "them", RequestStatus.REJECTED.name()));
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanAccept("them", "them", null));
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
    public void rejectRequiresARealRecipient() {
        assertEquals(FriendRequestManager.MSG_ONLY_RECIPIENT_REJECT,
                FriendRequestManager.checkCanReject("", "them", RequestStatus.PENDING.name()));
        assertEquals(FriendRequestManager.MSG_ONLY_RECIPIENT_REJECT,
                FriendRequestManager.checkCanReject(null, "them", RequestStatus.PENDING.name()));
        assertEquals(FriendRequestManager.MSG_ONLY_RECIPIENT_REJECT,
                FriendRequestManager.checkCanReject("them", null, RequestStatus.PENDING.name()));
    }

    @Test
    public void answeredRequestCannotBeRejected() {
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanReject("them", "them", RequestStatus.REJECTED.name()));
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanReject("them", "them", RequestStatus.ACCEPTED.name()));
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED,
                FriendRequestManager.checkCanReject("them", "them", null));
    }

    @Test
    public void documentIdKeepsSenderAndRecipientInThatOrder() {
        assertEquals("sender_recipient", FriendRequestManager.documentId("sender", "recipient"));
        assertEquals("recipient_sender", FriendRequestManager.documentId("recipient", "sender"));
    }

    @Test
    public void filterKeepsOnlyTheRequestedStatusInTheSameOrder() {
        FriendRequest pendingFirst = request("pending-first", EARLIER, RequestStatus.PENDING);
        FriendRequest pendingSecond = request("pending-second", NOW, RequestStatus.PENDING);
        FriendRequest accepted = request("accepted", NOW, RequestStatus.ACCEPTED);
        FriendRequest rejected = request("rejected", LATER, RequestStatus.REJECTED);
        List<FriendRequest> requests = new ArrayList<>(Arrays.asList(
                pendingFirst, null, accepted, pendingSecond, rejected));

        List<FriendRequest> pendingOnly = FriendRequestManager.filterByStatus(requests, RequestStatus.PENDING);
        List<FriendRequest> acceptedOnly = FriendRequestManager.filterByStatus(requests, RequestStatus.ACCEPTED);
        List<FriendRequest> rejectedOnly = FriendRequestManager.filterByStatus(requests, RequestStatus.REJECTED);

        assertEquals(2, pendingOnly.size());
        assertEquals("pending-first", pendingOnly.get(0).getId());
        assertEquals("pending-second", pendingOnly.get(1).getId());
        assertEquals(1, acceptedOnly.size());
        assertEquals("accepted", acceptedOnly.get(0).getId());
        assertEquals(1, rejectedOnly.size());
        assertEquals("rejected", rejectedOnly.get(0).getId());
        assertEquals(5, requests.size());
    }

    @Test
    public void filterOfNothingIsEmpty() {
        assertTrue(FriendRequestManager.filterByStatus(null, RequestStatus.PENDING).isEmpty());
        assertTrue(FriendRequestManager.filterByStatus(new ArrayList<>(), RequestStatus.PENDING).isEmpty());
        assertTrue(FriendRequestManager.filterByStatus(
                new ArrayList<>(Arrays.asList(request("pending", NOW))), null).isEmpty());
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

    @Test
    public void requestsWithNoDateSortAfterDatedOnes() {
        FriendRequest undated = request("undated", null);
        FriendRequest dated = request("dated", NOW);
        FriendRequest alsoUndated = request("also", null);
        List<FriendRequest> requests = new ArrayList<>(Arrays.asList(undated, dated, alsoUndated));

        FriendRequestManager.sortNewestFirst(requests);

        assertEquals("dated", requests.get(0).getId());
        assertEquals("undated", requests.get(1).getId());
        assertEquals("also", requests.get(2).getId());
    }

    private static FriendRequest request(String id, Date when) {
        return request(id, when, RequestStatus.PENDING);
    }

    private static FriendRequest request(String id, Date when, RequestStatus status) {
        User sender = new User("me", "me@usc.edu", "", "Me", "me", 2027, 0);
        User recipient = new User("them", "them@usc.edu", "", "Them", "them", 2027, 0);
        return new FriendRequest(id, when, status, sender, recipient);
    }

    private static Date at(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute);
        return calendar.getTime();
    }
}
