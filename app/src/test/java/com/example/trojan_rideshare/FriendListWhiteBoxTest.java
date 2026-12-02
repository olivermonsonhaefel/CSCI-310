package com.example.trojan_rideshare;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

public class FriendListWhiteBoxTest {

    @Test
    public void testFriendConnectionCreation_ordersIdsAlphabetically() {
        FriendConnection connection = FriendConnection.between("user_z", "user_a");
        assertNotNull(connection);
        assertEquals("user_a_user_z", connection.getId());
        assertEquals("user_a", connection.getUserOneId());
        assertEquals("user_z", connection.getUserTwoId());
    }

    @Test
    public void testFriendConnectionCreation_sameUserReturnsNull() {
        assertNull(FriendConnection.between("user_a", "user_a"));
    }

    @Test
    public void testFriendConnectionCreation_nullArgumentsReturnsNull() {
        assertNull(FriendConnection.between(null, "user_b"));
        assertNull(FriendConnection.between("user_a", null));
        assertNull(FriendConnection.between("", ""));
    }

    @Test
    public void testFriendRequestDocumentIdFormat() {
        String docId = FriendRequestManager.documentId("sender123", "recipient456");
        assertEquals("sender123_recipient456", docId);
    }
}
