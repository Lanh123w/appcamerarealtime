package com.locketapp.locket_app.features.calls.activities;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.util.CallSoundManager;
import com.locketapp.locket_app.features.calls.services.CallForegroundService;
import com.locketapp.locket_app.features.calls.utils.CallAudioController;
import com.locketapp.locket_app.features.calls.webrtc.SignalingClient;
import com.locketapp.locket_app.features.calls.webrtc.WebRTCClient;
import org.webrtc.DataChannel;
import org.webrtc.IceCandidate;
import org.webrtc.MediaStream;
import org.webrtc.PeerConnection;
import org.webrtc.RtpReceiver;
import org.webrtc.SdpObserver;
import org.webrtc.SessionDescription;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class VoiceCallActivity extends AppCompatActivity implements PeerConnection.Observer {
    private String chatId, callId, otherUid;
    private boolean isCaller, isMuted = false, isSpeakerOn = false;
    private WebRTCClient webRTCClient;
    private CallAudioController callAudio;
    
    private TextView tvStatus, tvCallerName;
    private MaterialCardView btnMute, btnSpeaker, btnEnd;
    
    private ListenerRegistration signalingListener, candidateListener;
    private final Set<String> processedCandidates = new HashSet<>();
    private final List<IceCandidate> queuedCandidates = new ArrayList<>();
    private boolean isRemoteSet = false, hasHandledOffer = false, hasHandledAnswer = false;

    private int secondsElapsed = 0;
    private final Handler timerHandler = new Handler(Looper.getMainLooper());
    private Runnable timerRunnable, timeoutRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_call);

        chatId = getIntent().getStringExtra("chatId");
        callId = getIntent().getStringExtra("callId");
        otherUid = getIntent().getStringExtra("otherUid");
        isCaller = getIntent().getBooleanExtra("isCaller", false);

        initUI();
        checkPermissions();
    }

    private void initUI() {
        tvStatus = findViewById(R.id.tvCallStatus);
        tvCallerName = findViewById(R.id.tvCallerName);
        btnMute = findViewById(R.id.btnMuteCall);
        btnSpeaker = findViewById(R.id.btnSpeakerCall);
        btnEnd = findViewById(R.id.btnEndCall);

        findViewById(R.id.localVideoView).setVisibility(android.view.View.GONE);
        findViewById(R.id.remoteVideoView).setVisibility(android.view.View.GONE);
        findViewById(R.id.btnFlipCall).setVisibility(android.view.View.GONE);
        findViewById(R.id.btnVideoToggle).setVisibility(android.view.View.GONE);

        MaterialCardView btnUpgrade = findViewById(R.id.btnUpgradeToVideo);
        btnUpgrade.setVisibility(View.VISIBLE);
        btnUpgrade.setOnClickListener(v -> {
            new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Chuyển sang cuộc gọi video")
                .setMessage("Bạn có muốn chuyển cuộc gọi này thành cuộc gọi video không?")
                .setPositiveButton("Đồng ý", (dialog, which) -> {
                    SignalingClient.getInstance().sendSignalingData(chatId, callId, "upgradeToVideo", true);
                    Intent intent = new Intent(this, VideoCallActivity.class);
                    intent.putExtra("chatId", chatId);
                    intent.putExtra("callId", callId);
                    intent.putExtra("otherUid", otherUid);
                    intent.putExtra("isCaller", isCaller);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Hủy", null)
                .show();
        });

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(otherUid != null ? otherUid : "").get()
            .addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    String name = doc.getString(Constants.FIELD_USER_DISPLAY_NAME);
                    String avt = doc.getString(Constants.FIELD_USER_AVATAR_URL);
                    if (name != null) tvCallerName.setText(name);
                    if (avt != null && !avt.isEmpty()) {
                        Glide.with(this).load(avt).into((ShapeableImageView) findViewById(R.id.ivCallerAvatar));
                        Glide.with(this).load(avt).into((ImageView) findViewById(R.id.ivCallBackground));
                    }
                }
            });

        tvStatus.setText("Đang gọi thoại...");

        View minimizeBtn = findViewById(R.id.btnMinimizeCall);
        if (minimizeBtn != null) {
            minimizeBtn.setOnClickListener(v -> moveTaskToBack(true));
        }

        btnEnd.setOnClickListener(v -> endCall());
        btnMute.setOnClickListener(v -> {
            isMuted = !isMuted;
            if (webRTCClient != null) webRTCClient.setAudioEnabled(!isMuted);
            btnMute.setCardBackgroundColor(Color.parseColor(isMuted ? "#FFFFFF" : "#3A3B3C"));
            ((ImageView) findViewById(R.id.ivMuteIcon)).setColorFilter(Color.parseColor(isMuted ? "#000000" : "#FFFFFF"));
        });
        btnSpeaker.setOnClickListener(v -> {
            isSpeakerOn = !isSpeakerOn;
            if (callAudio != null) callAudio.setSpeaker(isSpeakerOn);
            btnSpeaker.setCardBackgroundColor(Color.parseColor(isSpeakerOn ? "#FFFFFF" : "#3A3B3C"));
            ((ImageView) findViewById(R.id.ivSpeakerIcon)).setColorFilter(Color.parseColor(isSpeakerOn ? "#000000" : "#FFFFFF"));
        });

        callAudio = new CallAudioController(this);
        callAudio.start(isSpeakerOn);
    }

    private void checkPermissions() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, 101);
        } else {
            startWebRTC();
        }
    }

    private boolean callSetupStarted;

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) startWebRTC();
            else finish();
        }
    }

    private void startWebRTC() {
        if (callSetupStarted) return;
        callSetupStarted = true;
        if (chatId == null || callId == null || otherUid == null) { finish(); return; }
        if (isCaller) {
            CallSoundManager.getInstance().startRingback(this);
            timeoutRunnable = () -> endCallWithReason("missed");
            timerHandler.postDelayed(timeoutRunnable, 30000);
            com.google.firebase.auth.FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            if (user == null) { finish(); return; }
            SignalingClient.getInstance().createCall(chatId, callId, user.getUid(), user.getDisplayName(), otherUid, false)
                .addOnSuccessListener(unused -> loadIceServers())
                .addOnFailureListener(error -> {
                    android.util.Log.e("CallSetup", "Cannot create call", error);
                    android.widget.Toast.makeText(this, "Không thể tạo cuộc gọi. Kiểm tra kết nối mạng.", android.widget.Toast.LENGTH_LONG).show();
                    finish();
                });
        } else {
            loadIceServers();
        }
    }

    private void loadIceServers() {
        com.locketapp.locket_app.features.calls.webrtc.CallBackendClient.getIceServers(chatId)
            .addOnSuccessListener(servers -> {
                if (!isFinishing() && !isDestroyed()) startWebRTCWithIceServers(servers);
            })
            .addOnFailureListener(error -> {
                if (isFinishing() || isDestroyed()) return;
                android.util.Log.e("CallSetup", "TURN unavailable", error);
                android.widget.Toast.makeText(this, "Chưa kết nối được máy chủ chuyển tiếp. Cuộc gọi khác mạng có thể thất bại.", android.widget.Toast.LENGTH_LONG).show();
                startWebRTCWithIceServers(java.util.Collections.emptyList());
            });
    }

    private void startWebRTCWithIceServers(java.util.List<PeerConnection.IceServer> servers) {
        webRTCClient = new WebRTCClient(this, this);
        webRTCClient.initPeerConnection(false, servers);
        webRTCClient.setAudioEnabled(!isMuted);

        listenToSignaling();

        if (isCaller) {
            webRTCClient.createOffer(new SimpleSdpObserver() {
                @Override public void onCreateSuccess(SessionDescription sdp) {
                    webRTCClient.setLocalDescription(new SimpleSdpObserver() {
                        @Override public void onSetSuccess() {
                            SignalingClient.getInstance().sendSignalingData(chatId, callId, "offerSdp", sdp.description);
                        }
                    }, sdp);
                }
            });
        }
    }

    private void listenToSignaling() {
        signalingListener = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS)
                .document(chatId).collection("calls").document(callId)
                .addSnapshotListener((doc, e) -> {
                    if (doc != null && doc.exists()) {
                        String status = doc.getString("status");
                        if ("ended".equals(status) || "rejected".equals(status) || "missed".equals(status) || "cancelled".equals(status)) {
                            CallSoundManager.getInstance().stopAll();
                            finish();
                            return;
                        }
                        if ("accepted".equals(status)) {
                            CallSoundManager.getInstance().stopRingback();
                            if (timeoutRunnable != null) timerHandler.removeCallbacks(timeoutRunnable);
                        }

                        Boolean upgradeToVideo = doc.getBoolean("upgradeToVideo");
                        if (Boolean.TRUE.equals(upgradeToVideo)) {
                            Toast.makeText(this, "Đối phương đã chuyển sang cuộc gọi video", Toast.LENGTH_SHORT).show();
                            Intent intent = new Intent(this, VideoCallActivity.class);
                            intent.putExtra("chatId", chatId);
                            intent.putExtra("callId", callId);
                            intent.putExtra("otherUid", otherUid);
                            intent.putExtra("isCaller", isCaller);
                            startActivity(intent);
                            finish();
                            return;
                        }

                        if (!isCaller && !hasHandledOffer) {
                            String offerStr = doc.getString("offerSdp");
                            if (offerStr != null) {
                                hasHandledOffer = true;
                                webRTCClient.setRemoteDescription(new SimpleSdpObserver() {
                                    @Override public void onSetSuccess() {
                                        runOnUiThread(() -> { isRemoteSet = true; flushCandidates(); });
                                        webRTCClient.createAnswer(new SimpleSdpObserver() {
                                            @Override public void onCreateSuccess(SessionDescription sdp) {
                                                webRTCClient.setLocalDescription(new SimpleSdpObserver() {
                                                    @Override public void onSetSuccess() {
                                                        SignalingClient.getInstance().sendSignalingData(chatId, callId, "answerSdp", sdp.description);
                                                    }
                                                }, sdp);
                                            }
                                        });
                                    }
                                }, new SessionDescription(SessionDescription.Type.OFFER, offerStr));
                            }
                        } else if (isCaller && !hasHandledAnswer) {
                            String answerStr = doc.getString("answerSdp");
                            if (answerStr != null) {
                                hasHandledAnswer = true;
                                webRTCClient.setRemoteDescription(new SimpleSdpObserver() {
                                    @Override public void onSetSuccess() { runOnUiThread(() -> { isRemoteSet = true; flushCandidates(); }); }
                                }, new SessionDescription(SessionDescription.Type.ANSWER, answerStr));
                            }
                        }
                    }
                });

        String sub = isCaller ? "calleeCandidates" : "callerCandidates";
        candidateListener = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS)
                .document(chatId).collection("calls").document(callId).collection(sub)
                .addSnapshotListener((snaps, e) -> {
                    if (snaps != null) {
                        for (QueryDocumentSnapshot q : snaps) {
                            if (processedCandidates.contains(q.getId())) continue;
                            processedCandidates.add(q.getId());
                            IceCandidate c = new IceCandidate(q.getString("sdpMid"), q.getLong("sdpMLineIndex").intValue(), q.getString("candidate"));
                            if (isRemoteSet) webRTCClient.addIceCandidate(c);
                            else queuedCandidates.add(c);
                        }
                    }
                });
    }

    private void flushCandidates() {
        for (IceCandidate c : queuedCandidates) webRTCClient.addIceCandidate(c);
        queuedCandidates.clear();
    }

    private void endCall() {
        endCallWithReason("ended");
    }

    private void endCallWithReason(String reason) {
        SignalingClient.getInstance().sendSignalingData(chatId, callId, "status", reason);
        finish();
    }

    @Override public void onIceConnectionChange(PeerConnection.IceConnectionState state) {
        if (state == PeerConnection.IceConnectionState.CONNECTED) {
            CallSoundManager.getInstance().stopAll();
            runOnUiThread(() -> {
                tvStatus.setText("00:00");
                startTimer();
            });
        }
    }

    private void startTimer() {
        if (timerRunnable != null) return;
        timerRunnable = new Runnable() {
            @Override public void run() {
                secondsElapsed++;
                tvStatus.setText(String.format(Locale.getDefault(), "%02d:%02d", secondsElapsed / 60, secondsElapsed % 60));
                timerHandler.postDelayed(this, 1000);
            }
        };
        timerHandler.postDelayed(timerRunnable, 1000);
    }

    @Override public void onIceCandidate(IceCandidate candidate) {
        SignalingClient.getInstance().sendIceCandidate(chatId, callId, isCaller, candidate);
    }

    // Unused WebRTC Callbacks
    @Override public void onSignalingChange(PeerConnection.SignalingState s) {}
    @Override public void onIceConnectionReceivingChange(boolean b) {}
    @Override public void onIceGatheringChange(PeerConnection.IceGatheringState s) {}
    @Override public void onIceCandidatesRemoved(IceCandidate[] i) {}
    @Override public void onTrack(org.webrtc.RtpTransceiver transceiver) {
        onAddTrack(transceiver.getReceiver(), new MediaStream[0]);
    }

    @Override public void onAddTrack(RtpReceiver receiver, MediaStream[] mediaStreams) {
        if (receiver != null) {
            org.webrtc.MediaStreamTrack track = receiver.track();
            if (track instanceof org.webrtc.AudioTrack) {
                track.setEnabled(true);
            }
        }
    }

    @Override public void onAddStream(MediaStream stream) {
        if (stream != null && !stream.audioTracks.isEmpty()) {
            org.webrtc.AudioTrack audioTrack = stream.audioTracks.get(0);
            audioTrack.setEnabled(true);
        }
    }

    @Override public void onRemoveStream(MediaStream m) {}
    @Override public void onDataChannel(DataChannel d) {}
    @Override public void onRenegotiationNeeded() {}

    @Override protected void onDestroy() {
        super.onDestroy();
        CallSoundManager.getInstance().stopAll();
        timerHandler.removeCallbacksAndMessages(null);
        if (signalingListener != null) signalingListener.remove();
        if (candidateListener != null) candidateListener.remove();
        if (webRTCClient != null) webRTCClient.close();
        stopService(new Intent(this, CallForegroundService.class));
        
        if (callAudio != null) callAudio.stop();
    }

    private static class SimpleSdpObserver implements SdpObserver {
        @Override public void onCreateSuccess(SessionDescription sdp) {}
        @Override public void onSetSuccess() {}
        @Override public void onCreateFailure(String error) { android.util.Log.e("CallSDP", "create SDP: " + error); }
        @Override public void onSetFailure(String error) { android.util.Log.e("CallSDP", "set SDP: " + error); }
    }
}
