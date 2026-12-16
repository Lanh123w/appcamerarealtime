package com.locketapp.locket_app.features.chat;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.StreakService;
import com.locketapp.locket_app.databinding.ActivityChatDetailBinding;
import com.locketapp.locket_app.features.chat.ChatViewModel;
import com.locketapp.locket_app.features.chat.MessageAdapter;
import com.locketapp.locket_app.features.chat.NicknameManager;
import java.io.File;
import java.io.IOException;
import java.util.Locale;

public class ChatDetailActivity extends AppCompatActivity {
    private ActivityChatDetailBinding binding;
    private ChatViewModel viewModel;
    private MessageAdapter adapter;
    private com.google.firebase.firestore.ListenerRegistration headerRegistration, presenceRegistration;
    private String chatId;
    private String friendId;
    private String friendName;

    private android.media.MediaRecorder mediaRecorder;
    private android.media.MediaPlayer mediaPlayer;
    private java.io.File audioFile;
    private android.os.Handler timerHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private Runnable timerRunnable;
    private int secondsRecorded = 0;
    private boolean isPaused = false;

    public static void start(Context context, String chatId, String friendId, String friendName) {
        Intent intent = new Intent(context, ChatDetailActivity.class);
        intent.putExtra("chatId", chatId);
        intent.putExtra("friendId", friendId);
        intent.putExtra("friendName", friendName);
        context.startActivity(intent);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        chatId = getIntent().getStringExtra("chatId");
        friendId = getIntent().getStringExtra("friendId");
        friendName = getIntent().getStringExtra("friendName");

        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        if (friendId == null || friendId.isEmpty()) { Toast.makeText(this,"Không tìm thấy người nhận.",Toast.LENGTH_LONG).show(); finish(); return; }
        if (chatId == null || chatId.isEmpty() || chatId.equals(friendId)) {
            com.locketapp.locket_app.core.services.DirectChatService.getOrCreate(FirebaseAuth.getInstance().getUid(),friendId)
                .addOnCompleteListener(result -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (result.isSuccessful()) { chatId = result.getResult(); openConversation(); }
                    else { Toast.makeText(this,result.getException() instanceof IllegalArgumentException ? result.getException().getMessage()
                        : "Không thể mở cuộc trò chuyện. Kiểm tra mạng và thử lại.",Toast.LENGTH_LONG).show(); finish(); }
                });
        } else openConversation();
    }
    private boolean conversationOpened;
    private void openConversation() {
        if (conversationOpened) return; conversationOpened = true;
        viewModel.init(chatId,friendId);
        setupUI(); observeViewModel(); viewModel.setActive(getLifecycle().getCurrentState().isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED));
        binding.rvMessages.addOnScrollListener(new androidx.recyclerview.widget.RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@androidx.annotation.NonNull androidx.recyclerview.widget.RecyclerView list,int dx,int dy) {
                androidx.recyclerview.widget.LinearLayoutManager manager = (androidx.recyclerview.widget.LinearLayoutManager) list.getLayoutManager();
                if (manager != null && adapter.getItemCount() > 0 && manager.findLastVisibleItemPosition() >= adapter.getItemCount() - 5) viewModel.loadOlderMessages();
            }
        });
        viewModel.getErrors().observe(this,error -> { if(error != null) Toast.makeText(this,error,Toast.LENGTH_LONG).show(); });
    }
    @Override protected void onStart() { super.onStart(); if(viewModel != null) viewModel.setActive(true); }
    @Override protected void onStop() { if(viewModel != null) viewModel.setActive(false); super.onStop(); }
    private void setupUI() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            int imeHeight = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            int navHeight = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            int bottomPadding = Math.max(imeHeight, navHeight);

            binding.chatInputLayout.setPadding(
                    binding.chatInputLayout.getPaddingLeft(),
                    binding.chatInputLayout.getPaddingTop(),
                    binding.chatInputLayout.getPaddingRight(),
                    bottomPadding > 0 ? bottomPadding : 16
            );
            return insets;
        });

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(false);
        }
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.tvChatName.setText(friendName != null ? friendName : "Bạn bè");

        // Click on Header to open Friend Profile
        binding.chatHeader.setOnClickListener(v -> {
            if (friendId != null && !friendId.isEmpty()) {
                Intent profileIntent = new Intent(this, com.locketapp.locket_app.features.profile.FriendProfileActivity.class);
                profileIntent.putExtra("friendId", friendId);
                startActivity(profileIntent);
            }
        });

        if (chatId != null) {
            headerRegistration = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS).document(chatId)
                    .addSnapshotListener((doc, e) -> {
                        if (doc != null && doc.exists()) {
                            String nick = doc.getString("customNickname");
                            if (nick != null && !nick.trim().isEmpty()) {
                                binding.tvChatName.setText(nick);
                            } else {
                                if (friendId != null) {
                                    FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(friendId).get()
                                            .addOnSuccessListener(userDoc -> {
                                                if (userDoc.exists()) {
                                                    String name = userDoc.getString(Constants.FIELD_USER_DISPLAY_NAME);
                                                    binding.tvChatName.setText(name != null ? name : (friendName != null ? friendName : "Bạn bè"));
                                                }
                                            });
                                } else if (friendName != null) {
                                    binding.tvChatName.setText(friendName);
                                }
                            }
                        }
                    });
        }

        String currentUid = FirebaseAuth.getInstance().getUid();
        adapter = new MessageAdapter((message, view) -> showPopupMenu(view, message));
        adapter.setOnSystemMessageClickListener(msg -> {
            if (msg.getText() != null && msg.getText().contains("thắp lại")) {
                if (currentUid != null) {
                    StreakService.getInstance().relightChatStreak(currentUid, friendId, chatId, new StreakService.OnRelightCallback() {
                        @Override
                        public void onSuccess(long relightsLeft) {
                            Toast.makeText(ChatDetailActivity.this, "Đã thắp lại chuỗi thành công! 🔥", Toast.LENGTH_SHORT).show();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(ChatDetailActivity.this, message, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            } else if (!"streak_relit".equals(msg.getType()) && !"milestone".equals(msg.getType())) {
                NicknameManager.showNicknamesDialog(this, chatId, friendId, friendName, null);
            }
        });
        LinearLayoutManager layoutManager = new LinearLayoutManager(this);
        layoutManager.setReverseLayout(true);
        layoutManager.setStackFromEnd(true);
        binding.rvMessages.setLayoutManager(layoutManager);
        binding.rvMessages.setAdapter(adapter);

        // Image 1 & Image 2: Input Bar Focus & Typing handlers
        binding.etMessage.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) {
                binding.llLeftActionButtons.setVisibility(View.GONE);
                binding.btnCollapseAction.setVisibility(View.VISIBLE);
            }
        });

        binding.btnCollapseAction.setOnClickListener(v -> {
            binding.llLeftActionButtons.setVisibility(View.VISIBLE);
            binding.btnCollapseAction.setVisibility(View.GONE);
            binding.etMessage.clearFocus();
            android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(binding.etMessage.getWindowToken(), 0);
        });

        binding.etMessage.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setTyping(s.length() > 0);
                if (s.length() > 0) {
                    binding.btnSendOrLike.setText("➢");
                    binding.btnSendOrLike.setTextColor(Color.parseColor("#1877F2"));
                } else {
                    binding.btnSendOrLike.setText("👍");
                    binding.btnSendOrLike.setTextColor(Color.parseColor("#1877F2"));
                }
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        binding.btnSendOrLike.setOnClickListener(v -> {
            String draft = binding.etMessage.getText().toString();
            String text = draft.trim().isEmpty() ? "👍" : draft.trim();
            binding.btnSendOrLike.setEnabled(false);
            viewModel.sendMessage(text).addOnCompleteListener(result -> {
                if (isDestroyed()) return;
                binding.btnSendOrLike.setEnabled(true);
                if (result.isSuccessful()) {
                    if(binding.etMessage.getText().toString().equals(draft)) binding.etMessage.setText("");
                    binding.rvMessages.scrollToPosition(0);
                } else Toast.makeText(this,"Không gửi được tin nhắn. Nội dung đang nhập được giữ lại.",Toast.LENGTH_LONG).show();
            });
        });
        // Quick Actions
        binding.btnCameraAction.setOnClickListener(v -> {
            Intent intent = new Intent(this, com.locketapp.locket_app.features.stories.CreateStoryActivity.class);
            startActivity(intent);
        });

        binding.btnGalleryAction.setOnClickListener(v -> pickChatBackgroundLauncher.launch("image/*"));

        // Voice Recording Handlers (Image 3 & 4)
        binding.btnMicAction.setOnClickListener(v -> startVoiceRecording());
        binding.btnTrashVoiceBar.setOnClickListener(v -> stopVoiceRecording(true));
        binding.btnPausePlayVoiceBar.setOnClickListener(v -> showVoicePreviewDialog());
        binding.btnSendVoiceBar.setOnClickListener(v -> sendRecordedVoiceFile());

        binding.btnRelightStreak.setOnClickListener(v -> viewModel.relightStreak());

        binding.btnCallAudio.setOnClickListener(v -> {
            com.locketapp.locket_app.features.calls.utils.CallManager.getInstance().startCall(this, chatId, friendId, false);
        });
        binding.btnCallVideo.setOnClickListener(v -> {
            com.locketapp.locket_app.features.calls.utils.CallManager.getInstance().startCall(this, chatId, friendId, true);
        });

        binding.btnMore.setOnClickListener(v -> {
            android.widget.PopupMenu popup = new android.widget.PopupMenu(this, v);
            popup.getMenu().add("Chủ đề / Hình nền đoạn chat");
            popup.getMenu().add("Cài đặt đoạn chat");
            popup.setOnMenuItemClickListener(item -> {
                if ("Chủ đề / Hình nền đoạn chat".equals(item.getTitle())) {
                    showThemeSelector();
                } else if ("Cài đặt đoạn chat".equals(item.getTitle())) {
                    Intent intent = new Intent(this, com.locketapp.locket_app.features.chat.ChatSettingsActivity.class);
                    intent.putExtra("chatId", chatId);
                    startActivity(intent);
                }
                return true;
            });
            popup.show();
        });
    }

    private final androidx.activity.result.ActivityResultLauncher<String> pickChatBackgroundLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    try {
                        java.io.InputStream inputStream = getContentResolver().openInputStream(uri);
                        if (inputStream != null) {
                            java.io.File tempFile = java.io.File.createTempFile("chat_bg_", ".jpg", getCacheDir());
                            java.io.FileOutputStream fos = new java.io.FileOutputStream(tempFile);
                            byte[] buf = new byte[1024];
                            int len;
                            while ((len = inputStream.read(buf)) > 0) {
                                fos.write(buf, 0, len);
                            }
                            fos.close();
                            inputStream.close();

                            Toast.makeText(this, "Đang tải hình nền đoạn chat...", Toast.LENGTH_SHORT).show();
                            com.locketapp.locket_app.core.services.CloudinaryService.getInstance().uploadFile(
                                    tempFile, "chat_themes", false, new okhttp3.Callback() {
                                        @Override
                                        public void onFailure(okhttp3.Call call, java.io.IOException e) {
                                            runOnUiThread(() -> Toast.makeText(ChatDetailActivity.this, "Lỗi tải hình nền: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                                        }

                                        @Override
                                        public void onResponse(okhttp3.Call call, okhttp3.Response response) throws java.io.IOException {
                                            if (response.isSuccessful() && response.body() != null) {
                                                try {
                                                    String body = response.body().string();
                                                    org.json.JSONObject json = new org.json.JSONObject(body);
                                                    String url = json.getString("secure_url");
                                                    runOnUiThread(() -> {
                                                        viewModel.updateCustomChatTheme(url);
                                                        Toast.makeText(ChatDetailActivity.this, "Đã cập nhật hình nền đoạn chat!", Toast.LENGTH_SHORT).show();
                                                    });
                                                } catch (Exception e) {
                                                    runOnUiThread(() -> Toast.makeText(ChatDetailActivity.this, "Lỗi phân tích JSON", Toast.LENGTH_SHORT).show());
                                                }
                                            }
                                        }
                                    });
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Không thể đọc ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            });



    private void showThemeSelector() {
        com.locketapp.locket_app.features.profile.ThemeBottomSheet sheet = new com.locketapp.locket_app.features.profile.ThemeBottomSheet(themeName -> {
            if ("Tùy chỉnh".equals(themeName)) {
                pickChatBackgroundLauncher.launch("image/*");
            } else {
                viewModel.updateChatTheme(themeName);
                Toast.makeText(this, "Đã áp dụng chủ đề: " + themeName, Toast.LENGTH_SHORT).show();
            }
        });
        sheet.show(getSupportFragmentManager(), "chat_themes");
    }

    private void observeViewModel() {
        viewModel.getMessages().observe(this, adapter::setMessages);
        
        viewModel.getChatData().observe(this, chat -> {
            if (chat == null) return;
            String theme = chat.getThemeName();
            String customUrl = chat.getCustomThemeUrl();

            if ("Custom".equals(theme) || (customUrl != null && !customUrl.isEmpty())) {
                if (customUrl != null && !customUrl.isEmpty()) {
                    binding.ivChatBackground.setVisibility(View.VISIBLE);
                    Glide.with(this).load(customUrl).into(binding.ivChatBackground);
                }
            } else {
                binding.ivChatBackground.setVisibility(View.GONE);
                int backgroundColor = Color.BLACK;
                int toolbarColor = Color.parseColor("#242526");

                if ("Tối".equals(theme)) {
                    backgroundColor = Color.BLACK;
                } else if ("Neon".equals(theme)) {
                    backgroundColor = Color.parseColor("#121212");
                    toolbarColor = Color.parseColor("#303030");
                } else if ("Hồng".equals(theme)) {
                    backgroundColor = Color.parseColor("#4A148C");
                    toolbarColor = Color.parseColor("#880E4F");
                } else if ("Biển".equals(theme)) {
                    backgroundColor = Color.parseColor("#006064");
                    toolbarColor = Color.parseColor("#00838F");
                } else if ("Ma thuật".equals(theme)) {
                    backgroundColor = Color.parseColor("#311B92");
                    toolbarColor = Color.parseColor("#512DA8");
                }

                binding.getRoot().setBackgroundColor(backgroundColor);
                binding.toolbar.setBackgroundColor(toolbarColor);
            }
            binding.etMessage.setBackgroundColor(Color.parseColor("#3A3B3C"));
        });

        viewModel.getTypingUser().observe(this, typingUid -> {
            if (friendId != null && friendId.equals(typingUid)) {
                binding.tvChatStatus.setText("đang nhập...");
                // Hiệu ứng lượn sóng nhẹ
                binding.tvChatStatus.animate().alpha(0.4f).setDuration(600).withEndAction(() -> 
                    binding.tvChatStatus.animate().alpha(1.0f).setDuration(600).withEndAction(() -> {})
                );
            } else {
                binding.tvChatStatus.animate().cancel();
                binding.tvChatStatus.setAlpha(1.0f);
                listenFriendOnlineStatus();
            }
        });

        viewModel.getStreakCount().observe(this, count -> {
            if (count != null && count > 0) {
                binding.tvStreakBadge.setVisibility(View.VISIBLE);
                updateStreakUI(count, Boolean.TRUE.equals(viewModel.getIsStreakActive().getValue()));
            } else {
                binding.tvStreakBadge.setVisibility(View.GONE);
            }
        });

        viewModel.getIsStreakActive().observe(this, isActive -> {
            Long count = viewModel.getStreakCount().getValue();
            if (count != null && count > 0) {
                updateStreakUI(count, Boolean.TRUE.equals(isActive));
                binding.btnRelightStreak.setVisibility(isActive ? View.GONE : View.VISIBLE);
            }
        });
    }

    private void listenFriendOnlineStatus() {
        if (friendId == null || friendId.isEmpty()) return;
        presenceRegistration = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                .document(friendId)
                .addSnapshotListener((snapshot, error) -> {
                    if (snapshot != null && snapshot.exists()) {
                        Boolean isOnline = snapshot.getBoolean(Constants.FIELD_USER_IS_ONLINE);
                        com.google.firebase.Timestamp lastActive = snapshot.getTimestamp(Constants.FIELD_USER_LAST_ACTIVE);
                        
                        if (Boolean.TRUE.equals(isOnline)) {
                            binding.tvChatStatus.setText("Đang hoạt động");
                            binding.tvChatStatus.setVisibility(View.VISIBLE);
                        } else if (lastActive != null) {
                            String activeStr = formatLastActive(lastActive);
                            binding.tvChatStatus.setText("Hoạt động " + activeStr);
                            binding.tvChatStatus.setVisibility(View.VISIBLE);
                        } else {
                            binding.tvChatStatus.setVisibility(View.GONE);
                        }
                    }
                });
    }

    private String formatLastActive(com.google.firebase.Timestamp timestamp) {
        if (timestamp == null) return "gần đây";
        long now = System.currentTimeMillis();
        long postTime = timestamp.toDate().getTime();
        long diffMillis = now - postTime;
        if (diffMillis < 0) diffMillis = 0;

        long diffMinutes = diffMillis / (60 * 1000);
        long diffHours = diffMillis / (60 * 60 * 1000);
        long diffDays = diffMillis / (24 * 60 * 60 * 1000);

        if (diffMinutes < 1) {
            return "vừa xong";
        } else if (diffMinutes < 60) {
            return diffMinutes + " phút trước";
        } else if (diffHours < 24) {
            return diffHours + " giờ trước";
        } else {
            return diffDays + " ngày trước";
        }
    }

    private void updateStreakUI(long count, boolean isActive) {
        String icon = isActive ? "🔥 " : "❄️ ";
        binding.tvStreakBadge.setText(icon + count);
        
        int color = Color.parseColor(StreakService.getStreakColorHex(count));
        binding.tvStreakBadge.setTextColor(color);
    }

    private void showPopupMenu(View view, com.locketapp.locket_app.data.model.Message message) {
        android.widget.PopupMenu popup = new android.widget.PopupMenu(this, view);
        popup.getMenu().add("Sao chép");
        if (message.getSenderId() != null && message.getSenderId().equals(com.google.firebase.auth.FirebaseAuth.getInstance().getUid())) {
            popup.getMenu().add("Xóa");
        } else {
            popup.getMenu().add("Xóa tin nhắn phía tôi");
        }

        popup.setOnMenuItemClickListener(item -> {
            if ("Xóa".equals(item.getTitle()) || "Xóa tin nhắn phía tôi".equals(item.getTitle())) {
                if ("Xóa".equals(item.getTitle())) {
                    new androidx.appcompat.app.AlertDialog.Builder(this)
                        .setTitle("Xóa tin nhắn")
                        .setItems(new String[]{"Gỡ tin nhắn đối với mọi người", "Gỡ tin nhắn đối với bạn"}, (dialog, which) -> {
                            if (which == 0) viewModel.deleteMessageForAll(message.getId());
                            else viewModel.hideMessageForMe(message.getId());
                        }).show();
                } else {
                    viewModel.hideMessageForMe(message.getId());
                }
            } else if ("Sao chép".equals(item.getTitle())) {
                android.content.ClipboardManager clipboard = (android.content.ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                android.content.ClipData clip = android.content.ClipData.newPlainText("chat_msg", message.getText());
                clipboard.setPrimaryClip(clip);
                Toast.makeText(this, "Đã sao chép", Toast.LENGTH_SHORT).show();
            }
            return true;
        });
        popup.show();
    }

    private void startVoiceRecording() {
        if (androidx.core.content.ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.RECORD_AUDIO}, 102);
            return;
        }

        try {
            audioFile = java.io.File.createTempFile("voice_", ".3gp", getCacheDir());
            mediaRecorder = new android.media.MediaRecorder();
            mediaRecorder.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
            mediaRecorder.setOutputFormat(android.media.MediaRecorder.OutputFormat.THREE_GPP);
            mediaRecorder.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AMR_NB);
            mediaRecorder.setOutputFile(audioFile.getAbsolutePath());
            mediaRecorder.prepare();
            mediaRecorder.start();

            secondsRecorded = 0;
            isPaused = false;
            binding.llNormalInputBar.setVisibility(View.GONE);
            binding.llVoiceRecordBar.setVisibility(View.VISIBLE);
            binding.ivPausePlayIcon.setImageResource(android.R.drawable.ic_media_pause);

            timerRunnable = new Runnable() {
                @Override
                public void run() {
                    if (!isPaused) {
                        secondsRecorded++;
                        int mins = secondsRecorded / 60;
                        int secs = secondsRecorded % 60;
                        binding.tvVoiceTimerBar.setText(String.format(java.util.Locale.getDefault(), "%d:%02d", mins, secs));
                    }
                    timerHandler.postDelayed(this, 1000);
                }
            };
            timerHandler.postDelayed(timerRunnable, 1000);

            Toast.makeText(this, "Đang ghi âm...", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Không thể bắt đầu ghi âm: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void stopVoiceRecording(boolean discard) {
        timerHandler.removeCallbacks(timerRunnable);
        try {
            if (mediaRecorder != null) {
                mediaRecorder.stop();
                mediaRecorder.release();
                mediaRecorder = null;
            }
        } catch (Exception ignored) {}

        binding.llVoiceRecordBar.setVisibility(View.GONE);
        binding.llNormalInputBar.setVisibility(View.VISIBLE);

        if (discard && audioFile != null && audioFile.exists()) {
            audioFile.delete();
            Toast.makeText(this, "Đã hủy ghi âm", Toast.LENGTH_SHORT).show();
        } else if (!discard) {
            Toast.makeText(this, "Đã lưu bản ghi âm", Toast.LENGTH_SHORT).show();
        }
    }

    private void showVoicePreviewDialog() {
        if (mediaRecorder != null) {
            try {
                mediaRecorder.stop();
                mediaRecorder.release();
                mediaRecorder = null;
                timerHandler.removeCallbacks(timerRunnable);
            } catch (Exception ignored) {}
        }

        com.google.android.material.bottomsheet.BottomSheetDialog sheetDialog = new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_voice_preview, binding.getRoot(), false);
        sheetDialog.setContentView(view);

        ImageView btnPlayPreview = view.findViewById(R.id.btnPausePlayPreview);
        TextView tvTimerPreview = view.findViewById(R.id.tvTimerPreview);

        int mins = secondsRecorded / 60;
        int secs = secondsRecorded % 60;
        tvTimerPreview.setText(String.format(java.util.Locale.getDefault(), "%d:%02d", mins, secs));

        final boolean[] isPlaying = {false};

        btnPlayPreview.setOnClickListener(v -> {
            if (!isPlaying[0]) {
                try {
                    if (audioFile != null && audioFile.exists()) {
                        mediaPlayer = new android.media.MediaPlayer();
                        mediaPlayer.setDataSource(audioFile.getAbsolutePath());
                        mediaPlayer.prepare();
                        mediaPlayer.start();
                        isPlaying[0] = true;
                        btnPlayPreview.setImageResource(android.R.drawable.ic_media_pause);
                        mediaPlayer.setOnCompletionListener(mp -> {
                            isPlaying[0] = false;
                            btnPlayPreview.setImageResource(android.R.drawable.ic_media_play);
                        });
                    }
                } catch (Exception e) {
                    Toast.makeText(this, "Lỗi phát âm thanh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                }
            } else {
                if (mediaPlayer != null) {
                    try {
                        mediaPlayer.stop();
                        mediaPlayer.release();
                        mediaPlayer = null;
                    } catch (Exception ignored) {}
                }
                isPlaying[0] = false;
                btnPlayPreview.setImageResource(android.R.drawable.ic_media_play);
            }
        });

        view.findViewById(R.id.btnDeleteVoiceLog).setOnClickListener(v -> {
            if (mediaPlayer != null) {
                try { mediaPlayer.release(); } catch (Exception ignored) {}
                mediaPlayer = null;
            }
            sheetDialog.dismiss();
            stopVoiceRecording(true);
        });

        view.findViewById(R.id.btnRefreshVoiceLog).setOnClickListener(v -> {
            if (mediaPlayer != null) {
                try { mediaPlayer.release(); } catch (Exception ignored) {}
                mediaPlayer = null;
            }
            sheetDialog.dismiss();
            if (audioFile != null && audioFile.exists()) audioFile.delete();
            startVoiceRecording();
        });

        view.findViewById(R.id.btnSendVoiceLog).setOnClickListener(v -> {
            if (mediaPlayer != null) {
                try { mediaPlayer.release(); } catch (Exception ignored) {}
                mediaPlayer = null;
            }
            sheetDialog.dismiss();
            sendRecordedVoiceFile();
        });

        sheetDialog.setOnDismissListener(dialog -> {
            if (mediaPlayer != null) {
                try { mediaPlayer.release(); } catch (Exception ignored) {}
                mediaPlayer = null;
            }
        });

        sheetDialog.show();
    }

    private void sendRecordedVoiceFile() {
        stopVoiceRecording(false);
        final File recording = audioFile;
        final int duration = secondsRecorded;
        if(recording == null || !recording.exists() || recording.length() == 0 || duration < 1) {
            Toast.makeText(this,"Bản ghi quá ngắn. Vui lòng ghi âm lại.",Toast.LENGTH_LONG).show(); return;
        }
        Toast.makeText(this,"Đang gửi tin nhắn thoại…",Toast.LENGTH_SHORT).show();
        com.locketapp.locket_app.core.services.CloudinaryService.getInstance().uploadFile(recording,"chat_voices",true,new okhttp3.Callback() {
            @Override public void onFailure(okhttp3.Call call,IOException error) { voiceFailure(); }
            @Override public void onResponse(okhttp3.Call call,okhttp3.Response response) {
                try (okhttp3.Response result = response) {
                    if(!result.isSuccessful() || result.body() == null) { voiceFailure(); return; }
                    String url = new org.json.JSONObject(result.body().string()).getString("secure_url");
                    runOnUiThread(() -> viewModel.sendAudioMessage(url,duration).addOnCompleteListener(sent -> {
                        if(sent.isSuccessful()) recording.delete();
                        if(!isDestroyed()) Toast.makeText(ChatDetailActivity.this,sent.isSuccessful() ? "Đã gửi tin nhắn thoại." : "Chưa gửi được tin nhắn thoại. Hãy thử lại.",Toast.LENGTH_LONG).show();
                    }));
                } catch(Exception error) { voiceFailure(); }
            }
        });
    }
    private void voiceFailure() {
        runOnUiThread(() -> { if(!isDestroyed()) Toast.makeText(this,"Không tải được bản ghi. Kiểm tra mạng và thử lại.",Toast.LENGTH_LONG).show(); });
    }
    @Override protected void onDestroy() {
        timerHandler.removeCallbacksAndMessages(null);
        if(mediaRecorder != null) { try { mediaRecorder.stop(); } catch(Exception ignored) {} mediaRecorder.release(); mediaRecorder = null; }
        if(mediaPlayer != null) { mediaPlayer.release(); mediaPlayer = null; }
        if(adapter != null) adapter.release();
        if(headerRegistration != null) headerRegistration.remove();
        if(presenceRegistration != null) presenceRegistration.remove();
        super.onDestroy();
    }
}
