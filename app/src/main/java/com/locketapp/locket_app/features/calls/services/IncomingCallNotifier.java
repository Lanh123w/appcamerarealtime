package com.locketapp.locket_app.features.calls.services;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ProcessLifecycleOwner;
import com.locketapp.locket_app.R;

public final class IncomingCallNotifier {
    private static final String CHANNEL = "incoming_calls_v1";
    private static final java.util.Map<String, Long> shownCalls = new java.util.HashMap<>();

    private IncomingCallNotifier() {}

    public static void show(Context context, Intent intent) {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> showOnMain(context, intent));
    }

    private static void showOnMain(Context context, Intent intent) {
        long now = android.os.SystemClock.elapsedRealtime();
        java.util.Iterator<Long> times = shownCalls.values().iterator();
        while (times.hasNext()) if (now - times.next() > 60000) times.remove();
        String key = intent.getStringExtra("callId");
        if (key == null || shownCalls.containsKey(key)) return;
        shownCalls.put(key, now);
        if (ProcessLifecycleOwner.get().getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.STARTED)) {
            context.startActivity(intent);
            return;
        }
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "Cuộc gọi đến", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Thông báo cuộc gọi thoại và video đến");
            manager.createNotificationChannel(channel);
        }
        String callId = intent.getStringExtra("callId");
        int id = callId != null ? callId.hashCode() : 1;
        PendingIntent pendingIntent = PendingIntent.getActivity(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.notify(id, new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_videocam)
                .setContentTitle(intent.getStringExtra("callerName"))
                .setContentText("Cuộc gọi đến")
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setContentIntent(pendingIntent)
                .setFullScreenIntent(pendingIntent, true)
                .setAutoCancel(true)
                .setTimeoutAfter(30000)
                .build());
    }

    public static void cancel(Context context, String callId) {
        if (callId == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                shownCalls.put(callId, android.os.SystemClock.elapsedRealtime()));
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager != null && callId != null) manager.cancel(callId.hashCode());
    }
}
