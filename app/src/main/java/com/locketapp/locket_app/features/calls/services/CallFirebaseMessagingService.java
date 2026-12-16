package com.locketapp.locket_app.features.calls.services;

import android.content.Intent;
import android.util.Log;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.locketapp.locket_app.features.calls.activities.IncomingCallActivity;
import java.util.Map;

public class CallFirebaseMessagingService extends FirebaseMessagingService {
    private static final String TAG = "CallFCMService";

    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        super.onMessageReceived(remoteMessage);
        
        Log.d(TAG, "From: " + remoteMessage.getFrom());
        
        if (remoteMessage.getData().size() > 0) {
            Map<String, String> data = remoteMessage.getData();
            String type = data.get("type");
            String myUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
            if (myUid == null) return;
            if ("call_state".equals(type)) {
                if (myUid.equals(data.get("callerUid")) || myUid.equals(data.get("calleeUid"))) {
                    IncomingCallNotifier.cancel(this, data.get("callId"));
                }
                return;
            }
            
            if ("call".equals(type)) {
                if (!myUid.equals(data.get("calleeUid"))) return;
                try {
                    if (Long.parseLong(data.get("expiresAt")) <= System.currentTimeMillis()) return;
                } catch (Exception invalidExpiry) { return; }
                if (remoteMessage.getSentTime() > 0 && System.currentTimeMillis() - remoteMessage.getSentTime() > 30000) return;
                String chatId = data.get("chatId");
                String callId = data.get("callId");
                String callerUid = data.get("callerUid");
                String callerName = data.get("callerName");
                String isVideoStr = data.get("isVideo");
                boolean isVideo = "true".equals(isVideoStr);
                if (chatId == null || callId == null || callerUid == null) return;
                
                Log.d(TAG, "Incoming call received via FCM. CallId: " + callId);
                
                Intent intent = new Intent(this, IncomingCallActivity.class);
                intent.putExtra("chatId", chatId);
                intent.putExtra("callId", callId);
                intent.putExtra("callerUid", callerUid);
                intent.putExtra("callerName", callerName);
                intent.putExtra("isVideo", isVideo);
                intent.putExtra("expiresAt", Long.parseLong(data.get("expiresAt")));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                
                IncomingCallNotifier.show(this, intent);
            }
        }
    }

    @Override
    public void onNewToken(String token) {
        CallDeviceRegistry.save(this, token);
    }
}
