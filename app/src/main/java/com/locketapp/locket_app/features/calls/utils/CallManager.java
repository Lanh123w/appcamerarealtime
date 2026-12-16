package com.locketapp.locket_app.features.calls.utils;

import android.content.Context;
import android.content.Intent;
import android.util.Log;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.features.calls.activities.IncomingCallActivity;
import com.locketapp.locket_app.features.calls.activities.VideoCallActivity;
import com.locketapp.locket_app.features.calls.activities.VoiceCallActivity;
import java.util.UUID;

public class CallManager {
    private static final String TAG = "CallManager";
    private static CallManager instance;
    private final FirebaseFirestore db;

    private CallManager() {
        db = FirebaseFirestore.getInstance();
    }

    public static synchronized CallManager getInstance() {
        if (instance == null) {
            instance = new CallManager();
        }
        return instance;
    }

    private boolean openingCall;
    public void startCall(Context context,String chatId,String calleeUid,boolean isVideo) {
        String me = FirebaseAuth.getInstance().getUid();
        if(me == null || calleeUid == null || openingCall) return;
        openingCall = true;
        com.locketapp.locket_app.core.services.DirectChatService.getOrCreate(me,calleeUid).addOnCompleteListener(result -> {
            openingCall = false;
            if(context instanceof android.app.Activity && (((android.app.Activity)context).isFinishing() || ((android.app.Activity)context).isDestroyed())) return;
            if(!result.isSuccessful()) { android.widget.Toast.makeText(context,result.getException() instanceof IllegalArgumentException
                ? result.getException().getMessage() : "Không thể mở cuộc gọi. Kiểm tra kết nối.",android.widget.Toast.LENGTH_LONG).show(); return; }
            Intent intent = new Intent(context,isVideo ? VideoCallActivity.class : VoiceCallActivity.class);
            intent.putExtra("chatId",result.getResult()); intent.putExtra("callId",UUID.randomUUID().toString());
            intent.putExtra("otherUid",calleeUid); intent.putExtra("isCaller",true); intent.putExtra("isVideo",isVideo);
            if(!(context instanceof android.app.Activity)) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(intent);
        });
    }
    public void getOrCreateChatId(String myUid,String otherUid,OnChatIdReadyListener listener) {
        com.locketapp.locket_app.core.services.DirectChatService.getOrCreate(myUid,otherUid)
            .addOnSuccessListener(listener::onReady).addOnFailureListener(error -> { Log.w(TAG,"Cannot resolve direct chat",error); listener.onReady(null); });
    }
    public interface OnChatIdReadyListener { void onReady(String chatId); }
}