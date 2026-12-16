package com.locketapp.locket_app.core.services;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import static com.locketapp.locket_app.core.services.RelationshipPolicy.State.*;
public class RelationshipPolicyTest {
    private List<String> list(String... ids) { return Arrays.asList(ids); }
    @Test public void missingArraysAreNotInvitations() {
        assertEquals(NONE,RelationshipPolicy.resolve("a","b",null,null,null,null,null,null));
    }
    @Test public void incomingAndOutgoingAreDifferentStates() {
        assertEquals(SENT,RelationshipPolicy.resolve("a","b",null,null,list("b"),null,null,null));
        assertEquals(RECEIVED,RelationshipPolicy.resolve("a","b",null,null,null,list("a"),null,null));
    }
    @Test public void friendshipOverridesLegacyPendingInvitation() {
        assertEquals(FRIENDS,RelationshipPolicy.resolve("a","b",list("b"),null,list("b"),list("a"),null,null));
    }
    @Test public void blockingAlwaysTakesPrecedence() {
        assertEquals(BLOCKED,RelationshipPolicy.resolve("a","b",list("b"),list("a"),null,null,null,list("a")));
        assertEquals(BLOCKED,RelationshipPolicy.resolve("a","b",null,null,null,null,list("b"),null));
    }
    @Test public void selfCannotBeAFriendTarget() {
        assertEquals(SELF,RelationshipPolicy.resolve("a","a",null,null,null,null,null,null));
    }
    @Test public void pairIdentifierIsSymmetricAndUnambiguous() {
        assertEquals(DirectChatService.pairId("alice","bob"),DirectChatService.pairId("bob","alice"));
        assertNotEquals(DirectChatService.pairId("a_b","c"),DirectChatService.pairId("a","b_c"));
    }
}