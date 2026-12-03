package com.example.trojan_rideshare;

import org.junit.Test;

import java.util.Arrays;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RideInvitationWhiteBoxTest {
    private static final String ORGANIZER_ID = "organizer";
    private static final String FRIEND_ID = "friend";
    private static final User ORGANIZER = new User(ORGANIZER_ID, "organizer@example.test", "",
            "Organizer", "Organizer", 2027, 0);
    private final Date future = new Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(1));

    @Test
    public void upcomingOnTimeAndDelayedRidesAllowInvites() {
        for (Status status : new Status[]{Status.ON_TIME, Status.DELAYED}) {
            Ride ride = ride(status, future, 2, ORGANIZER_ID);
            assertTrue(RideInvitationManager.isOpen(ride));
            assertEquals(0, new RideInvitation("invite", ORGANIZER_ID, ride).acceptanceError(FRIEND_ID));
        }
    }

    @Test
    public void departedFinishedAndUndatedRidesAreUnavailable() {
        Date past = new Date(System.currentTimeMillis() - TimeUnit.DAYS.toMillis(1));
        Ride[] unavailable = {
                ride(Status.ON_TIME, past, 2, ORGANIZER_ID),
                ride(Status.ON_TIME, null, 2, ORGANIZER_ID),
                ride(Status.CANCELLED, future, 2, ORGANIZER_ID),
                ride(Status.COMPLETED, future, 2, ORGANIZER_ID)
        };

        for (Ride ride : unavailable) {
            assertFalse(RideInvitationManager.isOpen(ride));
            assertEquals(R.string.error_ride_unavailable, RideInvitationManager.checkSeat(ride, FRIEND_ID));
        }
    }

    @Test
    public void lastSeatAllowsAnInviteButFullRideDoesNot() {
        Ride lastSeat = ride(Status.ON_TIME, future, 3, ORGANIZER_ID, "other-rider");
        Ride full = ride(Status.ON_TIME, future, 2, ORGANIZER_ID, "other-rider");

        assertEquals(0, RideInvitationManager.checkSeat(lastSeat, FRIEND_ID));
        assertFalse(RideInvitationManager.isOpen(full));
        assertEquals(R.string.ride_invite_full, RideInvitationManager.checkSeat(full, FRIEND_ID));
    }

    @Test
    public void existingRiderCannotAcceptEvenWhenSeatsRemain() {
        Ride ride = ride(Status.ON_TIME, future, 3, ORGANIZER_ID, FRIEND_ID);

        assertTrue(RideInvitationManager.isOpen(ride));
        assertEquals(R.string.ride_invite_already_joined,
                new RideInvitation("invite", ORGANIZER_ID, ride).acceptanceError(FRIEND_ID));
    }

    @Test
    public void missingRideOrChangedOrganizerInvalidatesTheInvite() {
        Ride ride = ride(Status.ON_TIME, future, 2, ORGANIZER_ID);

        assertEquals(R.string.error_ride_unavailable,
                new RideInvitation("invite", ORGANIZER_ID, null).acceptanceError(FRIEND_ID));
        assertEquals(R.string.error_ride_unavailable,
                new RideInvitation("invite", "former-organizer", ride).acceptanceError(FRIEND_ID));
    }

    private static Ride ride(Status status, Date departure, int seats, String... riderIds) {
        return new Ride("ride", ORGANIZER, "Campus airport ride", new Location("USC", 34.02, -118.29),
                new Location("LAX", 33.94, -118.41), departure, seats, 20.00, "",
                Arrays.asList(riderIds), status.name());
    }
}
