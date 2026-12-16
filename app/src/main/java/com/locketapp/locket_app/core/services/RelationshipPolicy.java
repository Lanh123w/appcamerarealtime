package com.locketapp.locket_app.core.services;

import java.util.Collection;

public final class RelationshipPolicy {
    public enum State { SELF, FRIENDS, RECEIVED, SENT, NONE, BLOCKED }
    private RelationshipPolicy() {}
    public static boolean contains(Collection<String> list, String uid) { return list != null && list.contains(uid); }
    public static State resolve(String me, String other, Collection<String> myFriends, Collection<String> theirFriends,
                                Collection<String> mySent, Collection<String> theirSent, Collection<String> myBlocked, Collection<String> theirBlocked) {
        if (me == null || other == null || me.equals(other)) return State.SELF;
        if (contains(myBlocked, other) || contains(theirBlocked, me)) return State.BLOCKED;
        if (contains(myFriends, other) || contains(theirFriends, me)) return State.FRIENDS;
        if (contains(theirSent, me)) return State.RECEIVED;
        if (contains(mySent, other)) return State.SENT;
        return State.NONE;
    }
}
