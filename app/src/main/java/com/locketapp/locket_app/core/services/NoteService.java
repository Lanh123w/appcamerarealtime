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
            return com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("Ghi chú cần có từ 1 đến 60 ký tự."));
        Map<String,Object> data=new HashMap<>();
        data.put("noteText",content.trim()); data.put("noteCreatedAt",com.google.firebase.firestore.FieldValue.serverTimestamp());
        data.put("noteExpiresAt",new Timestamp(new Date(System.currentTimeMillis()+86400000L)));
        data.put("noteViewers",new java.util.ArrayList<>()); data.put("noteReactions",new HashMap<>());
        return db.collection(Constants.COLLECTION_USERS).document(uid).update(data);
    }
    public com.google.android.gms.tasks.Task<Void> deleteNote(String uid) {
        if(uid == null || !uid.equals(com.google.firebase.auth.FirebaseAuth.getInstance().getUid())) return com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("Vui lòng đăng nhập."));
        Map<String,Object> fields=new HashMap<>();
        for(String field:new String[]{"noteText","noteCreatedAt","noteExpiresAt","noteViewers","noteReactions"}) fields.put(field,com.google.firebase.firestore.FieldValue.delete());
        return db.collection(Constants.COLLECTION_USERS).document(uid).update(fields);
    }
    public static boolean isActive(String text,Timestamp expiry) { return text != null && !text.trim().isEmpty() && (expiry == null || expiry.toDate().getTime() > System.currentTimeMillis()); }
}
