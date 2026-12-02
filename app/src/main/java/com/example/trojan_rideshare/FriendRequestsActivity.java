package com.example.trojan_rideshare;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;

/**
 * Lists the user's friend invitations in two sections:
 * - "Invitations Received": Pending requests sent to this user, which they can accept or reject
 *   (FriendRequestManager.getRequests, acceptRequest, rejectRequest).
 * - "Invitations Sent": requests this user sent that are still waiting for an answer
 *   (FriendRequestManager.getSentRequests, filtered to Pending).
 * Tapping a person opens their profile. Both lists reload after every accept or reject.
 */
public class FriendRequestsActivity extends AppCompatActivity {

    private static final String DATE_FORMAT = "EEE, MMM d, yyyy · h:mm a";

    private ProgressBar progressBar;
    private TextView tvReceivedMessage;
    private LinearLayout receivedContainer;
    private TextView tvSentMessage;
    private LinearLayout sentContainer;

    private AuthManager authManager;
    private FriendRequestManager friendRequestManager;

    private int loadsInProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenInsets.enable(this);
        setContentView(R.layout.activity_friend_requests);
        ScreenInsets.pad(findViewById(R.id.friendRequestsScroll));

        authManager = AuthManager.getInstance();
        if (authManager.getCurrentUser() == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        friendRequestManager = new FriendRequestManager();

        progressBar = findViewById(R.id.progressBar);
        tvReceivedMessage = findViewById(R.id.tvReceivedMessage);
        receivedContainer = findViewById(R.id.receivedContainer);
        tvSentMessage = findViewById(R.id.tvSentMessage);
        sentContainer = findViewById(R.id.sentContainer);
        findViewById(R.id.tvBack).setOnClickListener(v -> finish());
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (friendRequestManager != null) {
            loadAll();
        }
    }

    private void loadAll() {
        loadReceived();
        loadSent();
    }

    // ---- Invitations Received ----

    private void loadReceived() {
        startLoading();
        friendRequestManager.getRequests(authManager.getCurrentUser(), requests -> {
            if (requests != null) {
                showReceived(requests);
            }
            finishLoading(requests == null);
        });
    }

    private void showReceived(List<FriendRequest> requests) {
        receivedContainer.removeAllViews();
        showEmptyMessage(tvReceivedMessage, requests.isEmpty(), R.string.no_friend_invitations_received);

        SimpleDateFormat format = new SimpleDateFormat(DATE_FORMAT, Locale.US);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (FriendRequest request : requests) {
            View row = inflater.inflate(R.layout.item_friend_request, receivedContainer, false);
            bindPerson(row, request.getSender(), request, format, R.string.label_invited_on);

            View actions = row.findViewById(R.id.actionsRow);
            actions.setVisibility(View.VISIBLE);
            MaterialButton btnAccept = row.findViewById(R.id.btnAccept);
            MaterialButton btnReject = row.findViewById(R.id.btnReject);
            btnAccept.setOnClickListener(v -> accept(request, btnAccept, btnReject));
            btnReject.setOnClickListener(v -> reject(request, btnAccept, btnReject));
            receivedContainer.addView(row);
        }
    }

    private void accept(FriendRequest request, MaterialButton btnAccept, MaterialButton btnReject) {
        User user = authManager.getCurrentUser();
        String error = FriendRequestManager.checkCanAccept(user != null ? user.getId() : null,
                request.getRecipient().getId(), request.getStatus());
        if (error != null) {
            Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            return;
        }
        setEnabled(false, btnAccept, btnReject);
        progressBar.setVisibility(View.VISIBLE);
        friendRequestManager.acceptRequest(request, user, success -> afterAction(success,
                getString(R.string.msg_friend_request_accepted, displayName(request.getSender())),
                R.string.error_accept_friend_request, btnAccept, btnReject));
    }

    // A rejected request can be sent again later, so no confirmation is needed
    private void reject(FriendRequest request, MaterialButton btnAccept, MaterialButton btnReject) {
        User user = authManager.getCurrentUser();
        String error = FriendRequestManager.checkCanReject(user != null ? user.getId() : null,
                request.getRecipient().getId(), request.getStatus());
        if (error != null) {
            Toast.makeText(this, error, Toast.LENGTH_LONG).show();
            return;
        }
        setEnabled(false, btnAccept, btnReject);
        progressBar.setVisibility(View.VISIBLE);
        friendRequestManager.rejectRequest(request, user, success -> afterAction(success,
                getString(R.string.msg_friend_request_rejected),
                R.string.error_reject_friend_request, btnAccept, btnReject));
    }

