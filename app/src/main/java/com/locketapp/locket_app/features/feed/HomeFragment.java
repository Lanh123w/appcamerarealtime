package com.locketapp.locket_app.features.feed;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.GestureDetector;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FallbackStrategy;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.databinding.FragmentHomeBinding;
import com.locketapp.locket_app.databinding.LayoutManageFriendsBinding;
import com.locketapp.locket_app.features.friends.AddFriendActivity;
import com.locketapp.locket_app.features.profile.ProfileActivity;
import java.util.List;
import java.util.concurrent.ExecutionException;

public class HomeFragment extends Fragment {
    private FragmentHomeBinding binding;
    private ImageCapture imageCapture;
    private VideoCapture<Recorder> videoCapture;
    private Recording recording;
    private boolean isRecording = false;
    private int recordingProgress = 0;
    private final android.os.Handler recordHandler = new android.os.Handler(android.os.Looper.getMainLooper());

    private int lensFacing = CameraSelector.LENS_FACING_BACK;
    private GestureDetector gestureDetector;
    private Camera activeCamera;
    private boolean isZoom05 = false;

    private static final int PERMISSION_REQUEST_CODE = 200;

    private final androidx.activity.result.ActivityResultLauncher<String> pickGalleryImageLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
                if (uri != null && getContext() != null) {
                    try {
                        java.io.InputStream inputStream = requireContext().getContentResolver().openInputStream(uri);
                        if (inputStream != null) {
                            java.io.File tempFile = java.io.File.createTempFile("gallery_", ".jpg", requireContext().getCacheDir());
                            java.io.FileOutputStream fos = new java.io.FileOutputStream(tempFile);
                            byte[] buf = new byte[1024];
                            int len;
                            while ((len = inputStream.read(buf)) > 0) {
                                fos.write(buf, 0, len);
                            }
                            fos.close();
                            inputStream.close();

                            Intent intent = new Intent(requireContext(), PhotoPreviewActivity.class);
                            intent.putExtra("mediaPath", tempFile.getAbsolutePath());
                            intent.putExtra("isVideo", false);
                            startActivity(intent);
                        }
                    } catch (Exception e) {
                        Toast.makeText(getContext(), "Không thể đọc ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });

    private final Runnable recordProgressRunnable = new Runnable() {
        @Override
        public void run() {
            if (isRecording) {
                recordingProgress++;
                if (binding != null) {
                    binding.videoProgressRing.setProgress(recordingProgress);
                }
                if (recordingProgress >= 150) { // 15 seconds (150 * 100ms)
                    stopVideoRecording();
                } else {
                    recordHandler.postDelayed(this, 100);
                }
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            int statusBarHeight = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            if (binding != null && binding.topBar != null) {
                ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) binding.topBar.getLayoutParams();
                params.topMargin = statusBarHeight + 16;
                binding.topBar.setLayoutParams(params);
            }
            return insets;
        });
        
        checkAndRequestPermissions();
        loadControlsAndListeners();
        loadFriendsCount();
        loadUserAvatar();
        loadRecentHistoryThumbnail();
    }

    private void loadRecentHistoryThumbnail() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        registrations.add(FirebaseFirestore.getInstance().collection(Constants.COLLECTION_FEED)
                .orderBy(Constants.FIELD_FEED_TIMESTAMP, com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(1)
                .addSnapshotListener((value, error) -> {
                    if (binding != null && value != null && !value.isEmpty()) {
                        com.google.firebase.firestore.DocumentSnapshot doc = value.getDocuments().get(0);
                        String imgUrl = doc.getString(Constants.FIELD_FEED_IMAGE_URL);
                        if (imgUrl == null || imgUrl.isEmpty()) {
                            imgUrl = doc.getString(Constants.FIELD_FEED_VIDEO_URL);
                        }
                        if (imgUrl != null && !imgUrl.isEmpty()) {
                            com.bumptech.glide.Glide.with(requireContext())
                                    .load(imgUrl)
                                    .circleCrop()
                                    .into(binding.ivHistoryAvatar);
                        }
                    }
                }));
    }

    private void loadControlsAndListeners() {
        setupControls();
        setupGestures();
    }

    private void loadUserAvatar() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        registrations.add(FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                .document(currentUser.getUid())
                .addSnapshotListener((snapshot, error) -> {
                    if (binding != null && snapshot != null && snapshot.exists()) {
                        String avatarUrl = snapshot.getString(Constants.FIELD_USER_AVATAR_URL);
                        if (avatarUrl != null && !avatarUrl.isEmpty()) {
                            com.bumptech.glide.Glide.with(requireContext()).load(avatarUrl).into(binding.ivProfileAvatar);
                        }
                    }
                }));
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding != null) {
            startCamera();
        }
    }

