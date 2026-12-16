package com.locketapp.locket_app.core.services;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.util.AppExecutors;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class NoteService {
    private static NoteService sInstance;
    private final FirebaseFirestore db;

    private NoteService() {
        db = FirebaseFirestore.getInstance();
    }

    public static synchronized NoteService getInstance() {
        if (sInstance == null) {
            sInstance = new NoteService();
        }
        return sInstance;
    }

    public com.google.android.gms.tasks.Task<Void> uploadNote(String uid,String name,String avatar,String content) {
        if(uid == null || !uid.equals(com.google.firebase.auth.FirebaseAuth.getInstance().getUid()) || content == null || content.trim().isEmpty() || content.codePointCount(0,content.length()) > 60)
            return com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("Ghi ch\u00fa c\u1ea7n c\u00f3 t\u1eeb 1 \u0111\u1ebfn 60 k\u00fd t\u1ef1."));
        com.google.firebase.firestore.DocumentReference profile = db.collection(Constants.COLLECTION_USERS).document(uid);
        return profile.get(com.google.firebase.firestore.Source.SERVER).continueWithTask(task -> {
            if (!task.isSuccessful()) return com.google.android.gms.tasks.Tasks.forException(task.getException());
            java.util.List<String> friends = (java.util.List<String>) task.getResult().get("friends");
            java.util.List<String> allowed = friends == null ? new java.util.ArrayList<>() : new java.util.ArrayList<>(new java.util.LinkedHashSet<>(friends));
            allowed.remove(uid);
            if (allowed.size() > 1000) return com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("Danh s\u00e1ch b\u1ea1n b\u00e8 qu\u00e1 l\u1edbn."));
            Map<String,Object> data = new HashMap<>();
            data.put("userId",uid); data.put("noteText",content.trim());
            data.put("noteCreatedAt",com.google.firebase.firestore.FieldValue.serverTimestamp());
            data.put("noteExpiresAt",new Timestamp(new Date(System.currentTimeMillis()+86400000L)));
            data.put("audience", "friends"); data.put("allowedUids",allowed);
            com.google.firebase.firestore.WriteBatch batch = db.batch();
            batch.set(db.collection("notes").document(uid),data);
            Map<String,Object> removed = new HashMap<>();
            for(String field:new String[]{"noteText","noteCreatedAt","noteExpiresAt","noteViewers","noteReactions"}) removed.put(field,com.google.firebase.firestore.FieldValue.delete());
            batch.update(profile,removed);
            return batch.commit();
        });
    }
    public com.google.android.gms.tasks.Task<Void> deleteNote(String uid) {
        if(uid == null || !uid.equals(com.google.firebase.auth.FirebaseAuth.getInstance().getUid())) return com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("Vui l\u00f2ng \u0111\u0103ng nh\u1eadp."));
        return db.collection("notes").document(uid).delete();
    }
    public static boolean isActive(String text,Timestamp expiry) { return text != null && !text.trim().isEmpty() && (expiry == null || expiry.toDate().getTime() > System.currentTimeMillis()); }
}
