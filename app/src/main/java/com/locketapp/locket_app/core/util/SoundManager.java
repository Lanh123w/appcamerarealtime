package com.locketapp.locket_app.core.util;

import android.content.Context;
import android.media.MediaPlayer;
import com.locketapp.locket_app.R;

public class SoundManager {
    private static SoundManager instance;
    private MediaPlayer ringtonePlayer;
    private MediaPlayer ringbackPlayer;

    private SoundManager() {}

    public static synchronized SoundManager getInstance() {
        if (instance == null) {
            instance = new SoundManager();
        }
        return instance;
    }

    public void playNotificationSound(Context context) {
        if (context == null) return;
        try {
            MediaPlayer mp = MediaPlayer.create(context.getApplicationContext(), R.raw.notification);
            if (mp != null) {
                mp.setOnCompletionListener(MediaPlayer::release);
                mp.start();
            }
        } catch (Exception ignored) {}
    }

    public void playRingtone(Context context) {
        if (context == null) return;
        stopRingtone();
        try {
            ringtonePlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.call_ringtone);
            if (ringtonePlayer != null) {
                ringtonePlayer.setLooping(true);
                ringtonePlayer.start();
            }
        } catch (Exception ignored) {}
    }

    public void stopRingtone() {
        if (ringtonePlayer != null) {
            try {
                if (ringtonePlayer.isPlaying()) ringtonePlayer.stop();
                ringtonePlayer.release();
            } catch (Exception ignored) {}
            ringtonePlayer = null;
        }
    }

    public void playRingback(Context context) {
        if (context == null) return;
        stopRingback();
        try {
            ringbackPlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.call_ringback);
            if (ringbackPlayer != null) {
                ringbackPlayer.setLooping(true);
                ringbackPlayer.start();
            }
        } catch (Exception ignored) {}
    }

    public void stopRingback() {
        if (ringbackPlayer != null) {
            try {
                if (ringbackPlayer.isPlaying()) ringbackPlayer.stop();
                ringbackPlayer.release();
            } catch (Exception ignored) {}
            ringbackPlayer = null;
        }
    }

    public void playCallBusy(Context context) {
        if (context == null) return;
        stopRingback();
        stopRingtone();
        try {
            MediaPlayer mp = MediaPlayer.create(context.getApplicationContext(), R.raw.call_busy);
            if (mp != null) {
                mp.setOnCompletionListener(MediaPlayer::release);
                mp.start();
            }
        } catch (Exception ignored) {}
    }
}
