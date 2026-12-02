package com.example.trojan_rideshare;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.text.DateFormat;
import java.util.List;

public class RideInvitationsActivity extends AppCompatActivity {
    private final RideInvitationManager invitations = new RideInvitationManager();
    private LinearLayout rows;
    private TextView message;
    private String uid;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenInsets.enable(this);
        setContentView(R.layout.activity_ride_invitations);
        ScreenInsets.pad(findViewById(R.id.rideInvitationScroll));
        findViewById(R.id.btnInvitationBack).setOnClickListener(v -> finish());

        rows = findViewById(R.id.invitationRows);
        message = findViewById(R.id.tvInvitationMessage);
        uid = RideInvitationManager.signedInId();
        if (uid == null) {
            findViewById(R.id.invitationProgress).setVisibility(View.GONE);
            showMessage(R.string.ride_invite_sign_in);
        } else {
            invitations.loadIncoming(this::showInvitations);
        }
    }

    private void showInvitations(List<RideInvitation> incoming) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        findViewById(R.id.invitationProgress).setVisibility(View.GONE);
        if (incoming == null || incoming.isEmpty()) {
            showMessage(incoming == null ? R.string.ride_invite_load_failed : R.string.ride_invite_empty);
            return;
        }

        for (RideInvitation invitation : incoming) {
            View row = getLayoutInflater().inflate(R.layout.item_ride_invitation, rows, false);
            TextView title = row.findViewById(R.id.tvInvitationRowTitle);
            TextView details = row.findViewById(R.id.tvInvitationRowDetails);
            TextView status = row.findViewById(R.id.tvInvitationRowStatus);
            MaterialButton accept = row.findViewById(R.id.btnInvitationPrimary);
            MaterialButton decline = row.findViewById(R.id.btnInvitationSecondary);
            if (invitation.ride == null) {
                title.setText(R.string.ride_invite_unavailable_title);
            } else {
                title.setText(invitation.ride.getTitle());
                if (invitation.ride.getDepartureTime() != null
                        && invitation.ride.getOrganizer().getId().equals(invitation.organizerId)) {
                    Ride ride = invitation.ride;
                    User organizer = ride.getOrganizer();
                    String organizerName = organizer.getNickname() == null || organizer.getNickname().isEmpty()
                            ? organizer.getFullName() : organizer.getNickname();
                    String route = getString(R.string.label_route, ride.getOrigin().getPOIName(),
                            ride.getDestination().getPOIName());
                    String departure = DateFormat.getDateTimeInstance().format(ride.getDepartureTime());
                    details.setText(getString(R.string.ride_invite_details, organizerName, route, departure));
                    details.setVisibility(View.VISIBLE);
                }
            }

            accept.setText(R.string.action_accept);
            accept.setOnClickListener(v -> respond(invitation, true, row));
            decline.setVisibility(View.VISIBLE);
            decline.setOnClickListener(v -> respond(invitation, false, row));
            int error = invitation.acceptanceError(uid);
            if (error != 0) {
                accept.setEnabled(false);
                status.setText(error);
                status.setVisibility(View.VISIBLE);
            }
            rows.addView(row);
        }
    }

    private void respond(RideInvitation invitation, boolean accepted, View row) {
        MaterialButton accept = row.findViewById(R.id.btnInvitationPrimary);
        MaterialButton decline = row.findViewById(R.id.btnInvitationSecondary);
        accept.setEnabled(false);
        decline.setEnabled(false);
        invitations.respond(invitation.id, accepted, result -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            Toast.makeText(this, result, Toast.LENGTH_LONG).show();
            if (result == R.string.ride_invite_accepted || result == R.string.ride_invite_declined
                    || result == R.string.ride_invite_answered) {
                rows.removeView(row);
                if (rows.getChildCount() == 0) {
                    showMessage(R.string.ride_invite_empty);
                }
                return;
            }
            int error = invitation.acceptanceError(uid);
            if (result == R.string.ride_invite_already_joined || result == R.string.ride_invite_full
                    || result == R.string.error_ride_unavailable) {
                error = result;
            }
            TextView status = row.findViewById(R.id.tvInvitationRowStatus);
            if (error != 0) {
                status.setText(error);
                status.setVisibility(View.VISIBLE);
            }
            accept.setEnabled(error == 0);
            decline.setEnabled(true);
        });
    }

    private void showMessage(int text) {
        message.setText(text);
        message.setVisibility(View.VISIBLE);
    }
}
