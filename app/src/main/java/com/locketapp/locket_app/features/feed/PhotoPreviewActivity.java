package com.locketapp.locket_app.features.feed;

import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.CloudinaryService;
import com.locketapp.locket_app.core.services.StreakService;
import com.locketapp.locket_app.databinding.ActivityPhotoPreviewBinding;
import com.locketapp.locket_app.features.profile.ActivityLogger;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import androidx.annotation.NonNull;
import org.json.JSONException;
import org.json.JSONObject;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import java.io.IOException;

public class PhotoPreviewActivity extends AppCompatActivity {
    private ActivityPhotoPreviewBinding binding;
    private String mediaPath;
    private boolean isVideo;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPhotoPreviewBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        mediaPath = getIntent().getStringExtra("mediaPath");
        isVideo = getIntent().getBooleanExtra("isVideo", false);

        if (mediaPath != null) {
            if (isVideo) {
                binding.ivPreview.setVisibility(View.GONE);
                binding.playerViewPreview.setVisibility(View.VISIBLE);
                setupVideoPlayer(mediaPath);
            } else {
                binding.playerViewPreview.setVisibility(View.GONE);
                binding.ivPreview.setVisibility(View.VISIBLE);
                Glide.with(this).load(mediaPath).into(binding.ivPreview);
            }
        }

        binding.btnCancel.setOnClickListener(v -> finish());

