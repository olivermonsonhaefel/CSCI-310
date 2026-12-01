package com.example.trojan_rideshare;

import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Search users by name and send any of them a friend request.
 * Searching uses UserSearchManager; sending uses FriendRequestManager.sendRequest,
 * which enforces the rules and returns the message shown to the user.
 */
public class FindFriendsActivity extends AppCompatActivity {

    private TextInputEditText etSearch;
    private ProgressBar progressBar;
    private TextView tvMessage;
    private LinearLayout resultsContainer;

    private User currentUser;
    private UserSearchManager userSearchManager;
    private FriendRequestManager friendRequestManager;

    /** Status of the request this user sent to each recipient id (PENDING / ACCEPTED / REJECTED). */
    private final Map<String, String> sentStatus = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ScreenInsets.enable(this);
        setContentView(R.layout.activity_find_friends);
        ScreenInsets.pad(findViewById(R.id.findFriendsScroll));

        currentUser = AuthManager.getInstance().getCurrentUser();
        if (currentUser == null) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }

        userSearchManager = new UserSearchManager();
        friendRequestManager = new FriendRequestManager();

        etSearch = findViewById(R.id.etSearch);
        progressBar = findViewById(R.id.progressBar);
        tvMessage = findViewById(R.id.tvMessage);
        resultsContainer = findViewById(R.id.resultsContainer);

        MaterialButton btnSearch = findViewById(R.id.btnSearch);
        btnSearch.setOnClickListener(v -> search());
        etSearch.setOnEditorActionListener((v, actionId, event) -> {
            boolean enter = event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER
                    && event.getAction() == KeyEvent.ACTION_DOWN;
            if (actionId == EditorInfo.IME_ACTION_SEARCH || enter) {
                search();
                return true;
            }
            return false;
        });

        findViewById(R.id.tvBack).setOnClickListener(v -> finish());
        showMessage(getString(R.string.find_friends_prompt));
    }

    private void search() {
        String query = etSearch.getText() != null ? etSearch.getText().toString().trim() : "";
        hideKeyboard();
        if (query.isEmpty()) {
            resultsContainer.removeAllViews();
            showMessage(getString(R.string.find_friends_prompt));
            return;
        }
        progressBar.setVisibility(View.VISIBLE);
        tvMessage.setVisibility(View.GONE);

        // Load sent requests first so each result shows the right button state
        friendRequestManager.getSentRequests(currentUser, requests -> {
            sentStatus.clear();
            if (requests != null) {
                for (FriendRequest request : requests) {
                    sentStatus.put(request.getRecipient().getId(), request.getStatus());
                }
            }
            userSearchManager.searchUsersByName(query, currentUser, users -> {
                progressBar.setVisibility(View.GONE);
                if (users == null) {
                    resultsContainer.removeAllViews();
                    showMessage(getString(R.string.error_search_users));
                    return;
                }
                showResults(users);
            });
        });
    }

    private void showResults(List<User> users) {
        resultsContainer.removeAllViews();
        if (users.isEmpty()) {
            showMessage(getString(R.string.no_users_found));
            return;
        }
        tvMessage.setVisibility(View.GONE);

        LayoutInflater inflater = LayoutInflater.from(this);
        for (User user : users) {
            View row = inflater.inflate(R.layout.item_user_result, resultsContainer, false);

            ((TextView) row.findViewById(R.id.tvName)).setText(user.getFullName());
            TextView tvNickname = row.findViewById(R.id.tvNickname);
            if (user.getNickname() != null && !user.getNickname().equals(user.getFullName())) {
                tvNickname.setText(getString(R.string.label_nickname_quoted, user.getNickname()));
            } else {
                tvNickname.setVisibility(View.GONE);
            }
            ((TextView) row.findViewById(R.id.tvEmail)).setText(user.getEmail());
            TextView tvGradYear = row.findViewById(R.id.tvGradYear);
            if (user.getGraduationYear() > 0) {
                tvGradYear.setText(getString(R.string.label_grad_year, user.getGraduationYear()));
            } else {
                tvGradYear.setVisibility(View.GONE);
            }

            MaterialButton btnAdd = row.findViewById(R.id.btnAddFriend);
            applyButtonState(btnAdd, sentStatus.get(user.getId()));
            btnAdd.setOnClickListener(v -> sendRequest(user, btnAdd));

            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, ProfileActivity.class);
                intent.putExtra(ProfileActivity.EXTRA_USER_ID, user.getId());
                startActivity(intent);
            });

            resultsContainer.addView(row);
        }
    }

    private void sendRequest(User recipient, MaterialButton button) {
        button.setEnabled(false);
        friendRequestManager.sendRequest(currentUser, recipient, message -> {
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            if (FriendRequestManager.MSG_SENT.equals(message)
                    || FriendRequestManager.MSG_ALREADY_PENDING.equals(message)) {
                sentStatus.put(recipient.getId(), RequestStatus.PENDING.name());
                applyButtonState(button, RequestStatus.PENDING.name());
            } else if (FriendRequestManager.MSG_ALREADY_ACCEPTED.equals(message)) {
                applyButtonState(button, RequestStatus.ACCEPTED.name());
            } else {
                button.setEnabled(true);
            }
        });
    }

    /** Pending shows "Request Sent", Accepted shows "Friends"; anything else can be sent. */
    private void applyButtonState(MaterialButton button, String status) {
        if (RequestStatus.PENDING.name().equals(status)) {
            button.setText(R.string.action_request_sent);
            button.setEnabled(false);
        } else if (RequestStatus.ACCEPTED.name().equals(status)) {
            button.setText(R.string.label_friends);
            button.setEnabled(false);
        } else {
            button.setText(R.string.action_add_friend);
            button.setEnabled(true);
        }
    }

    private void showMessage(String text) {
        tvMessage.setText(text);
        tvMessage.setVisibility(View.VISIBLE);
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null && etSearch != null) {
            imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
        }
    }
}