    private final java.util.List<com.google.firebase.firestore.ListenerRegistration> registrations = new java.util.ArrayList<>();
    private ProcessCameraProvider cameraProvider;
    private int cameraGeneration;
    private boolean cameraBinding;
    private boolean discardRecording;
    private final androidx.activity.result.ActivityResultLauncher<String> cameraPermission = registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(), granted -> {
            if (binding == null) return;
            if (granted) startCamera(); else showCameraMessage("Chưa có quyền camera. Chạm để cấp quyền; bạn vẫn có thể nhắn tin và gọi.");
            requestNotifications();
        });
    private final androidx.activity.result.ActivityResultLauncher<String> microphonePermission = registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(), granted -> {
            if (granted && isResumed()) startVideoRecording();
        });
    private final androidx.activity.result.ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.RequestPermission(), granted -> {});

    private boolean hasCameraPermission() {
        return isAdded() && ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }
    private void requestNotifications() {
        if (isAdded() && android.os.Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS);
        }
    }
    private void checkAndRequestPermissions() {
        binding.tvCameraPermission.setOnClickListener(v -> {
            if (hasCameraPermission()) { releaseCamera(); startCamera(); }
            else if (shouldShowRequestPermissionRationale(android.Manifest.permission.CAMERA)) cameraPermission.launch(android.Manifest.permission.CAMERA);
            else startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:" + requireContext().getPackageName())));
        });
        if (hasCameraPermission()) requestNotifications();
        else cameraPermission.launch(android.Manifest.permission.CAMERA);
    }
    private void showCameraMessage(String text) {
        if (binding == null) return;
        binding.tvCameraPermission.setText(text); binding.tvCameraPermission.setVisibility(View.VISIBLE);
    }
    private void releaseCamera() {
        cameraGeneration++; cameraBinding = false;
        if (cameraProvider != null) {
            java.util.List<androidx.camera.core.UseCase> cases = new java.util.ArrayList<>();
            if (imageCapture != null) cases.add(imageCapture);
            if (videoCapture != null) cases.add(videoCapture);
            if (cameraPreview != null) cases.add(cameraPreview);
            cameraProvider.unbind(cases.toArray(new androidx.camera.core.UseCase[0]));
        }
        activeCamera = null; imageCapture = null; videoCapture = null; cameraPreview = null;
    }
    private Preview cameraPreview;
    private void startCamera() {
        if (binding == null || !isAdded() || !isResumed() || cameraBinding || activeCamera != null) return;
        if (!hasCameraPermission()) { showCameraMessage("Chưa có quyền camera. Chạm để mở cài đặt quyền."); return; }
        cameraBinding = true; int request = ++cameraGeneration;
        ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(requireContext());
        future.addListener(() -> {
            if (request != cameraGeneration || binding == null || !isResumed() || !hasCameraPermission()) { cameraBinding = false; return; }
            try {
                cameraProvider = future.get();
                cameraPreview = new Preview.Builder().build();
                cameraPreview.setSurfaceProvider(binding.cameraPreview.getSurfaceProvider());
                imageCapture = new ImageCapture.Builder().setFlashMode(flashMode).build();
                Recorder recorder = new Recorder.Builder().setQualitySelector(QualitySelector.from(Quality.SD,
                    FallbackStrategy.higherQualityOrLowerThan(Quality.SD))).build();
                videoCapture = VideoCapture.withOutput(recorder);
                CameraSelector selector = new CameraSelector.Builder().requireLensFacing(lensFacing).build();
                if (!cameraProvider.hasCamera(selector)) selector = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    ? CameraSelector.DEFAULT_BACK_CAMERA : CameraSelector.DEFAULT_FRONT_CAMERA;
                try {
                    activeCamera = cameraProvider.bindToLifecycle(getViewLifecycleOwner(), selector, cameraPreview, imageCapture, videoCapture);
                } catch (IllegalArgumentException unsupportedCombination) {
                    videoCapture = null;
                    activeCamera = cameraProvider.bindToLifecycle(getViewLifecycleOwner(), selector, cameraPreview, imageCapture);
                }
                binding.tvCameraPermission.setVisibility(View.GONE);
                activeCamera.getCameraInfo().getCameraState().observe(getViewLifecycleOwner(), state -> {
                    if (request != cameraGeneration || state.getError() == null) return;
                    int code = state.getError().getCode();
                    if (code == androidx.camera.core.CameraState.ERROR_CAMERA_DISABLED || code == androidx.camera.core.CameraState.ERROR_CAMERA_FATAL_ERROR
                        || code == androidx.camera.core.CameraState.ERROR_CAMERA_IN_USE || code == androidx.camera.core.CameraState.ERROR_MAX_CAMERAS_IN_USE) {
                        releaseCamera(); showCameraMessage("Camera đang bị chặn hoặc bận. Chạm để thử lại; các chức năng khác vẫn dùng được.");
                    }
                });
                if (isFlashOn && activeCamera.getCameraInfo().hasFlashUnit()) activeCamera.getCameraControl().enableTorch(true);
            } catch (Exception error) {
                if (error instanceof InterruptedException) Thread.currentThread().interrupt();
                releaseCamera(); showCameraMessage("Không mở được camera. Chạm để thử lại.");
                android.util.Log.e("HomeCamera", "Cannot bind camera", error);
            } finally { cameraBinding = false; }
        }, ContextCompat.getMainExecutor(requireContext()));
    }
    @Override public void onPause() {
        discardRecording = true;
        stopVideoRecording();
        releaseCamera();
        super.onPause();
    }
    private void toggleZoom() {
        isZoom05 = !isZoom05;
        if (binding != null) {
            binding.tvZoomText.setText(isZoom05 ? "0.5x" : "1.0x");
        }
        if (activeCamera != null) {
            float minZoom = 1.0f;
            try {
                if (activeCamera.getCameraInfo().getZoomState().getValue() != null) {
                    minZoom = activeCamera.getCameraInfo().getZoomState().getValue().getMinZoomRatio();
                }
            } catch (Exception ignored) {}

            float targetRatio = isZoom05 ? Math.max(0.5f, minZoom) : 1.0f;
            activeCamera.getCameraControl().setZoomRatio(targetRatio);
        }
    }

    private void checkPremiumAndOpenGallery() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                .document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    boolean isGold = Boolean.TRUE.equals(snapshot.getBoolean(Constants.FIELD_USER_IS_GOLD));
                    com.google.firebase.Timestamp expires = snapshot.getTimestamp(Constants.FIELD_USER_PREMIUM_EXPIRES);

                    if (com.locketapp.locket_app.core.PremiumManager.getInstance().isPremiumActive(isGold, expires)) {
                        pickGalleryImageLauncher.launch("image/*");
                    } else {
                        Toast.makeText(getContext(), "Tính năng chọn ảnh từ thư viện dành cho tài khoản Premium!", Toast.LENGTH_SHORT).show();
                        new com.locketapp.locket_app.features.profile.PremiumSheet().show(getParentFragmentManager(), "premium");
                    }
                });
    }

    private boolean isFlashOn = false;
    private int flashMode = ImageCapture.FLASH_MODE_OFF;

    private void toggleFlash() {
        if (imageCapture == null) return;

        isFlashOn = !isFlashOn;
        flashMode = isFlashOn ? ImageCapture.FLASH_MODE_ON : ImageCapture.FLASH_MODE_OFF;
        imageCapture.setFlashMode(flashMode);

        if (activeCamera != null) {
            try {
                if (activeCamera.getCameraInfo().hasFlashUnit()) {
                    activeCamera.getCameraControl().enableTorch(isFlashOn);
                }
            } catch (Exception ignored) {}
        }

        if (binding != null) {
            if (isFlashOn) {
                binding.btnFlash.setCardBackgroundColor(android.graphics.Color.parseColor("#FFC107"));
                binding.ivFlashIcon.setColorFilter(android.graphics.Color.BLACK);
            } else {
                binding.btnFlash.setCardBackgroundColor(android.graphics.Color.parseColor("#42000000"));
                binding.ivFlashIcon.setColorFilter(android.graphics.Color.WHITE);
            }
        }
    }

    private void setupControls() {
        binding.btnFlash.setOnClickListener(v -> toggleFlash());
        if (binding.btnMainFlip != null) binding.btnMainFlip.setOnClickListener(v -> toggleCamera());
        binding.btnZoom.setOnClickListener(v -> toggleZoom());
        binding.btnGallery.setOnClickListener(v -> checkPremiumAndOpenGallery());

        binding.btnCapture.setOnClickListener(v -> takePhoto());

        binding.btnCapture.setOnTouchListener((v, event) -> {
            if (event.getAction() == MotionEvent.ACTION_UP || event.getAction() == MotionEvent.ACTION_CANCEL) {
                if (isRecording) {
                    stopVideoRecording();
                    return true;
                }
            }
            return false;
        });

        binding.btnCapture.setOnLongClickListener(v -> {
            checkPremiumAndRecordVideo();
            return true;
        });
        
        binding.chipFriendsCount.setOnClickListener(v -> showManageFriendsBottomSheet());
        binding.ivProfileAvatar.setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), ProfileActivity.class));
        });
        binding.btnBroadcast.setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), FeedActivity.class));
        });
        binding.btnHistoryPill.setOnClickListener(v -> {
            openPhotoViewer();
        });
    }

    private void loadFriendsCount() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        registrations.add(FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                .document(currentUser.getUid())
                .addSnapshotListener((snapshot, e) -> {
                    if (binding != null && snapshot != null && snapshot.exists()) {
                        List<String> friends = (List<String>) snapshot.get(Constants.FIELD_USER_FRIENDS);
                        int count = friends != null ? friends.size() : 0;
                        binding.tvFriendsCount.setText(count + " người bạn");
                    }
                }));
    }

    private void toggleCamera() {
        releaseCamera();
        lensFacing = (lensFacing == CameraSelector.LENS_FACING_BACK) ? CameraSelector.LENS_FACING_FRONT : CameraSelector.LENS_FACING_BACK;
        startCamera();
    }

    private void checkPremiumAndRecordVideo() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                .document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    boolean isGold = Boolean.TRUE.equals(snapshot.getBoolean(Constants.FIELD_USER_IS_GOLD));
                    com.google.firebase.Timestamp expires = snapshot.getTimestamp(Constants.FIELD_USER_PREMIUM_EXPIRES);

                    if (com.locketapp.locket_app.core.PremiumManager.getInstance().isPremiumActive(isGold, expires)) {
                        startVideoRecording();
                    } else {
                        Toast.makeText(getContext(), "Tính năng quay video dành riêng cho tài khoản Gold Premium! 👑", Toast.LENGTH_SHORT).show();
                        new com.locketapp.locket_app.features.profile.PremiumSheet().show(getParentFragmentManager(), "premium");
                    }
                });
    }

    private void startVideoRecording() {
        if (!isResumed() || binding == null || !hasCameraPermission()) return;
        if (ContextCompat.checkSelfPermission(requireContext(), android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            microphonePermission.launch(android.Manifest.permission.RECORD_AUDIO); return;
        }
        discardRecording = false;
        if (videoCapture == null) {
            Toast.makeText(getContext(), "Camera chưa sẵn sàng", Toast.LENGTH_SHORT).show();
            return;
        }

        java.io.File videoFile = new java.io.File(requireContext().getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES),
                System.currentTimeMillis() + ".mp4");

        FileOutputOptions outputOptions = new FileOutputOptions.Builder(videoFile).build();

        try {
            recordingProgress = 0;
            if (binding != null) {
                binding.videoProgressRing.setMax(150);
                binding.videoProgressRing.setProgress(0);
                binding.videoProgressRing.setVisibility(View.VISIBLE);
                binding.vInnerCaptureRing.setBackgroundResource(android.R.color.holo_red_dark);
            }

            isRecording = true;

            recording = videoCapture.getOutput().prepareRecording(requireContext(), outputOptions)
                    .withAudioEnabled()
                    .start(ContextCompat.getMainExecutor(requireContext()), recordEvent -> {
                        if (recordEvent instanceof VideoRecordEvent.Start) {
                            Toast.makeText(getContext(), "Đang quay video...", Toast.LENGTH_SHORT).show();
                            recordHandler.post(recordProgressRunnable);
                        } else if (recordEvent instanceof VideoRecordEvent.Finalize) {
                            VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) recordEvent;
                            if (discardRecording || !isAdded() || binding == null) return;
                            if (!finalizeEvent.hasError()) {
                                Intent intent = new Intent(requireContext(), PhotoPreviewActivity.class);
                                intent.putExtra("mediaPath", videoFile.getAbsolutePath());
                                intent.putExtra("isVideo", true);
                                startActivity(intent);
                            } else {
                                Toast.makeText(getContext(), "Lỗi quay video", Toast.LENGTH_SHORT).show();
                            }
                        }
                    });
        } catch (SecurityException e) {
            Toast.makeText(getContext(), "Cần quyền thu âm", Toast.LENGTH_SHORT).show();
            resetVideoUI();
        }
    }

    private void stopVideoRecording() {
        if (isRecording) {
            isRecording = false;
            recordHandler.removeCallbacks(recordProgressRunnable);
            resetVideoUI();
            if (recording != null) {
                recording.stop();
                recording = null;
            }
        }
    }

    private void resetVideoUI() {
        if (binding != null) {
            binding.videoProgressRing.setVisibility(View.GONE);
            binding.vInnerCaptureRing.setBackgroundResource(R.drawable.dock_camera_ring_amber);
        }
    }

    private void takePhoto() {
        if (imageCapture == null) {
            Toast.makeText(getContext(), "Camera chưa sẵn sàng", Toast.LENGTH_SHORT).show();
            return;
        }

        java.io.File photoFile = new java.io.File(requireContext().getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES),
                System.currentTimeMillis() + ".jpg");

        ImageCapture.OutputFileOptions outputOptions = new ImageCapture.OutputFileOptions.Builder(photoFile).build();

        imageCapture.takePicture(outputOptions, ContextCompat.getMainExecutor(requireContext()),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                        Intent intent = new Intent(requireContext(), PhotoPreviewActivity.class);
                        intent.putExtra("mediaPath", photoFile.getAbsolutePath());
                        intent.putExtra("isVideo", false);
                        startActivity(intent);
                    }

                    @Override
                    public void onError(@NonNull androidx.camera.core.ImageCaptureException exception) {
                        Toast.makeText(getContext(), "Chụp ảnh thất bại: " + exception.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void setupGestures() {
        gestureDetector = new GestureDetector(requireContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                float diffY = e2.getY() - e1.getY();
                if (Math.abs(diffY) > 150) { // Ngưỡng vuốt nhạy chuẩn Locket
                    if (diffY < -150) { // Vuốt từ dưới lên (Swipe Up) -> Xem khoảnh khắc bạn bè
                        openPhotoViewer();
                        return true;
                    }
                }
                return false;
            }
        });

        View.OnTouchListener touchListener = (v, event) -> {
            gestureDetector.onTouchEvent(event);
            return true;
        };
        binding.homeRoot.setOnTouchListener(touchListener);
        binding.cameraPreview.setOnTouchListener(touchListener);
    }

    private void openPhotoViewer() {
        Intent intent = new Intent(requireContext(), PhotoViewerActivity.class);
        startActivity(intent);
    }

    private void showManageFriendsBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(requireContext());
        LayoutManageFriendsBinding sheetBinding = LayoutManageFriendsBinding.inflate(getLayoutInflater());
        dialog.setContentView(sheetBinding.getRoot());

        sheetBinding.cvAddFriendSearch.setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(requireContext(), AddFriendActivity.class));
        });

        View.OnClickListener shareListener = v -> {
            Intent sendIntent = new Intent();
            sendIntent.setAction(Intent.ACTION_SEND);
            sendIntent.putExtra(Intent.EXTRA_TEXT, "Tham gia CMRREALTIME với mình nhé!");
            sendIntent.setType("text/plain");
            startActivity(Intent.createChooser(sendIntent, "Chia sẻ liên kết CMRREALTIME"));
        };

        sheetBinding.btnShareMessenger.setOnClickListener(shareListener);
        sheetBinding.btnShareInsta.setOnClickListener(shareListener);
        sheetBinding.btnShareSms.setOnClickListener(shareListener);
        sheetBinding.btnShareOther.setOnClickListener(shareListener);
        sheetBinding.btnShareLinkMessenger.setOnClickListener(shareListener);
        sheetBinding.btnShareLinkInsta.setOnClickListener(shareListener);

        sheetBinding.btnSeeMoreFriends.setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(requireContext(), com.locketapp.locket_app.features.friends.FriendListActivity.class));
        });

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            sheetBinding.rvManageFriendsList.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(requireContext()));
            com.locketapp.locket_app.features.friends.FriendListAdapter sheetAdapter = 
                    new com.locketapp.locket_app.features.friends.FriendListAdapter(new java.util.ArrayList<>());
            sheetBinding.rvManageFriendsList.setAdapter(sheetAdapter);

            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                    .document(currentUser.getUid())
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        if (snapshot != null && snapshot.exists()) {
                            List<String> friends = (List<String>) snapshot.get(Constants.FIELD_USER_FRIENDS);
                            int count = friends != null ? friends.size() : 0;
                            sheetBinding.tvFriendsTitle.setText(count + " người bạn");

                            if (friends != null && !friends.isEmpty()) {
                                List<String> subList = friends.size() > 10 ? friends.subList(0, 10) : friends;
                                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                                        .whereIn(com.google.firebase.firestore.FieldPath.documentId(), subList)
                                        .get()
                                        .addOnSuccessListener(q -> {
                                            java.util.List<com.locketapp.locket_app.data.model.UserModel> users = new java.util.ArrayList<>();
                                            for(com.google.firebase.firestore.DocumentSnapshot doc : q) {
                                                com.locketapp.locket_app.data.model.UserModel user = com.locketapp.locket_app.core.services.UserDirectory.from(doc);
                                                if(user != null) users.add(user);
                                            }
                                            sheetAdapter.updateList(users);
                                        });
                            }
                        }
                    });
        }

        dialog.show();
    }

    @Override
    public void onDestroyView() {
        releaseCamera();
        for(com.google.firebase.firestore.ListenerRegistration registration : registrations) registration.remove();
        registrations.clear();
        recordHandler.removeCallbacksAndMessages(null);
        super.onDestroyView();
        binding = null;
    }
}
