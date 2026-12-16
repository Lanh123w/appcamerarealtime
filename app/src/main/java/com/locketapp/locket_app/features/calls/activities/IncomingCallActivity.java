package com.locketapp.locket_app.features.calls.activities;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.util.CallSoundManager;
import com.locketapp.locket_app.features.calls.services.CallForegroundService;
import com.locketapp.locket_app.features.calls.webrtc.SignalingClient;

public class IncomingCallActivity extends AppCompatActivity {
    private String chatId, callId, callerUid, callerName;
    private boolean isVideo;
    private boolean accepting;
    private ListenerRegistration callStatusListener;
    private final Handler timeoutHandler = new Handler(Looper.getMainLooper());
    private Runnable timeoutRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        showWhenLockedAndTurnScreenOn();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_incoming_call);

        chatId = getIntent().getStringExtra("chatId");
        callId = getIntent().getStringExtra("callId");
        callerUid = getIntent().getStringExtra("callerUid");
        callerName = getIntent().getStringExtra("callerName");
        isVideo = getIntent().getBooleanExtra("isVideo", false);
        if (chatId == null || callId == null || callerUid == null) {
            finish();
            return;
        }
        com.locketapp.locket_app.features.calls.services.IncomingCallNotifier.cancel(this, callId);

        initUI();
        startCallService();
        listenToSignaling();
        
        CallSoundManager.getInstance().startRingtone(this);

        timeoutRunnable = () -> rejectCall("missed");
        long expiresAt = getIntent().getLongExtra("expiresAt", System.currentTimeMillis() + 30000);
        timeoutHandler.postDelayed(timeoutRunnable, Math.max(0, Math.min(30000, expiresAt - System.currentTimeMillis())));
    }

    private void showWhenLockedAndTurnScreenOn() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager keyguardManager = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (keyguardManager != null) {
                keyguardManager.requestDismissKeyguard(this, null);
            }
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void initUI() {
        TextView tvName = findViewById(R.id.tvIncomingName);
        TextView tvType = findViewById(R.id.tvIncomingType);
        ImageView ivAvatar = findViewById(R.id.ivIncomingAvatar);
        ImageView ivBg = findViewById(R.id.ivIncomingBg);
        MaterialCardView btnAccept = findViewById(R.id.btnAcceptCall);
        MaterialCardView btnReject = findViewById(R.id.btnRejectCall);

        tvName.setText(callerName != null ? callerName : "Người dùng");
        tvType.setText("Cuộc gọi CAMERA REAL TIME");

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(callerUid != null ? callerUid : "").get()
            .addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    String avt = doc.getString(Constants.FIELD_USER_AVATAR_URL);
                    if (avt != null && !avt.isEmpty()) {
                        Glide.with(this).load(avt).into(ivAvatar);
                        Glide.with(this).load(avt).into(ivBg);
                    }
                }
            });

        btnAccept.setOnClickListener(v -> acceptCall());
        btnReject.setOnClickListener(v -> rejectCall("rejected"));
    }

    private void listenToSignaling() {
        if (chatId == null || callId == null) return;
        callStatusListener = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS)
            .document(chatId).collection("calls").document(callId)
            .addSnapshotListener((doc, e) -> {
                if (e != null || (doc != null && !doc.exists() && !doc.getMetadata().isFromCache())) { endActivity(); return; }
                if (doc != null && doc.exists()) {
                    String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
                    if (uid == null || !uid.equals(doc.getString("calleeUid"))) { endActivity(); return; }
                    String status = doc.getString("status");
                    if ("accepted".equals(status) && !accepting) { endActivity(); return; }
                    if ("cancelled".equals(status) || "ended".equals(status) || "missed".equals(status) || "rejected".equals(status)) {
                        Toast.makeText(this, "Cuộc gọi đã bị hủy", Toast.LENGTH_SHORT).show();
                        endActivity();
                    }
                }
            });
    }

    private void acceptCall() {
        if (accepting) return;
        accepting = true;
        timeoutHandler.removeCallbacks(timeoutRunnable);
        CallSoundManager.getInstance().stopRingtone();
        com.google.firebase.firestore.DocumentReference call = FirebaseFirestore.getInstance()
                .collection(Constants.COLLECTION_CHATS).document(chatId).collection("calls").document(callId);
        FirebaseFirestore.getInstance().runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot doc = transaction.get(call);
            String uid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
            com.google.firebase.Timestamp createdAt = doc.getTimestamp("createdAt");
            if (uid == null || !uid.equals(doc.getString("calleeUid")) || !"ringing".equals(doc.getString("status"))
                    || createdAt == null || System.currentTimeMillis() - createdAt.toDate().getTime() >= 30000) {
                throw new com.google.firebase.firestore.FirebaseFirestoreException("Call no longer ringing",
                        com.google.firebase.firestore.FirebaseFirestoreException.Code.ABORTED);
            }
            transaction.update(call, "status", "accepted");
            return null;
        }).addOnSuccessListener(unused -> {
            com.locketapp.locket_app.features.calls.webrtc.CallBackendClient.notifyCall(chatId, callId);
            openAcceptedCall();
        }).addOnFailureListener(error -> {
            android.util.Log.w("IncomingCall", "Cannot accept call", error);
            endActivity();
        });
    }

    private void openAcceptedCall() {
        
        Intent intent = new Intent(this, isVideo ? VideoCallActivity.class : VoiceCallActivity.class);
        intent.putExtra("chatId", chatId);
        intent.putExtra("callId", callId);
        intent.putExtra("otherUid", callerUid);
        intent.putExtra("isCaller", false);
        intent.putExtra("isVideo", isVideo);
        startActivity(intent);
        endActivity();
    }

    private void rejectCall(String reason) {
        if (accepting) return;
        CallSoundManager.getInstance().stopRingtone();
        if ("rejected".equals(reason)) CallSoundManager.getInstance().playBusy(this);
        SignalingClient.getInstance().sendSignalingData(chatId, callId, "status", reason);
        Toast.makeText(this, "Đã từ chối cuộc gọi", Toast.LENGTH_SHORT).show();
        endActivity();
    }

    private void startCallService() {
        Intent serviceIntent = new Intent(this, CallForegroundService.class);
        serviceIntent.putExtra("title", callerName != null ? callerName : "Cuộc gọi đến");
        serviceIntent.putExtra("content", isVideo ? "Đang gọi Video..." : "Đang gọi thoại...");
        startService(serviceIntent);
    }

    private void endActivity() {
        stopService(new Intent(this, CallForegroundService.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        CallSoundManager.getInstance().stopRingtone();
        timeoutHandler.removeCallbacks(timeoutRunnable);
        if (callStatusListener != null) callStatusListener.remove();
        stopService(new Intent(this, CallForegroundService.class));
    }
}
