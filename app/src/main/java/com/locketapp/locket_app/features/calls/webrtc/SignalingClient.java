package com.locketapp.locket_app.features.calls.webrtc;

import android.util.Log;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import java.util.HashMap;
import java.util.Map;
import org.webrtc.IceCandidate;

public class SignalingClient {
    private static final String TAG = "SignalingClient";
    private static SignalingClient instance;
    private final FirebaseFirestore db;

    private SignalingClient() {
        db = FirebaseFirestore.getInstance();
    }

    public static synchronized SignalingClient getInstance() {
        if (instance == null) {
            instance = new SignalingClient();
        }
        return instance;
    }

    public com.google.android.gms.tasks.Task<Void> createCall(String chatId, String callId, String callerUid, String callerName, String calleeUid, boolean isVideo) {
        Map<String, Object> callData = new HashMap<>();
        callData.put("callId", callId);
        callData.put("chatId", chatId);
        callData.put("callerUid", callerUid);
        callData.put("callerName", callerName != null ? callerName : "Người dùng");
        callData.put("calleeUid", calleeUid);
        callData.put("isVideo", isVideo);
        callData.put("status", "ringing");
        callData.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

        com.google.android.gms.tasks.Task<Void> created = db.collection(Constants.COLLECTION_CHATS).document(chatId)
                .collection("calls").document(callId).set(callData);
        created.addOnSuccessListener(unused -> CallBackendClient.notifyCall(chatId, callId));
        return created;
    }

    public void sendSignalingData(String chatId, String callId, String key, Object data) {
        if (chatId != null && callId != null) {
            Map<String, Object> update = new HashMap<>();
            update.put(key, data);
            db.collection(Constants.COLLECTION_CHATS).document(chatId)
                    .collection("calls").document(callId)
                    .update(update)
                    .addOnSuccessListener(unused -> {
                        if ("status".equals(key)) CallBackendClient.notifyCall(chatId, callId);
                    })
                    .addOnFailureListener(error -> Log.e(TAG, "Cannot update call " + key, error));
        }
    }

    public void sendIceCandidate(String chatId, String callId, boolean isCaller, IceCandidate candidate) {
        if (chatId == null || callId == null || candidate == null) return;
        Map<String, Object> candidateMap = new HashMap<>();
        candidateMap.put("sdpMid", candidate.sdpMid);
        candidateMap.put("sdpMLineIndex", candidate.sdpMLineIndex);
        candidateMap.put("candidate", candidate.sdp);

        String subCollection = isCaller ? "callerCandidates" : "calleeCandidates";
        db.collection(Constants.COLLECTION_CHATS).document(chatId)
                .collection("calls").document(callId)
                .collection(subCollection).add(candidateMap);
    }
}
