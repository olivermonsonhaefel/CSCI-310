package com.example.trojan_rideshare;

/** A pending invitation and the current ride loaded for the recipient. */
final class RideInvitation {
    final String id;
    final String organizerId;
    final Ride ride;

    RideInvitation(String id, String organizerId, Ride ride) {
        this.id = id;
        this.organizerId = organizerId;
        this.ride = ride;
    }

    int acceptanceError(String recipientId) {
        if (ride == null || !ride.getOrganizer().getId().equals(organizerId)) {
            return R.string.error_ride_unavailable;
        }
        return RideInvitationManager.checkSeat(ride, recipientId);
    }
}
