package com.locketapp.locket_app.features.calls.webrtc;

import android.content.Context;
import android.util.Log;
import org.webrtc.*;
import org.webrtc.audio.JavaAudioDeviceModule;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class WebRTCClient {
    private static final String TAG = "WebRTCClient";
    private final PeerConnectionFactory factory;
    private PeerConnection peerConnection;
    private final PeerConnection.Observer pcObserver;
    private final EglBase rootEglBase;
    private final JavaAudioDeviceModule audioDeviceModule;
    private CameraVideoCapturer videoCapturer;
    private VideoSource videoSource;
    private AudioSource audioSource;
    private VideoTrack localVideoTrack;
    private AudioTrack localAudioTrack;
    private SurfaceTextureHelper surfaceTextureHelper;
    private final Context context;

    public WebRTCClient(Context context, PeerConnection.Observer observer) {
        this.context = context.getApplicationContext();
        PeerConnectionFactory.InitializationOptions options =
                PeerConnectionFactory.InitializationOptions.builder(this.context).createInitializationOptions();
        PeerConnectionFactory.initialize(options);

        rootEglBase = EglBase.create();

        audioDeviceModule = JavaAudioDeviceModule.builder(this.context)
                .setUseHardwareAcousticEchoCanceler(false)
                .setUseHardwareNoiseSuppressor(false)
                .createAudioDeviceModule();

        PeerConnectionFactory.Options factoryOptions = new PeerConnectionFactory.Options();
        factory = PeerConnectionFactory.builder()
                .setOptions(factoryOptions)
                .setAudioDeviceModule(audioDeviceModule)
                .setVideoEncoderFactory(new DefaultVideoEncoderFactory(rootEglBase.getEglBaseContext(), true, true))
                .setVideoDecoderFactory(new DefaultVideoDecoderFactory(rootEglBase.getEglBaseContext()))
                .createPeerConnectionFactory();

        this.pcObserver = observer;
    }

    public EglBase.Context getEglBaseContext() {
        return rootEglBase.getEglBaseContext();
    }

    public void initPeerConnection(boolean isVideo) {
        initPeerConnection(isVideo, Collections.emptyList());
    }

    public void initPeerConnection(boolean isVideo, List<PeerConnection.IceServer> relayServers) {
        List<PeerConnection.IceServer> iceServers = new ArrayList<>();
        iceServers.addAll(relayServers);
        iceServers.add(PeerConnection.IceServer.builder("stun:stun.l.google.com:19302").createIceServer());
        iceServers.add(PeerConnection.IceServer.builder("stun:stun1.l.google.com:19302").createIceServer());
        iceServers.add(PeerConnection.IceServer.builder("stun:stun2.l.google.com:19302").createIceServer());
        iceServers.add(PeerConnection.IceServer.builder("stun:stun3.l.google.com:19302").createIceServer());
        iceServers.add(PeerConnection.IceServer.builder("stun:stun4.l.google.com:19302").createIceServer());

        PeerConnection.RTCConfiguration config = new PeerConnection.RTCConfiguration(iceServers);
        config.sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN;
        if (com.locketapp.locket_app.BuildConfig.CALL_FORCE_RELAY) {
            config.iceTransportsType = PeerConnection.IceTransportsType.RELAY;
        }
        peerConnection = factory.createPeerConnection(config, pcObserver);

        MediaConstraints audioConstraints = new MediaConstraints();
        audioSource = factory.createAudioSource(audioConstraints);
        localAudioTrack = factory.createAudioTrack("ARDAMens", audioSource);
        if (peerConnection != null) {
            peerConnection.addTrack(localAudioTrack, Collections.singletonList("ARDAMS"));
        }

        if (isVideo) {
            videoCapturer = createCameraCapturer(true);
            if (videoCapturer != null) {
                surfaceTextureHelper = SurfaceTextureHelper.create("CaptureThread", rootEglBase.getEglBaseContext());
                videoSource = factory.createVideoSource(videoCapturer.isScreencast());
                videoCapturer.initialize(surfaceTextureHelper, context, videoSource.getCapturerObserver());
                videoCapturer.startCapture(640, 480, 30);

                localVideoTrack = factory.createVideoTrack("ARDAMSv0", videoSource);
                if (peerConnection != null) {
                    peerConnection.addTrack(localVideoTrack, Collections.singletonList("ARDAMS"));
                }
            }
        }
    }

    public CameraVideoCapturer createCameraCapturer(boolean front) {
        Camera2Enumerator enumerator = new Camera2Enumerator(context);
        String[] deviceNames = enumerator.getDeviceNames();

        for (String deviceName : deviceNames) {
            if (enumerator.isFrontFacing(deviceName) == front) {
                CameraVideoCapturer capturer = enumerator.createCapturer(deviceName, null);
                if (capturer != null) return capturer;
            }
        }
        for (String deviceName : deviceNames) {
            CameraVideoCapturer capturer = enumerator.createCapturer(deviceName, null);
            if (capturer != null) return capturer;
        }
        return null;
    }

    public void switchCamera() {
        if (videoCapturer != null) {
            videoCapturer.switchCamera(null);
        }
    }

    public void setAudioEnabled(boolean enable) {
        if (localAudioTrack != null) localAudioTrack.setEnabled(enable);
    }

    public void setVideoEnabled(boolean enable) {
        if (localVideoTrack != null) localVideoTrack.setEnabled(enable);
    }

    public void attachLocalVideo(SurfaceViewRenderer renderer) {
        if (localVideoTrack != null && renderer != null) {
            localVideoTrack.addSink(renderer);
        }
    }

    public void attachRemoteTrack(VideoTrack remoteTrack, SurfaceViewRenderer renderer) {
        if (remoteTrack != null && renderer != null) {
            remoteTrack.addSink(renderer);
        }
    }

    public void createOffer(SdpObserver observer) {
        if (peerConnection != null) {
            MediaConstraints constraints = new MediaConstraints();
            constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
            constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
            peerConnection.createOffer(observer, constraints);
        }
    }

    public void createAnswer(SdpObserver observer) {
        if (peerConnection != null) {
            MediaConstraints constraints = new MediaConstraints();
            constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true"));
            constraints.mandatory.add(new MediaConstraints.KeyValuePair("OfferToReceiveVideo", "true"));
            peerConnection.createAnswer(observer, constraints);
        }
    }

    public void setLocalDescription(SdpObserver observer, SessionDescription sdp) {
        if (peerConnection != null) peerConnection.setLocalDescription(observer, sdp);
    }

    public void setRemoteDescription(SdpObserver observer, SessionDescription sdp) {
        if (peerConnection != null) peerConnection.setRemoteDescription(observer, sdp);
    }

    public void addIceCandidate(IceCandidate candidate) {
        if (peerConnection != null) peerConnection.addIceCandidate(candidate);
    }

    public void close() {
        if (videoCapturer != null) {
            try {
                videoCapturer.stopCapture();
            } catch (InterruptedException e) {
                Log.e(TAG, "Error stopping video capturer", e);
                Thread.currentThread().interrupt();
            }
            videoCapturer.dispose();
            videoCapturer = null;
        }
        if (surfaceTextureHelper != null) {
            surfaceTextureHelper.dispose();
            surfaceTextureHelper = null;
        }
        if (peerConnection != null) {
            peerConnection.dispose();
            peerConnection = null;
        }
        if (localVideoTrack != null) localVideoTrack.dispose();
        if (localAudioTrack != null) localAudioTrack.dispose();
        if (videoSource != null) videoSource.dispose();
        if (audioSource != null) audioSource.dispose();
        factory.dispose();
        audioDeviceModule.release();
        rootEglBase.release();
    }
}
