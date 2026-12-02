package com.example.trojan_rideshare;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.Set;

public class InviteRidersActivity extends AppCompatActivity {
    static final String EXTRA_RIDE_ID = "rideId";

    private final RideInvitationManager invitations = new RideInvitationManager();
    private String rideId;
    private Ride ride;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenInsets.enable(this);
        setContentView(R.layout.activity_ride_invitations);
        ScreenInsets.pad(findViewById(R.id.rideInvitationScroll));
        ((TextView) findViewById(R.id.tvInvitationHeading)).setText(R.string.action_invite_friends);
        findViewById(R.id.btnInvitationBack).setOnClickListener(v -> finish());

        String uid = RideInvitationManager.signedInId();
        rideId = getIntent().getStringExtra(EXTRA_RIDE_ID);
        if (uid == null) {
            finishLoading(R.string.ride_invite_sign_in);
        } else if (rideId == null || rideId.isEmpty()) {
            finishLoading(R.string.error_ride_unavailable);
        } else {
            new RideSearchManager().loadRide(rideId, loaded -> showRide(uid, loaded));
        }
    }

    private void showRide(String uid, Ride loaded) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (loaded == null) {
            finishLoading(R.string.error_ride_unavailable);
        } else if (!uid.equals(loaded.getOrganizer().getId())) {
            finishLoading(R.string.ride_invite_organizer_only);
        } else if (!RideInvitationManager.isOpen(loaded)) {
            finishLoading(RideInvitationManager.checkSeat(loaded, null));
        } else {
            ride = loaded;
            TextView details = findViewById(R.id.tvInvitationRide);
            details.setText(ride.getDisplayInfo());
            details.setVisibility(View.VISIBLE);
            invitations.loadFriends(friends -> {
                if (friends == null || friends.isEmpty()) {
                    finishLoading(friends == null ? R.string.ride_invite_friends_failed : R.string.ride_invite_no_friends);
                } else {
                    invitations.loadPendingInvitees(rideId, pending -> showFriends(friends, pending));
                }
            });
        }
    }

    private void showFriends(List<User> friends, Set<String> pending) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        if (pending == null) {
            finishLoading(R.string.ride_invite_load_failed);
            return;
        }

        LinearLayout rows = findViewById(R.id.invitationRows);
        for (User friend : friends) {
            if (ride.getRiders().contains(friend.getId())) {
                continue;
            }
            View row = getLayoutInflater().inflate(R.layout.item_ride_invitation, rows, false);
            TextView name = row.findViewById(R.id.tvInvitationRowTitle);
            name.setText(friend.getFullName().isEmpty() ? friend.getEmail() : friend.getFullName());
            MaterialButton button = row.findViewById(R.id.btnInvitationPrimary);
            boolean invited = pending.contains(friend.getId());
            button.setText(invited ? R.string.ride_invite_pending : R.string.action_invite_friend);
            button.setEnabled(!invited);
            button.setOnClickListener(v -> send(friend, button));
            rows.addView(row);
        }
        finishLoading(rows.getChildCount() == 0 ? R.string.ride_invite_no_eligible_friends : 0);
    }

    private void send(User friend, MaterialButton button) {
        button.setEnabled(false);
        invitations.send(rideId, friend.getId(), message -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            if (message == R.string.ride_invite_sent || message == R.string.ride_invite_already_pending) {
                button.setText(R.string.ride_invite_pending);
            } else {
                button.setEnabled(true);
            }
        });
    }

    private void finishLoading(int message) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        findViewById(R.id.invitationProgress).setVisibility(View.GONE);
        TextView status = findViewById(R.id.tvInvitationMessage);
        if (message != 0) {
            status.setText(message);
            status.setVisibility(View.VISIBLE);
        }
    }
}
