package com.locketapp.locket_app.features.calls.services;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.messaging.FirebaseMessaging;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class CallDeviceRegistry {
    private CallDeviceRegistry() {}

    private static String installationId(Context context) {
        SharedPreferences prefs = context.getSharedPreferences("call_device", Context.MODE_PRIVATE);
        String id = prefs.getString("id", null);
        if (id == null) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString("id", id).apply();
        }
        return id;
    }

    public static void refresh(Context context) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        FirebaseMessaging.getInstance().getToken().addOnSuccessListener(token -> {
            if (uid.equals(FirebaseAuth.getInstance().getUid())) save(context, token);
        }).addOnFailureListener(error -> Log.e("CallDevice", "Cannot obtain FCM token", error));
    }

    public static void save(Context context, String token) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("updatedAt", FieldValue.serverTimestamp());
        FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("callDevices").document(installationId(context)).set(data)
                .addOnFailureListener(error -> Log.e("CallDevice", "Cannot register call device; check Firestore rules", error));
    }

    public static com.google.android.gms.tasks.Task<Void> unregister(Context context) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return com.google.android.gms.tasks.Tasks.forResult(null);
        return FirebaseFirestore.getInstance().collection("users").document(uid)
                .collection("callDevices").document(installationId(context)).delete();
    }
}
