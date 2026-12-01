package com.example.trojan_rideshare;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Name matching and filtering for user search. No Firestore needed. */
public class UserSearchManagerWhiteBoxTest {

    private static User user(String id, String fullName, String nickname) {
        return new User(id, id + "@usc.edu", "", fullName, nickname, 2027, 0);
    }

    @Test
    public void matchesFullNameIgnoringCase() {
        assertTrue(UserSearchManager.matches(user("a", "Tommy Trojan", ""), "tommy"));
        assertTrue(UserSearchManager.matches(user("a", "Tommy Trojan", ""), "TROJAN"));
    }

    @Test
    public void matchesPartOfName() {
        assertTrue(UserSearchManager.matches(user("a", "Tommy Trojan", ""), "mmy tro"));
    }

    @Test
    public void matchesNicknameOnly() {
        assertTrue(UserSearchManager.matches(user("a", "Thomas Trojan", "Tommy"), "tommy"));
    }

    @Test
    public void queryIsTrimmed() {
        assertTrue(UserSearchManager.matches(user("a", "Tommy Trojan", ""), "  tommy  "));
    }

    @Test
    public void noMatchWhenNameDiffers() {
        assertFalse(UserSearchManager.matches(user("a", "Tommy Trojan", "TT"), "bruin"));
    }

    @Test
    public void blankQueryMatchesNoOne() {
        User u = user("a", "Tommy Trojan", "");
        assertFalse(UserSearchManager.matches(u, ""));
        assertFalse(UserSearchManager.matches(u, "   "));
        assertFalse(UserSearchManager.matches(u, null));
    }

    @Test
    public void nullFieldsDoNotCrash() {
        assertFalse(UserSearchManager.matches(user("a", null, null), "tommy"));
        assertFalse(UserSearchManager.matches(null, "tommy"));
    }

    @Test
    public void filterLeavesOutCurrentUser() {
        List<User> users = Arrays.asList(user("me", "Tommy Trojan", ""), user("them", "Tommy Smith", ""));
        List<User> results = UserSearchManager.filter(users, "tommy", "me");
        assertEquals(1, results.size());
        assertEquals("them", results.get(0).getId());
    }

    @Test
    public void filterSortsByFullNameIgnoringCase() {
        List<User> users = Arrays.asList(
                user("1", "zack Lee", ""), user("2", "Amy Lee", ""), user("3", "bob Lee", ""));
        List<User> results = UserSearchManager.filter(users, "lee", null);
        assertEquals("2", results.get(0).getId());
        assertEquals("3", results.get(1).getId());
        assertEquals("1", results.get(2).getId());
    }

    @Test
    public void filterSkipsNullUsersAndNonMatches() {
        List<User> users = Arrays.asList(null, user("1", "Amy Lee", ""), user("2", "Bob Kim", ""));
        List<User> results = UserSearchManager.filter(users, "amy", null);
        assertEquals(1, results.size());
        assertEquals("1", results.get(0).getId());
    }
}
