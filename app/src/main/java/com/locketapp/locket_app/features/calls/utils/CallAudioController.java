package com.locketapp.locket_app.features.calls.utils;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.util.Log;

/** Owns the audio focus and output route for the lifetime of a call screen. */
public final class CallAudioController {
    private static final String TAG = "CallAudio";
    private final AudioManager audioManager;
    private final AudioManager.OnAudioFocusChangeListener focusListener = change ->
            Log.d(TAG, "Audio focus changed: " + change);
    private AudioFocusRequest focusRequest;
    private int previousMode;
    private boolean previousSpeaker;
    private boolean started;

    public CallAudioController(Context context) {
        audioManager = (AudioManager) context.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
    }

    public void start(boolean speaker) {
        if (audioManager == null || started) return;
        started = true;
        previousMode = audioManager.getMode();
        previousSpeaker = audioManager.isSpeakerphoneOn();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    .setOnAudioFocusChangeListener(focusListener).build();
            Log.d(TAG, "Audio focus result: " + audioManager.requestAudioFocus(focusRequest));
        } else {
            Log.d(TAG, "Audio focus result: " + audioManager.requestAudioFocus(
                    focusListener, AudioManager.STREAM_VOICE_CALL, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT));
        }
        audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
        setSpeaker(speaker);
    }

    public void setSpeaker(boolean speaker) {
        if (audioManager == null || !started) return;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (speaker) {
                for (AudioDeviceInfo device : audioManager.getAvailableCommunicationDevices()) {
                    if (device.getType() == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER) {
                        if (audioManager.setCommunicationDevice(device)) return;
                        Log.w(TAG, "Could not select speakerphone");
                        break;
                    }
                }
            } else {
                // Let Android choose the earpiece or a connected headset.
                audioManager.clearCommunicationDevice();
                return;
            }
        }
        audioManager.setSpeakerphoneOn(speaker);
    }

    public void stop() {
        if (audioManager == null || !started) return;
        started = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) audioManager.clearCommunicationDevice();
        else audioManager.setSpeakerphoneOn(previousSpeaker);
        audioManager.setMode(previousMode);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && focusRequest != null) {
            audioManager.abandonAudioFocusRequest(focusRequest);
            focusRequest = null;
        } else {
            audioManager.abandonAudioFocus(focusListener);
        }
    }
}
