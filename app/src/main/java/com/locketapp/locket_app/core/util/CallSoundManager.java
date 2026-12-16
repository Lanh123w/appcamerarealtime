package com.locketapp.locket_app.core.util;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Build;
import android.util.Log;
import com.locketapp.locket_app.R;

public class CallSoundManager {
    private static final String TAG = "CAMERAREALTIMEAudio";
    private static CallSoundManager instance;

    private MediaPlayer ringtonePlayer;
    private MediaPlayer ringbackPlayer;
    private MediaPlayer busyPlayer;
    private AudioFocusRequest audioFocusRequest;
    private Context focusContext;

    private CallSoundManager() {}

    public static synchronized CallSoundManager getInstance() {
        if (instance == null) {
            instance = new CallSoundManager();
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
                Log.d(TAG, "Playing notification sound");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error playing notification sound", e);
        }
    }

    public synchronized void startRingtone(Context context) {
        if (context == null) return;
        stopRingback();
        stopBusy();
        if (ringtonePlayer != null && ringtonePlayer.isPlaying()) {
            return;
        }
        try {
            requestAudioFocus(context);
            ringtonePlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.call_ringtone);
            if (ringtonePlayer != null) {
                ringtonePlayer.setLooping(true);
                ringtonePlayer.start();
                Log.d(TAG, "Starting ringtone");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error starting ringtone", e);
        }
    }

    public synchronized void stopRingtone() {
        if (ringtonePlayer != null) {
            try {
                if (ringtonePlayer.isPlaying()) {
                    ringtonePlayer.stop();
                }
                ringtonePlayer.release();
                Log.d(TAG, "Stopped ringtone");
            } catch (Exception e) {
                Log.e(TAG, "Error stopping ringtone", e);
            }
            ringtonePlayer = null;
            abandonAudioFocus(focusContext);
        }
    }

    public synchronized void startRingback(Context context) {
        if (context == null) return;
        stopRingtone();
        stopBusy();
        if (ringbackPlayer != null && ringbackPlayer.isPlaying()) {
            return;
        }
        try {
            ringbackPlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.call_ringback);
            if (ringbackPlayer != null) {
                ringbackPlayer.setLooping(true);
                ringbackPlayer.start();
                Log.d(TAG, "Starting ringback");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error starting ringback", e);
        }
    }

    public synchronized void stopRingback() {
        if (ringbackPlayer != null) {
            try {
                if (ringbackPlayer.isPlaying()) {
                    ringbackPlayer.stop();
                }
                ringbackPlayer.release();
                Log.d(TAG, "Stopped ringback");
            } catch (Exception e) {
                Log.e(TAG, "Error stopping ringback", e);
            }
            ringbackPlayer = null;
        }
    }

    public synchronized void playBusy(Context context) {
        if (context == null) return;
        stopRingtone();
        stopRingback();
        stopBusy();
        try {
            requestAudioFocus(context);
            busyPlayer = MediaPlayer.create(context.getApplicationContext(), R.raw.call_busy);
            if (busyPlayer != null) {
                busyPlayer.setOnCompletionListener(mp -> {
                    mp.release();
                    busyPlayer = null;
                    abandonAudioFocus(context);
                });
                busyPlayer.start();
                Log.d(TAG, "Playing busy sound");
            }
        } catch (Exception e) {
            Log.e(TAG, "Error playing busy sound", e);
        }
    }

    public synchronized void stopBusy() {
        if (busyPlayer != null) {
            try {
                if (busyPlayer.isPlaying()) {
                    busyPlayer.stop();
                }
                busyPlayer.release();
            } catch (Exception e) {
                Log.e(TAG, "Error stopping busy player", e);
            }
            busyPlayer = null;
            abandonAudioFocus(focusContext);
        }
    }

    public synchronized void stopAll() {
        stopRingtone();
        stopRingback();
        stopBusy();
    }

    private void requestAudioFocus(Context context) {
        try {
            AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;
            focusContext = context.getApplicationContext();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                AudioAttributes attributes = new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build();
                audioFocusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(attributes)
                        .build();
                audioManager.requestAudioFocus(audioFocusRequest);
            } else {
                audioManager.requestAudioFocus(null, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error requesting audio focus", e);
        }
    }

    public void abandonAudioFocus(Context context) {
        if (context == null) return;
        try {
            AudioManager audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
            if (audioManager == null) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && audioFocusRequest != null) {
                audioManager.abandonAudioFocusRequest(audioFocusRequest);
                audioFocusRequest = null;
            } else {
                audioManager.abandonAudioFocus(null);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error abandoning audio focus", e);
        } finally {
            focusContext = null;
        }
    }
}
