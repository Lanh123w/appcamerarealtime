package com.locketapp.locket_app;

import android.app.Application;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.locketapp.locket_app.core.Constants;
import java.util.Map;
import java.util.HashMap;
import androidx.annotation.NonNull;
import androidx.lifecycle.DefaultLifecycleObserver;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.ProcessLifecycleOwner;
import com.google.firebase.FirebaseApp;
import com.locketapp.locket_app.core.PresenceManager;

public class LocketApplication extends Application implements DefaultLifecycleObserver {

    @Override
    public void onCreate() {
        super.onCreate();
        
        // Initialize Firebase
        FirebaseApp.initializeApp(this);
        FirebaseAuth.getInstance().addAuthStateListener(auth -> {
            if (callListener != null) callListener.remove();
            for (ListenerRegistration registration : callSubListeners.values()) registration.remove();
            callSubListeners.clear();
            currentIncomingCallId = null;
            listenForIncomingCalls();
            com.locketapp.locket_app.features.calls.services.CallDeviceRegistry.refresh(this);
        });
        
        // Register Lifecycle Observer for Presence
        ProcessLifecycleOwner.get().getLifecycle().addObserver(this);
    }

    @Override
    public void onStart(@NonNull LifecycleOwner owner) {
        // App comes to foreground
        PresenceManager.getInstance(this).setOnline(true);
        com.locketapp.locket_app.features.calls.services.CallDeviceRegistry.refresh(this);
    }

    @Override
    public void onStop(@NonNull LifecycleOwner owner) {
        // App goes to background
        PresenceManager.getInstance(this).setOnline(false);
    }
    private ListenerRegistration callListener;
    private final Map<String, ListenerRegistration> callSubListeners = new HashMap<>();
    private String currentIncomingCallId = null;

    private void listenForIncomingCalls() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        callListener = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS)
                .whereArrayContains(Constants.FIELD_CHAT_PARTICIPANTS, user.getUid())
                .addSnapshotListener((value, error) -> {
                    if (!user.getUid().equals(FirebaseAuth.getInstance().getUid())) return;
                    if (error != null) android.util.Log.e("IncomingCalls", "Cannot listen to chats", error);
                    if (value != null) {
                        for (DocumentSnapshot chatDoc : value.getDocuments()) {
                            String chatId = chatDoc.getId();
                            if (!callSubListeners.containsKey(chatId)) {
                                ListenerRegistration callReg = FirebaseFirestore.getInstance()
                                        .collection(Constants.COLLECTION_CHATS).document(chatId)
                                        .collection("calls")
                                        .whereEqualTo("status", "ringing")
                                        .addSnapshotListener((callSnap, callError) -> {
                                            if (!user.getUid().equals(FirebaseAuth.getInstance().getUid())) return;
                                            if (callError != null) android.util.Log.e("IncomingCalls", "Cannot listen to calls", callError);
                                            if (callSnap != null) {
                                                for (com.google.firebase.firestore.DocumentChange change : callSnap.getDocumentChanges()) {
                                                    if (change.getType() == com.google.firebase.firestore.DocumentChange.Type.REMOVED)
                                                        com.locketapp.locket_app.features.calls.services.IncomingCallNotifier.cancel(this, change.getDocument().getId());
                                                }
                                            }
                                            if (callSnap != null && !callSnap.isEmpty()) {
                                                for (DocumentSnapshot callDoc : callSnap.getDocuments()) {
                                                    com.google.firebase.Timestamp createdAt = callDoc.getTimestamp("createdAt");
                                                    if (createdAt == null || System.currentTimeMillis() - createdAt.toDate().getTime() > 30000) continue;
                                                    String callerUid = callDoc.getString("callerUid");
                                                    String callerName = callDoc.getString("callerName");
                                                    String callId = callDoc.getId();
                                                    boolean isVideo = Boolean.TRUE.equals(callDoc.getBoolean("isVideo"));

                                                    if (user.getUid().equals(callDoc.getString("calleeUid")) && callerUid != null && !callerUid.equals(user.getUid())) {
                                                        if (!callId.equals(currentIncomingCallId)) {
                                                            currentIncomingCallId = callId;
                                                            android.content.Intent intent = new android.content.Intent(LocketApplication.this, com.locketapp.locket_app.features.calls.activities.IncomingCallActivity.class);
                                                            intent.putExtra("chatId", chatId);
                                                            intent.putExtra("callId", callId);
                                                            intent.putExtra("callerUid", callerUid);
                                                            intent.putExtra("callerName", callerName);
                                                            intent.putExtra("isVideo", isVideo);
                                                            intent.putExtra("expiresAt", createdAt.toDate().getTime() + 30000);
                                                            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
                                                            com.locketapp.locket_app.features.calls.services.IncomingCallNotifier.show(this, intent);
                                                            break;
                                                        }
                                                    }
                                                }
                                            }
                                        });
                                callSubListeners.put(chatId, callReg);
                            }
                        }
                    }
                });
    }

}