    // ---- Invitations Sent ----

    private void loadSent() {
        startLoading();
        friendRequestManager.getSentRequests(authManager.getCurrentUser(), requests -> {
            if (requests != null) {
                showSent(FriendRequestManager.filterByStatus(requests, RequestStatus.PENDING));
            }
            finishLoading(requests == null);
        });
    }

    private void showSent(List<FriendRequest> requests) {
        sentContainer.removeAllViews();
        showEmptyMessage(tvSentMessage, requests.isEmpty(), R.string.no_friend_invitations_sent);

        SimpleDateFormat format = new SimpleDateFormat(DATE_FORMAT, Locale.US);
        LayoutInflater inflater = LayoutInflater.from(this);
        for (FriendRequest request : requests) {
            View row = inflater.inflate(R.layout.item_friend_request, sentContainer, false);
            bindPerson(row, request.getRecipient(), request, format, R.string.label_sent_on);

            TextView tvStatus = row.findViewById(R.id.tvStatus);
            tvStatus.setText(getString(R.string.label_invitation_status,
                    RequestStatus.PENDING.toString()));
            tvStatus.setVisibility(View.VISIBLE);
            sentContainer.addView(row);
        }
    }

    // ---- Shared helpers ----

    /** Fills the name, nickname, email and date lines for the other person on a request card. */
    private void bindPerson(View row, User person, FriendRequest request, SimpleDateFormat format,
                            int dateLabelId) {
        ((TextView) row.findViewById(R.id.tvName)).setText(person.getFullName());

        TextView tvNickname = row.findViewById(R.id.tvNickname);
        String nickname = person.getNickname();
        if (nickname != null && !nickname.isEmpty() && !nickname.equals(person.getFullName())) {
            tvNickname.setText(getString(R.string.label_nickname_quoted, nickname));
        } else {
            tvNickname.setVisibility(View.GONE);
        }

        TextView tvEmail = row.findViewById(R.id.tvEmail);
        if (person.getEmail() != null && !person.getEmail().isEmpty()) {
            tvEmail.setText(person.getEmail());
        } else {
            tvEmail.setVisibility(View.GONE);
        }

        TextView tvDate = row.findViewById(R.id.tvDate);
        if (request.getDateRequested() != null) {
            tvDate.setText(getString(dateLabelId, format.format(request.getDateRequested())));
        } else {
            tvDate.setVisibility(View.GONE);
        }

        row.findViewById(R.id.personInfo).setOnClickListener(v -> {
            Intent intent = new Intent(this, ProfileActivity.class);
            intent.putExtra(ProfileActivity.EXTRA_USER_ID, person.getId());
            startActivity(intent);
        });
    }

    private void afterAction(boolean success, String successMessage, int errorMessageId,
                             MaterialButton... buttons) {
        progressBar.setVisibility(View.GONE);
        if (success) {
            Toast.makeText(this, successMessage, Toast.LENGTH_LONG).show();
            loadAll();
        } else {
            Toast.makeText(this, errorMessageId, Toast.LENGTH_LONG).show();
            setEnabled(true, buttons);
        }
    }

    private void startLoading() {
        loadsInProgress++;
        progressBar.setVisibility(View.VISIBLE);
    }

    private void finishLoading(boolean failed) {
        loadsInProgress--;
        if (loadsInProgress <= 0) {
            loadsInProgress = 0;
            progressBar.setVisibility(View.GONE);
        }
        if (failed) {
            Toast.makeText(this, R.string.error_load_friend_invitations, Toast.LENGTH_LONG).show();
        }
    }

    private void showEmptyMessage(TextView message, boolean empty, int emptyTextId) {
        message.setText(empty ? getString(emptyTextId) : "");
        message.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private static void setEnabled(boolean enabled, MaterialButton... buttons) {
        for (MaterialButton button : buttons) {
            button.setEnabled(enabled);
        }
    }

    private static String displayName(User user) {
        String nickname = user.getNickname();
        return nickname != null && !nickname.isEmpty() ? nickname : user.getFullName();
    }
}