package com.example.trojan_rideshare;

import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.NoMatchingRootException;
import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.espresso.ViewInteraction;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;

import org.hamcrest.Matcher;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.isEnabled;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withParent;
import static androidx.test.espresso.matcher.ViewMatchers.withSubstring;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.not;

/** Firebase supplies isolated fixtures. All feature actions and assertions go through the app UI. */
@RunWith(AndroidJUnit4.class)
public class RideInvitationBlackBoxTest {
    private static final long TIMEOUT_MS = 20_000;
    private static final String FRIEND_NAME = "Ride Invite Friend";
    private static final String NON_FRIEND_NAME = "Ride Invite Nonfriend";

    private final FirebaseAuth auth = FirebaseAuth.getInstance();
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final String testId = UUID.randomUUID().toString();
    private final String rideTitle = "Invite test " + testId;
    private final String password = UUID.randomUUID().toString();
    private final List<User> accounts = new ArrayList<>();
    private User organizer;
    private User friend;
    private DocumentReference rideRef;
    private DocumentReference friendshipRef;
    private DocumentReference inviteRef;
    private DocumentReference nonFriendRef;

    @Before
    public void createFixtures() throws Exception {
        organizer = createAccount("Ride Invite Organizer");
        friend = createAccount(FRIEND_NAME);
        signIn(organizer);

        String organizerId = organizer.getId();
        String friendId = friend.getId();
        String first = organizerId.compareTo(friendId) < 0 ? organizerId : friendId;
        String second = first.equals(organizerId) ? friendId : organizerId;
        String friendshipId = first + "_" + second;
        Map<String, Object> friendship = new HashMap<>();
        friendship.put("id", friendshipId);
        friendship.put("userOneId", first);
        friendship.put("userTwoId", second);

        rideRef = db.collection("rides").document(testId);
        friendshipRef = db.collection("friends").document(friendshipId);
        inviteRef = db.collection("rideInvitations").document(testId + "_" + friendId);
        Ride ride = new Ride(testId, organizer, rideTitle, new Location("USC", 34.02, -118.29),
                new Location("LAX", 33.94, -118.41),
                new Date(System.currentTimeMillis() + TimeUnit.DAYS.toMillis(2)),
                2, 20.00, "", Collections.singletonList(organizerId), "ON_TIME");
        WriteBatch batch = db.batch();
        batch.set(rideRef, RideManager.toMap(ride));
        batch.set(friendshipRef, friendship);
        await(batch.commit());
    }

    @After
    public void deleteFixtures() throws Exception {
        try {
            if (rideRef != null) {
                signIn(organizer);
                WriteBatch batch = db.batch();
                batch.delete(inviteRef);
                batch.delete(rideRef);
                batch.delete(friendshipRef);
                if (nonFriendRef != null) {
                    batch.delete(nonFriendRef);
                }
                await(batch.commit());
            }
        } finally {
            try {
                for (User account : accounts) {
                    signIn(account);
                    await(db.collection("users").document(account.getId()).delete());
                    await(auth.getCurrentUser().delete());
                }
            } finally {
                auth.signOut();
            }
        }
    }

    @Test
    public void organizerCanSendOnlyToFriendsAndPendingInvitePersists() throws Exception {
        nonFriendRef = db.collection("users").document("non-friend-" + testId);
        await(nonFriendRef.set(Collections.singletonMap("fullName", NON_FRIEND_NAME)));

        sendInvitation();

        try (ActivityScenario<RideHistoryActivity> ignored = ActivityScenario.launch(RideHistoryActivity.class)) {
            openFriendPicker();
            waitFor(onView(withText(FRIEND_NAME)), withEffectiveVisibility(VISIBLE));
            waitFor(onView(withId(R.id.btnInvitationPrimary)), allOf(withText(R.string.ride_invite_pending),
                    not(isEnabled())));
            onView(withText(NON_FRIEND_NAME)).check(doesNotExist());
            closeInvitationScreen();
        }

        signIn(friend);
        try (ActivityScenario<RideHistoryActivity> ignored = ActivityScenario.launch(RideHistoryActivity.class)) {
            waitFor(onView(withText(R.string.no_upcoming_rides)), withEffectiveVisibility(VISIBLE));
            onView(withText(rideTitle)).check(doesNotExist());
        }
    }

