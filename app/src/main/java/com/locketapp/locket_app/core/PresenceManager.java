package com.locketapp.locket_app.core;

import android.content.Context;
import android.util.Log;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import java.util.HashMap;
import java.util.Map;

public class PresenceManager {
    private static final String TAG = "PresenceManager";
    private static PresenceManager instance;
    private final Context context;
    private long requestGeneration;
    public void invalidatePendingStatus() { requestGeneration++; }

    private PresenceManager(Context context) {
        this.context = context.getApplicationContext();
    }

    public static synchronized PresenceManager getInstance(Context context) {
        if (instance == null) {
            instance = new PresenceManager(context);
        }
        return instance;
    }

    public void setOnline(boolean isOnline) {
        long request = ++requestGeneration;
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        if (isOnline) {
            db.collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (request != requestGeneration || !uid.equals(FirebaseAuth.getInstance().getUid())) return;
                    boolean invisibleMode = Boolean.TRUE.equals(documentSnapshot.getBoolean(Constants.FIELD_USER_INVISIBLE_MODE));
                    updateStatus(uid, !invisibleMode);
                })
                .addOnFailureListener(e -> {
                    Log.w(TAG, "Cannot verify activity visibility; keeping current status", e);
                });
        } else {
            updateStatus(uid, false);
        }
    }

    private void updateStatus(String uid, boolean online) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        Map<String, Object> updates = new HashMap<>();
        updates.put(Constants.FIELD_USER_IS_ONLINE, online);
        updates.put(Constants.FIELD_USER_LAST_ACTIVE, FieldValue.serverTimestamp());

        db.collection(Constants.COLLECTION_USERS).document(uid)
            .update(updates)
            .addOnFailureListener(e -> Log.e(TAG, "Failed to update presence status", e));
    }

    public void updateFcmToken(String token) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null || token == null) return;

        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection(Constants.COLLECTION_USERS).document(uid)
            .update(Constants.FIELD_USER_FCM_TOKEN, token)
            .addOnFailureListener(e -> Log.e(TAG, "Failed to update FCM token", e));
    }
}
