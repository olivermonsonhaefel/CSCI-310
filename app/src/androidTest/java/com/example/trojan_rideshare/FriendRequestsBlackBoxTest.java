package com.example.trojan_rideshare;

import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewParent;
import android.widget.ScrollView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;

import org.hamcrest.Matcher;
import org.junit.BeforeClass;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.MethodSorters;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.closeSoftKeyboard;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.assertion.ViewAssertions.doesNotExist;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.GONE;
import static androidx.test.espresso.matcher.ViewMatchers.Visibility.VISIBLE;
import static androidx.test.espresso.matcher.ViewMatchers.hasDescendant;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDescendantOfA;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withEffectiveVisibility;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withParent;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.allOf;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Black-box tests for the Friend Requests screen (invitations received and sent).
 * Uses the same two accounts as JoinRequestBlackBoxTest: espresso@usc.edu (sender)
 * and espresso.rider@usc.edu (recipient). setUp deletes any request or friendship
 * between them, so every run starts clean. The tests build on each other, so they
 * run in name order. Needs internet.
 */
@RunWith(AndroidJUnit4.class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class FriendRequestsBlackBoxTest {

    private static final long TIMEOUT_MS = 30_000;
    private static final String PASSWORD = "espresso";
    private static final String SENDER_EMAIL = "espresso@usc.edu";
    private static final String RECIPIENT_EMAIL = "espresso.rider@usc.edu";
    private static final String RECIPIENT_NAME = "Espresso Rider";

    private static User sender;
    private static User recipient;

    // Look up both user ids, then remove anything left between them by an earlier run
    @BeforeClass
    public static void setUp() throws Exception {
        if (!trySignIn(RECIPIENT_EMAIL)) {
            registerRecipient(); // first run only: the second account doesn't exist yet
        }
        recipient = AuthManager.getInstance().getCurrentUser();
        signIn(SENDER_EMAIL);
        sender = AuthManager.getInstance().getCurrentUser();

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        await(db.collection("friendRequests")
                .document(FriendRequestManager.documentId(sender.getId(), recipient.getId())).delete());
        await(db.collection("friendRequests")
                .document(FriendRequestManager.documentId(recipient.getId(), sender.getId())).delete());
        await(db.collection(FriendConnection.COLLECTION)
                .document(FriendConnection.between(sender.getId(), recipient.getId()).getId()).delete());
    }

    // B1: the Friend Requests button in the People section of Home opens the screen with both sections
    @Test
    public void b1_mainScreenButtonOpensFriendRequests() throws Exception {
        signIn(SENDER_EMAIL);
        try (ActivityScenario<MainActivity> ignored = ActivityScenario.launch(MainActivity.class)) {
            onView(withId(R.id.btnFriendRequests)).perform(scrollIntoView(), click());

            waitUntil(() -> onView(withText("Invitations Received")).check(matches(isDisplayed())));
            onView(withId(R.id.tvSentHeading)).perform(scrollIntoView())
                    .check(matches(withText("Invitations Sent")));
        }
    }

    // B2: a request sent from Find Friends is listed under Invitations Sent as Pending
    @Test
    public void b2_sentRequestIsListedAsPending() throws Exception {
        signIn(SENDER_EMAIL);
        try (ActivityScenario<FindFriendsActivity> ignored = ActivityScenario.launch(FindFriendsActivity.class)) {
            onView(withId(R.id.etSearch)).perform(replaceText(RECIPIENT_NAME), closeSoftKeyboard());
            onView(withId(R.id.btnSearch)).perform(click());

            Matcher<View> result = allOf(withParent(withId(R.id.resultsContainer)),
                    hasDescendant(withText(RECIPIENT_EMAIL)));
            waitUntil(() -> onView(result).check(matches(isDisplayed())));
            onView(allOf(withId(R.id.btnAddFriend), isDescendantOfA(result))).perform(scrollIntoView(), click());
            waitUntil(() -> onView(allOf(withId(R.id.btnAddFriend), isDescendantOfA(result)))
                    .check(matches(withText("Request Sent"))));
        }
        try (ActivityScenario<FriendRequestsActivity> ignored = ActivityScenario.launch(FriendRequestsActivity.class)) {
            Matcher<View> row = sentRow(RECIPIENT_EMAIL);
            waitUntil(() -> onView(row).check(matches(hasDescendant(withText("Status: Pending")))));
        }
    }

    // B3: the recipient sees the invitation under Invitations Received; rejecting removes it
    @Test
    public void b3_recipientRejectsInvitation() throws Exception {
        signIn(RECIPIENT_EMAIL);
        try (ActivityScenario<FriendRequestsActivity> ignored = ActivityScenario.launch(FriendRequestsActivity.class)) {
            Matcher<View> row = receivedRow(SENDER_EMAIL);
            waitUntil(() -> onView(row).check(matches(isDisplayed())));

            onView(allOf(withId(R.id.btnReject), isDescendantOfA(row))).perform(scrollIntoView(), click());
            waitUntil(() -> onView(row).check(doesNotExist()));
        }
    }

    // B4: once rejected, the invitation is no longer pending, so it leaves the sender's sent list
    @Test
    public void b4_rejectedInvitationLeavesSentList() throws Exception {
        signIn(SENDER_EMAIL);
        try (ActivityScenario<FriendRequestsActivity> ignored = ActivityScenario.launch(FriendRequestsActivity.class)) {
            waitUntil(() -> onView(withId(R.id.progressBar)).check(matches(withEffectiveVisibility(GONE))));
            onView(sentRow(RECIPIENT_EMAIL)).check(doesNotExist());
        }
    }

    // B5: a rejected request can be sent again; accepting it removes the row and makes them friends
    @Test
    public void b5_resentInvitationIsAcceptedAndUsersBecomeFriends() throws Exception {
        signIn(SENDER_EMAIL);
        assertEquals(FriendRequestManager.MSG_SENT, sendRequest(sender, recipient));

        signIn(RECIPIENT_EMAIL);
        try (ActivityScenario<FriendRequestsActivity> ignored = ActivityScenario.launch(FriendRequestsActivity.class)) {
            Matcher<View> row = receivedRow(SENDER_EMAIL);
            waitUntil(() -> onView(row).check(matches(isDisplayed())));

            onView(allOf(withId(R.id.btnAccept), isDescendantOfA(row))).perform(scrollIntoView(), click());
            waitUntil(() -> onView(row).check(doesNotExist()));
        }
        DocumentSnapshot friendship = await(FirebaseFirestore.getInstance().collection(FriendConnection.COLLECTION)
                .document(FriendConnection.between(sender.getId(), recipient.getId()).getId()).get());
        assertTrue("Accepting should create the friendship", friendship.exists());
    }

    // ---- helpers ----

    private static Matcher<View> sentRow(String email) {
        return allOf(withParent(withId(R.id.sentContainer)), hasDescendant(withText(email)));
    }

    private static Matcher<View> receivedRow(String email) {
        return allOf(withParent(withId(R.id.receivedContainer)), hasDescendant(withText(email)));
    }

    private static String sendRequest(User from, User to) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> message = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                new FriendRequestManager().sendRequest(from, to, result -> {
                    message.set(result);
                    done.countDown();
                }));
        assertTrue("Sending the friend request timed out", done.await(TIMEOUT_MS, TimeUnit.MILLISECONDS));
        return message.get();
    }

    private static <T> T await(com.google.android.gms.tasks.Task<T> task) throws Exception {
        return Tasks.await(task, TIMEOUT_MS, TimeUnit.MILLISECONDS);
    }

    private static void signIn(String email) throws InterruptedException {
        assertTrue("Could not log in as " + email, trySignIn(email));
    }

    private static boolean trySignIn(String email) throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        AtomicBoolean success = new AtomicBoolean(false);
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                AuthManager.getInstance().authenticateUserByPassword(email, PASSWORD, ok -> {
                    success.set(ok);
                    done.countDown();
                }));
        return done.await(TIMEOUT_MS, TimeUnit.MILLISECONDS) && success.get();
    }

    private static void registerRecipient() throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> result = new AtomicReference<>();
        InstrumentationRegistry.getInstrumentation().runOnMainSync(() ->
                AuthManager.getInstance().registerUserWithStatus(RECIPIENT_NAME, RECIPIENT_EMAIL,
                        9990000310L, 2027, PASSWORD, "Rider", status -> {
                            result.set(status);
                            done.countDown();
                        }));
        assertTrue("Registration timed out", done.await(TIMEOUT_MS, TimeUnit.MILLISECONDS));
        assertEquals("Could not register " + RECIPIENT_EMAIL, "SUCCESS", result.get());
    }

    /** Firestore answers asynchronously, so retry the check until it passes or times out. */
    private static void waitUntil(Runnable check) {
        long deadline = SystemClock.uptimeMillis() + TIMEOUT_MS;
        while (true) {
            try {
                check.run();
                return;
            } catch (Throwable notYet) {
                if (SystemClock.uptimeMillis() > deadline) throw notYet;
                SystemClock.sleep(250);
            }
        }
    }

    /** Same workaround as the other black-box suites: Espresso's scrollTo() fails on the API 37 emulator. */
    private static ViewAction scrollIntoView() {
        return new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return allOf(withEffectiveVisibility(VISIBLE), isDescendantOfA(isAssignableFrom(ScrollView.class)));
            }

            @Override
            public String getDescription() {
                return "scroll the enclosing ScrollView to the view";
            }

            @Override
            public void perform(UiController uiController, View view) {
                ViewParent parent = view.getParent();
                while (!(parent instanceof ScrollView)) {
                    parent = parent.getParent();
                }
                ScrollView scrollView = (ScrollView) parent;
                Rect rect = new Rect();
                view.getDrawingRect(rect);
                scrollView.offsetDescendantRectToMyCoords(view, rect);
                scrollView.scrollTo(0, Math.max(0, rect.top - scrollView.getHeight() / 3));
                uiController.loopMainThreadUntilIdle();
            }
        };
    }
}