    @Test
    public void acceptingInvitationAddsRideToRecipientsUpcomingRides() throws Exception {
        sendInvitation();
        signIn(friend);

        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.btnRideInvitations)).perform(reveal(), click());
            waitFor(onView(withText(rideTitle)), withEffectiveVisibility(VISIBLE));
            waitFor(onView(withText(R.string.action_accept)), isEnabled()).perform(reveal(), click());
            waitFor(onView(withText(R.string.ride_invite_empty)), withEffectiveVisibility(VISIBLE));
            closeInvitationScreen();
        }

        try (ActivityScenario<RideHistoryActivity> ignored = ActivityScenario.launch(RideHistoryActivity.class)) {
            waitFor(onView(allOf(withId(R.id.tvRideTitle), withText(rideTitle))),
                    withEffectiveVisibility(VISIBLE)).perform(reveal()).check(matches(isDisplayed()));
            onView(allOf(withId(R.id.tvStatus), withParent(hasDescendant(withText(rideTitle)))))
                    .check(matches(withSubstring("(2/2 riders)")));
        }
    }

    @Test
    public void decliningInvitationRemovesItWithoutJoiningTheRide() throws Exception {
        sendInvitation();
        signIn(friend);

        try (ActivityScenario<RideInvitationsActivity> ignored = ActivityScenario.launch(RideInvitationsActivity.class)) {
            waitFor(onView(withText(rideTitle)), withEffectiveVisibility(VISIBLE));
            waitFor(onView(withText(R.string.action_decline_ride_invite)), isEnabled()).perform(reveal(), click());
            waitFor(onView(withText(R.string.ride_invite_empty)), withEffectiveVisibility(VISIBLE));
        }

        try (ActivityScenario<RideInvitationsActivity> ignored = ActivityScenario.launch(RideInvitationsActivity.class)) {
            waitFor(onView(withText(R.string.ride_invite_empty)), withEffectiveVisibility(VISIBLE));
        }
        try (ActivityScenario<RideHistoryActivity> ignored = ActivityScenario.launch(RideHistoryActivity.class)) {
            waitFor(onView(withText(R.string.no_upcoming_rides)), withEffectiveVisibility(VISIBLE));
            onView(withText(rideTitle)).check(doesNotExist());
        }
    }

    @Test
    public void invitationCannotBeAcceptedAfterTheLastSeatIsTaken() throws Exception {
        sendInvitation();
        await(rideRef.update("riders", Arrays.asList(organizer.getId(), "other-rider-" + testId),
                "numOfRiders", 2, "capacityStatus", "FULL"));
        signIn(friend);

        try (ActivityScenario<RideInvitationsActivity> ignored = ActivityScenario.launch(RideInvitationsActivity.class)) {
            waitFor(onView(withText(rideTitle)), withEffectiveVisibility(VISIBLE));
            waitFor(onView(withText(R.string.ride_invite_full)), withEffectiveVisibility(VISIBLE));
            onView(withText(R.string.action_accept)).check(matches(not(isEnabled())));
            onView(withText(R.string.action_decline_ride_invite)).check(matches(isEnabled()));
        }
    }

    private void sendInvitation() {
        try (ActivityScenario<RideHistoryActivity> ignored = ActivityScenario.launch(RideHistoryActivity.class)) {
            openFriendPicker();
            waitFor(onView(withText(FRIEND_NAME)), withEffectiveVisibility(VISIBLE));
            waitFor(onView(withText(R.string.action_invite_friend)), isEnabled()).perform(reveal(), click());
            waitFor(onView(withId(R.id.btnInvitationPrimary)), allOf(withText(R.string.ride_invite_pending),
                    not(isEnabled())));
            closeInvitationScreen();
        }
    }

    private void openFriendPicker() {
        waitFor(onView(allOf(withId(R.id.tvRideTitle), withText(rideTitle))),
                withEffectiveVisibility(VISIBLE)).perform(reveal(), click());
        waitFor(onView(withId(R.id.btnInviteFriends)).inRoot(isDialog()), withEffectiveVisibility(VISIBLE))
                .perform(reveal(), click());
    }

    private static void closeInvitationScreen() {
        onView(withId(R.id.btnInvitationBack)).perform(reveal(), click());
    }

    private User createAccount(String name) throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String uid = await(auth.createUserWithEmailAndPassword(email, password)).getUser().getUid();
        User user = new User(uid, email, "", name, name, 2027, 0);
        accounts.add(user);

        Map<String, Object> profile = new HashMap<>();
        profile.put("id", uid);
        profile.put("email", email);
        profile.put("fullName", name);
        profile.put("nickname", name);
        await(db.collection("users").document(uid).set(profile));
        return user;
    }

    private void signIn(User account) throws Exception {
        await(auth.signInWithEmailAndPassword(account.getEmail(), password));
    }

    private static <T> T await(Task<T> task) throws Exception {
        return Tasks.await(task, TIMEOUT_MS, TimeUnit.MILLISECONDS);
    }

    private static ViewInteraction waitFor(ViewInteraction view, Matcher<View> condition) {
        long deadline = SystemClock.uptimeMillis() + TIMEOUT_MS;
        while (true) {
            try {
                view.check(matches(condition));
                return view;
            } catch (NoMatchingRootException | NoMatchingViewException | AssertionError pending) {
                if (SystemClock.uptimeMillis() >= deadline) {
                    throw pending;
                }
                SystemClock.sleep(100);
            }
        }
    }

    private static ViewAction reveal() {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return withEffectiveVisibility(VISIBLE);
            }

            @Override
            public String getDescription() {
                return "scroll the view into the viewport";
            }

            @Override
            public void perform(UiController controller, View view) {
                Rect bounds = new Rect();
                view.getDrawingRect(bounds);
                view.requestRectangleOnScreen(bounds, true);
                controller.loopMainThreadUntilIdle();
            }
        };
    }
}