        binding.btnEffects.setOnClickListener(v -> {
            com.google.android.material.bottomsheet.BottomSheetDialog dialog = new com.google.android.material.bottomsheet.BottomSheetDialog(this);
            View view = getLayoutInflater().inflate(com.locketapp.locket_app.R.layout.dialog_photo_effects, null);

            View.OnClickListener effectListener = v1 -> {
                int id = v1.getId();
                if (id == com.locketapp.locket_app.R.id.btnText) {
                    appendCaption(" #VanBan", dialog);
                }
                else if (id == com.locketapp.locket_app.R.id.btnReview) {
                    appendCaption(" ⭐ Review Tuyệt Vời", dialog);
                }
                else if (id == com.locketapp.locket_app.R.id.btnMusic) {
                    appendCaption(" 🎵 Playing Now", dialog);
                }
                else if (id == com.locketapp.locket_app.R.id.btnLocation) {
                    checkLocationAndAppend(dialog);
                }
                else if (id == com.locketapp.locket_app.R.id.btnWeather) {
                    appendCaption(" ☀️ 28°C Nắng Đẹp", dialog);
                }
                else if (id == com.locketapp.locket_app.R.id.btnTime) {
                    String currentTime = new java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault()).format(new java.util.Date());
                    appendCaption(" ⏰ " + currentTime, dialog);
                }
                else if (v1 instanceof android.widget.Button) {
                    appendCaption(" " + ((android.widget.Button) v1).getText().toString(), dialog);
                }
            };

            view.findViewById(com.locketapp.locket_app.R.id.btnText).setOnClickListener(effectListener);
            view.findViewById(com.locketapp.locket_app.R.id.btnReview).setOnClickListener(effectListener);
            view.findViewById(com.locketapp.locket_app.R.id.btnMusic).setOnClickListener(effectListener);
            view.findViewById(com.locketapp.locket_app.R.id.btnLocation).setOnClickListener(effectListener);
            view.findViewById(com.locketapp.locket_app.R.id.btnWeather).setOnClickListener(effectListener);
            view.findViewById(com.locketapp.locket_app.R.id.btnTime).setOnClickListener(effectListener);

            if (view instanceof android.view.ViewGroup) {
                findButtonsRecursively((android.view.ViewGroup) view, effectListener);
            }

            dialog.setContentView(view);
            dialog.show();
        });

        binding.btnSend.setOnClickListener(v -> uploadAndSend());
    }

    private void findButtonsRecursively(android.view.ViewGroup parent, View.OnClickListener listener) {
        for (int i = 0; i < parent.getChildCount(); i++) {
            View child = parent.getChildAt(i);
            if (child instanceof android.widget.Button) {
                child.setOnClickListener(listener);
            } else if (child instanceof android.view.ViewGroup) {
                findButtonsRecursively((android.view.ViewGroup) child, listener);
            }
        }
    }

    private void appendCaption(String tag, com.google.android.material.bottomsheet.BottomSheetDialog dialog) {
        String current = binding.etCaption.getText().toString();
        binding.etCaption.setText(current + tag);
        dialog.dismiss();
    }

    private void checkLocationAndAppend(com.google.android.material.bottomsheet.BottomSheetDialog dialog) {
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
            fetchCurrentLocation(dialog);
        } else {
            androidx.core.app.ActivityCompat.requestPermissions(this, new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION}, 101);
        }
    }

    private void fetchCurrentLocation(com.google.android.material.bottomsheet.BottomSheetDialog dialog) {
        try {
            android.location.LocationManager locationManager = (android.location.LocationManager) getSystemService(LOCATION_SERVICE);
            android.location.Location location = null;
            if (androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                location = locationManager.getLastKnownLocation(android.location.LocationManager.GPS_PROVIDER);
            }
            if (location == null && androidx.core.content.ContextCompat.checkSelfPermission(this, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                location = locationManager.getLastKnownLocation(android.location.LocationManager.NETWORK_PROVIDER);
            }
            if (location != null) {
                android.location.Geocoder geocoder = new android.location.Geocoder(this, java.util.Locale.getDefault());
                List<android.location.Address> addresses = geocoder.getFromLocation(location.getLatitude(), location.getLongitude(), 1);
                if (addresses != null && !addresses.isEmpty()) {
                    String city = addresses.get(0).getLocality();
                    if (city == null) city = addresses.get(0).getSubAdminArea();
                    if (city == null) city = "Việt Nam";
                    appendCaption(" 📍 " + city, dialog);
                    return;
                }
            }
            appendCaption(" 📍 Vị trí hiện tại", dialog);
        } catch (Exception e) {
            appendCaption(" 📍 Việt Nam", dialog);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101) {
            if (grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Đã cấp quyền vị trí", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Chưa cấp quyền vị trí", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void uploadAndSend() {
        if (mediaPath == null || user == null) return;

        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnSend.setEnabled(false);

        File file = new File(mediaPath);
        CloudinaryService.getInstance().uploadFile(file, "feed", isVideo, new okhttp3.Callback() {
            @Override
            public void onFailure(@NonNull okhttp3.Call call, @NonNull java.io.IOException e) {
                runOnUiThread(() -> {
                    Toast.makeText(PhotoPreviewActivity.this, "Lỗi upload: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnSend.setEnabled(true);
                });
            }

            @Override
            public void onResponse(@NonNull okhttp3.Call call, @NonNull okhttp3.Response response) throws java.io.IOException {
                String responseBody = response.body() != null ? response.body().string() : "Empty";
                if (response.isSuccessful()) {
                    try {
                        org.json.JSONObject json = new org.json.JSONObject(responseBody);
                        String url = json.getString("secure_url");
                        runOnUiThread(() -> saveToFirestore(url));
                    } catch (org.json.JSONException e) {
                        onFailure(call, new java.io.IOException("JSON error: " + e.getMessage()));
                    }
                } else {
                    onFailure(call, new java.io.IOException("Lỗi Cloudinary [" + response.code() + "]: " + responseBody));
                }
            }
        });
    }

    private void saveToFirestore(String url) {
        Map<String, Object> post = new HashMap<>();
        if (isVideo) {
            post.put(Constants.FIELD_FEED_VIDEO_URL, url);
        } else {
            post.put(Constants.FIELD_FEED_IMAGE_URL, url);
        }
        post.put(Constants.FIELD_FEED_IS_VIDEO, isVideo);
        post.put(Constants.FIELD_FEED_NOTE, binding.etCaption.getText().toString());
        post.put(Constants.FIELD_FEED_USER_ID, user.getUid());
        post.put(Constants.FIELD_FEED_USER_DISPLAY_NAME, user.getDisplayName());
        post.put(Constants.FIELD_FEED_TIMESTAMP, FieldValue.serverTimestamp());
        
        // Mocking receivers as all friends for now
        db.collection(Constants.COLLECTION_USERS).document(user.getUid()).get().addOnSuccessListener(userDoc -> {
            List<String> friends = (List<String>) userDoc.get(Constants.FIELD_USER_FRIENDS);
            List<String> receivers = friends != null ? new ArrayList<>(friends) : new ArrayList<>();
            receivers.add(user.getUid());
            post.put(Constants.FIELD_FEED_RECEIVERS, receivers);

            db.collection(Constants.COLLECTION_FEED).add(post).addOnSuccessListener(docRef -> {
                ActivityLogger.getInstance().log(user.getUid(), user.getEmail(), user.getDisplayName(), "Đã gửi một khoảnh khắc", null);
                StreakService.getInstance().updatePersonalCameraStreak(user.getUid());
                
                runOnUiThread(() -> {
                    Toast.makeText(PhotoPreviewActivity.this, "Đã đăng khoảnh khắc! 🚀", Toast.LENGTH_SHORT).show();
                    finish();
                });
            }).addOnFailureListener(e -> {
                runOnUiThread(() -> {
                    Toast.makeText(PhotoPreviewActivity.this, "Lỗi đăng bài: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    binding.progressBar.setVisibility(View.GONE);
                    binding.btnSend.setEnabled(true);
                });
            });
        });
    }

    private androidx.media3.exoplayer.ExoPlayer videoPlayer;

    private void setupVideoPlayer(String path) {
        releaseVideoPlayer();
        videoPlayer = new androidx.media3.exoplayer.ExoPlayer.Builder(this).build();
        binding.playerViewPreview.setPlayer(videoPlayer);
        androidx.media3.common.MediaItem mediaItem = androidx.media3.common.MediaItem.fromUri(android.net.Uri.fromFile(new java.io.File(path)));
        videoPlayer.setMediaItem(mediaItem);
        videoPlayer.setRepeatMode(androidx.media3.exoplayer.ExoPlayer.REPEAT_MODE_ALL);
        videoPlayer.prepare();
        videoPlayer.play();
    }

    private void releaseVideoPlayer() {
        if (videoPlayer != null) {
            videoPlayer.release();
            videoPlayer = null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseVideoPlayer();
    }
}
