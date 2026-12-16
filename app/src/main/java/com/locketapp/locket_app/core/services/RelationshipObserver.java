package com.locketapp.locket_app.core.services;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.locketapp.locket_app.data.model.UserModel;
import java.util.ArrayList;
import java.util.List;

public final class RelationshipObserver implements AutoCloseable {
    public interface Listener {
        void ownChanged(UserModel own);
        void receivedChanged(List<UserModel> users);
        void followersChanged(List<UserModel> users);
        void error(Exception error);
    }
    private final List<ListenerRegistration> registrations = new ArrayList<>();
    private UserModel own;
    private List<UserModel> incoming = new ArrayList<>();
    private final Listener listener;
    public RelationshipObserver(String uid, Listener listener) {
        this.listener = listener;
        if (uid == null) return;
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        registrations.add(db.collection("users").document(uid).addSnapshotListener((doc, error) -> {
            if (error != null) { listener.error(error); return; }
            if (doc == null || !doc.exists()) return;
            own = UserDirectory.from(doc); listener.ownChanged(own); emitIncoming();
        }));
        registrations.add(db.collection("users").whereArrayContains("friendRequestsSent", uid).addSnapshotListener((docs, error) -> {
            if (error != null) { listener.error(error); return; }
            incoming = new ArrayList<>();
            if (docs != null) for (com.google.firebase.firestore.DocumentSnapshot doc : docs) {
                UserModel user = UserDirectory.from(doc); if (user != null) incoming.add(user);
            }
            emitIncoming();
        }));
        registrations.add(db.collection("users").whereArrayContains("following", uid).addSnapshotListener((docs, error) -> {
            if (error != null) { listener.error(error); return; }
            List<UserModel> users = new ArrayList<>();
            if (docs != null) for (com.google.firebase.firestore.DocumentSnapshot doc : docs) {
                UserModel user = UserDirectory.from(doc); if (user != null && !uid.equals(user.getUid())) users.add(user);
            }
            listener.followersChanged(users);
        }));
    }
    private void emitIncoming() {
        if (own == null) return;
        List<UserModel> visible = new ArrayList<>();
        for (UserModel user : incoming) {
            if (!RelationshipPolicy.contains(own.getFriends(), user.getUid()) &&
                !RelationshipPolicy.contains(own.getRejectedRequests(), user.getUid()) &&
                !RelationshipPolicy.contains(own.getBlockedUsers(), user.getUid())) visible.add(user);
        }
        listener.receivedChanged(visible);
    }
    @Override public void close() { for (ListenerRegistration registration : registrations) registration.remove(); registrations.clear(); }
}
