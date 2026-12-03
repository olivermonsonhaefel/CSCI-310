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

/**
 * White-box tests for the Friend Requests screen (FriendRequestsActivity).
 * They follow the paths the screen takes through FriendRequestManager:
 * - Invitations Sent: getSentRequests sorts newest first, then the screen keeps only Pending
 *   (sortNewestFirst, then filterByStatus).
 * - Invitations Received: before Accept or Reject, the screen calls checkCanAccept / checkCanReject
 *   with the logged-in user's id and the request's recipient id.
 * No Firestore needed.
 */
public class FriendRequestsWhiteBoxTest {

    private static final Date EARLIER = at(2026, Calendar.NOVEMBER, 28, 9, 0);
    private static final Date NOW = at(2026, Calendar.NOVEMBER, 30, 12, 0);
    private static final Date LATER = at(2026, Calendar.DECEMBER, 1, 18, 0);

    private static final User ME = new User("me", "me@usc.edu", "", "Me Trojan", "Me", 2027, 0);

    // W1: the sent list keeps only Pending invitations and shows the newest first
    @Test
    public void sentListShowsOnlyPendingInvitationsNewestFirst() {
        List<FriendRequest> sent = new ArrayList<>(Arrays.asList(
                sent("old-pending", EARLIER, RequestStatus.PENDING),
                sent("accepted", LATER, RequestStatus.ACCEPTED),
                sent("new-pending", LATER, RequestStatus.PENDING),
                sent("rejected", NOW, RequestStatus.REJECTED),
                sent("mid-pending", NOW, RequestStatus.PENDING)));

        FriendRequestManager.sortNewestFirst(sent);
        List<FriendRequest> shown = FriendRequestManager.filterByStatus(sent, RequestStatus.PENDING);

        assertEquals(3, shown.size());
        assertEquals("new-pending", shown.get(0).getId());
        assertEquals("mid-pending", shown.get(1).getId());
        assertEquals("old-pending", shown.get(2).getId());
    }

    // W2: when every sent invitation was answered, the list is empty, so the screen shows its empty message
    @Test
    public void sentListIsEmptyWhenEveryInvitationWasAnswered() {
        List<FriendRequest> sent = new ArrayList<>(Arrays.asList(
                sent("accepted", NOW, RequestStatus.ACCEPTED),
                sent("rejected", LATER, RequestStatus.REJECTED)));

        FriendRequestManager.sortNewestFirst(sent);

        assertTrue(FriendRequestManager.filterByStatus(sent, RequestStatus.PENDING).isEmpty());
    }

    // W3: an invitation with no date still appears in the sent list, after the dated ones
    @Test
    public void undatedPendingInvitationIsListedAfterDatedOnes() {
        List<FriendRequest> sent = new ArrayList<>(Arrays.asList(
                sent("no-date", null, RequestStatus.PENDING),
                sent("dated", EARLIER, RequestStatus.PENDING)));

        FriendRequestManager.sortNewestFirst(sent);
        List<FriendRequest> shown = FriendRequestManager.filterByStatus(sent, RequestStatus.PENDING);

        assertEquals(2, shown.size());
        assertEquals("dated", shown.get(0).getId());
        assertEquals("no-date", shown.get(1).getId());
    }

    // W4: on a received invitation, the logged-in recipient passes both checks, so Accept and Reject go through
    @Test
    public void recipientCanAcceptOrRejectReceivedInvitation() {
        FriendRequest received = received("from-them", NOW, RequestStatus.PENDING);

        assertNull(FriendRequestManager.checkCanAccept(ME.getId(),
                received.getRecipient().getId(), received.getStatus()));
        assertNull(FriendRequestManager.checkCanReject(ME.getId(),
                received.getRecipient().getId(), received.getStatus()));
    }

    // W5: an invitation answered elsewhere (screen out of date) is blocked with "already answered"
    @Test
    public void invitationAnsweredElsewhereCannotBeAnsweredAgain() {
        FriendRequest accepted = received("accepted-elsewhere", NOW, RequestStatus.ACCEPTED);
        FriendRequest rejected = received("rejected-elsewhere", NOW, RequestStatus.REJECTED);

        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED, FriendRequestManager.checkCanAccept(ME.getId(),
                accepted.getRecipient().getId(), accepted.getStatus()));
        assertEquals(FriendRequestManager.MSG_ALREADY_ANSWERED, FriendRequestManager.checkCanReject(ME.getId(),
                rejected.getRecipient().getId(), rejected.getStatus()));
    }

    // ---- helpers ----

    /** A request this user sent to someone else. */
    private static FriendRequest sent(String id, Date when, RequestStatus status) {
        User them = new User("them-" + id, "them@usc.edu", "", "Them Trojan", "Them", 2027, 0);
        return new FriendRequest(id, when, status, ME, them);
    }

    /** A request someone else sent to this user. */
    private static FriendRequest received(String id, Date when, RequestStatus status) {
        User them = new User("them-" + id, "them@usc.edu", "", "Them Trojan", "Them", 2027, 0);
        return new FriendRequest(id, when, status, them, ME);
    }

    private static Date at(int year, int month, int day, int hour, int minute) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute);
        return calendar.getTime();
    }
}