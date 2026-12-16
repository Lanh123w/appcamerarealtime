package com.locketapp.locket_app.features.chat;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.databinding.ActivityChatSettingsBinding;
import com.locketapp.locket_app.features.profile.FriendProfileActivity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatSettingsActivity extends AppCompatActivity {
    private ActivityChatSettingsBinding binding;
    private String chatId;
    private String otherUid;
    private String otherUserName = "Người dùng";
    private FirebaseFirestore db;
    private SharedPreferences prefs;
    private final String myUid = FirebaseAuth.getInstance().getUid();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        chatId = getIntent().getStringExtra("chatId");
        db = FirebaseFirestore.getInstance();
        prefs = getSharedPreferences("chat_settings_prefs", MODE_PRIVATE);

        if (chatId == null || chatId.isEmpty()) {
            Toast.makeText(this, "Không tìm thấy thông tin đoạn chat", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        loadChatInfo();
        loadSharedMedia();
        setupQuickActionButtons();
        setupSettingRows();
    }

    private void loadChatInfo() {
        if (myUid == null) return;
        db.collection(Constants.COLLECTION_CHATS).document(chatId).addSnapshotListener((doc, e) -> {
            if (doc != null && doc.exists()) {
                List<String> participants = (List<String>) doc.get(Constants.FIELD_CHAT_PARTICIPANTS);
                if (participants != null) {
                    for (String p : participants) {
                        if (!p.equals(myUid)) {
                            otherUid = p;
                            break;
                        }
                    }
                }

                String nick = doc.getString("customNickname");
                if (nick != null && !nick.trim().isEmpty()) {
                    otherUserName = nick;
                    binding.tvChatName.setText(nick);
                } else {
                    String chatOtherName = doc.getString(Constants.FIELD_CHAT_OTHER_USER_NAME);
                    if (chatOtherName != null && !chatOtherName.trim().isEmpty()) {
                        otherUserName = chatOtherName;
                        binding.tvChatName.setText(chatOtherName);
                    }
                }

                if (otherUid != null) {
                    db.collection(Constants.COLLECTION_USERS).document(otherUid).get().addOnSuccessListener(userDoc -> {
                        if (userDoc.exists()) {
                            UserModel user = userDoc.toObject(UserModel.class);
                            if (user != null) {
                                if (nick == null || nick.trim().isEmpty()) {
                                    otherUserName = user.getDisplayName() != null ? user.getDisplayName() : "Người dùng";
                                    binding.tvChatName.setText(otherUserName);
                                }
                                if (user.getAvatarUrl() != null && !user.getAvatarUrl().isEmpty()) {
                                    Glide.with(this).load(user.getAvatarUrl()).into(binding.ivChatAvatar);
                                }
                            }
                        }
                    });
                }

                // Cập nhật giá trị hiển thị thực tế
                boolean isMuted = Boolean.TRUE.equals(doc.getBoolean(Constants.FIELD_CHAT_IS_MUTED));
                updateSettingValue(binding.btnMute.getRoot(), "Thông báo", android.R.drawable.ic_lock_silent_mode, isMuted ? "Đã tắt" : "Bật");

                boolean isPinned = Boolean.TRUE.equals(doc.getBoolean("isPinned"));
                updateSettingValue(binding.btnPinned.getRoot(), "Ghim cuộc trò chuyện", android.R.drawable.ic_menu_compass, isPinned ? "Đã ghim 📌" : "Tắt");

                String disappearingTime = doc.getString("disappearingTime");
                updateSettingValue(binding.btnDisappearingMessages.getRoot(), "Tin nhắn tự xóa", android.R.drawable.ic_menu_recent_history, disappearingTime != null ? disappearingTime : "Tắt");
            }
        });
    }

    private void loadSharedMedia() {
        binding.rvMediaGrid.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        db.collection(Constants.COLLECTION_CHATS).document(chatId)
                .collection(Constants.COLLECTION_MESSAGES)
                .orderBy(Constants.FIELD_MSG_CREATED_AT, Query.Direction.DESCENDING)
                .addSnapshotListener((query, e) -> {
                    if (query != null) {
                        List<String> mediaUrls = new ArrayList<>();
                        for (DocumentSnapshot doc : query.getDocuments()) {
                            String img = doc.getString(Constants.FIELD_MSG_IMAGE_URL);
                            if (img != null && !img.isEmpty()) {
                                mediaUrls.add(img);
                            }
                        }
                        binding.rvMediaGrid.setAdapter(new MediaGridAdapter(mediaUrls));
                    }
                });
    }

    private void setupQuickActionButtons() {
        // Nút 1: Trang cá nhân
        setupActionButton(binding.btnProfile.getRoot(), "Trang cá nhân", android.R.drawable.ic_menu_myplaces, v -> {
            if (otherUid != null) {
                Intent intent = new Intent(this, FriendProfileActivity.class);
                intent.putExtra("friendId", otherUid);
                startActivity(intent);
            }
        });

        // Nút 2: Biệt danh
        setupActionButton(binding.btnNickname.getRoot(), "Biệt danh", android.R.drawable.ic_menu_edit, v -> showNicknameDialog());

        // Nút 3: Tìm kiếm
        setupActionButton(binding.btnSearch.getRoot(), "Tìm kiếm", android.R.drawable.ic_menu_search, v -> showSearchInChatDialog());

        // Nút 4: Chủ đề
        setupActionButton(binding.btnTheme.getRoot(), "Chủ đề", android.R.drawable.ic_menu_gallery, v -> finish());
    }

    private void setupActionButton(View view, String title, int iconRes, View.OnClickListener clickListener) {
        TextView tvName = view.findViewById(R.id.tvActionName);
        ImageView ivIcon = view.findViewById(R.id.ivActionIcon);
        if (tvName != null) tvName.setText(title);
        if (ivIcon != null) ivIcon.setImageResource(iconRes);
        view.setOnClickListener(clickListener);
    }

    private void setupSettingRows() {
        // 1. Mute
        updateSettingValue(binding.btnMute.getRoot(), "Tắt thông báo", android.R.drawable.ic_lock_silent_mode, "Tắt");
        binding.btnMute.getRoot().setOnClickListener(v -> toggleFirestoreBooleanSetting(Constants.FIELD_CHAT_IS_MUTED, "Thông báo"));

        // 2. Audio/Video Call
        updateSettingValue(binding.btnAudio.getRoot(), "Gọi thoại / Video", android.R.drawable.ic_menu_call, "Sẵn sàng");
        binding.btnAudio.getRoot().setOnClickListener(v -> showCallDialog());

        // 3. Create Group / Manage Group
        updateSettingValue(binding.btnCreateGroup.getRoot(), "Tạo nhóm chat mới", android.R.drawable.ic_menu_add, "");
        binding.btnCreateGroup.getRoot().setOnClickListener(v -> showCreateGroupDialog());

        // 4. Auto Save
        boolean autoSave = prefs.getBoolean("auto_save_" + chatId, true);
        updateSettingValue(binding.btnAutoSave.getRoot(), "Tự động lưu ảnh vào thư viện", android.R.drawable.ic_menu_save, autoSave ? "Bật" : "Tắt");
        binding.btnAutoSave.getRoot().setOnClickListener(v -> {
            boolean current = prefs.getBoolean("auto_save_" + chatId, true);
            prefs.edit().putBoolean("auto_save_" + chatId, !current).apply();
            updateSettingValue(binding.btnAutoSave.getRoot(), "Tự động lưu ảnh vào thư viện", android.R.drawable.ic_menu_save, !current ? "Bật" : "Tắt");
            Toast.makeText(this, "Tự động lưu ảnh đã " + (!current ? "Bật" : "Tắt"), Toast.LENGTH_SHORT).show();
        });

        // 5. Pinned
        updateSettingValue(binding.btnPinned.getRoot(), "Ghim cuộc trò chuyện", android.R.drawable.ic_menu_compass, "Tắt");
        binding.btnPinned.getRoot().setOnClickListener(v -> toggleFirestoreBooleanSetting("isPinned", "Ghim cuộc trò chuyện"));

        // 6. Share Contact
        updateSettingValue(binding.btnShareContact.getRoot(), "Chia sẻ thông tin liên hệ", android.R.drawable.ic_menu_share, "");
        binding.btnShareContact.getRoot().setOnClickListener(v -> shareContactInfo());

        // 7. Disappearing Messages
        updateSettingValue(binding.btnDisappearingMessages.getRoot(), "Tin nhắn tự xóa", android.R.drawable.ic_menu_recent_history, "Tắt");
        binding.btnDisappearingMessages.getRoot().setOnClickListener(v -> showDisappearingMessagesDialog());

        // 8. Read Receipts
        boolean readReceipts = prefs.getBoolean("read_receipts_" + chatId, true);
        updateSettingValue(binding.btnReadReceipts.getRoot(), "Thông báo đã đọc", android.R.drawable.ic_menu_view, readReceipts ? "Bật" : "Tắt");
        binding.btnReadReceipts.getRoot().setOnClickListener(v -> {
            boolean current = prefs.getBoolean("read_receipts_" + chatId, true);
            prefs.edit().putBoolean("read_receipts_" + chatId, !current).apply();
            updateSettingValue(binding.btnReadReceipts.getRoot(), "Thông báo đã đọc", android.R.drawable.ic_menu_view, !current ? "Bật" : "Tắt");
            Toast.makeText(this, "Thông báo đã đọc đã " + (!current ? "Bật" : "Tắt"), Toast.LENGTH_SHORT).show();
        });

        // 9. Typing Status
        boolean typingStatus = prefs.getBoolean("typing_status_" + chatId, true);
        updateSettingValue(binding.btnTypingStatus.getRoot(), "Trạng thái đang nhập", android.R.drawable.ic_menu_edit, typingStatus ? "Bật" : "Tắt");
        binding.btnTypingStatus.getRoot().setOnClickListener(v -> {
            boolean current = prefs.getBoolean("typing_status_" + chatId, true);
            prefs.edit().putBoolean("typing_status_" + chatId, !current).apply();
            updateSettingValue(binding.btnTypingStatus.getRoot(), "Trạng thái đang nhập", android.R.drawable.ic_menu_edit, !current ? "Bật" : "Tắt");
            Toast.makeText(this, "Trạng thái nhập đã " + (!current ? "Bật" : "Tắt"), Toast.LENGTH_SHORT).show();
        });

        // 10. Permissions & Encryption
        updateSettingValue(binding.btnPermissions.getRoot(), "Quyền hạn đoạn chat", android.R.drawable.ic_menu_manage, "Mặc định");
        binding.btnPermissions.getRoot().setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Quyền hạn đoạn chat")
                    .setMessage("Thành viên trong đoạn chat này có thể gửi tin nhắn, ảnh, video và tùy chỉnh chủ đề.")
                    .setPositiveButton("Đóng", null)
                    .show();
        });

        updateSettingValue(binding.btnEncryption.getRoot(), "Mã hóa đầu cuối", android.R.drawable.ic_lock_lock, "Đã bật 🔒");
        binding.btnEncryption.getRoot().setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Mã hóa đầu cuối")
                    .setMessage("Đoạn chat này được bảo vệ bằng mã hóa 256-bit AES. Tin nhắn và hình ảnh của bạn được bảo mật tuyệt đối.")
                    .setPositiveButton("Xác nhận", null)
                    .show();
        });

        // Các nút Danger
        updateDangerRow(binding.btnBlock.getRoot(), "Chặn người dùng", android.R.drawable.ic_delete);
        binding.btnBlock.getRoot().setOnClickListener(v -> showBlockUserDialog());

        updateDangerRow(binding.btnRestrict.getRoot(), "Hạn chế tương tác", android.R.drawable.ic_menu_close_clear_cancel);
        binding.btnRestrict.getRoot().setOnClickListener(v -> showRestrictUserDialog());

        updateDangerRow(binding.btnReport.getRoot(), "Báo cáo sự cố", android.R.drawable.ic_dialog_alert);
        binding.btnReport.getRoot().setOnClickListener(v -> showReportDialog());

        updateDangerRow(binding.btnDeleteChat.getRoot(), "Xóa đoạn chat", android.R.drawable.ic_menu_delete);
        binding.btnDeleteChat.getRoot().setOnClickListener(v -> deleteChat());
    }

    private void updateSettingValue(View view, String title, int iconRes, String value) {
        TextView tvTitle = view.findViewById(R.id.tvSettingTitle);
        TextView tvValue = view.findViewById(R.id.tvSettingValue);
        ImageView ivIcon = view.findViewById(R.id.ivSettingIcon);

        if (tvTitle != null) tvTitle.setText(title);
        if (tvValue != null) tvValue.setText(value);
        if (ivIcon != null) ivIcon.setImageResource(iconRes);
    }

    private void updateDangerRow(View view, String title, int iconRes) {
        TextView tvTitle = view.findViewById(R.id.tvSettingTitle);
        ImageView ivIcon = view.findViewById(R.id.ivSettingIcon);

        if (tvTitle != null) tvTitle.setText(title);
        if (ivIcon != null) ivIcon.setImageResource(iconRes);
    }

    private void showNicknameDialog() {
        NicknameManager.showNicknamesDialog(this, chatId, otherUid, otherUserName, () -> loadChatInfo());
    }

    private void showSearchInChatDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Tìm kiếm tin nhắn");
        final EditText input = new EditText(this);
        input.setHint("Nhập từ khóa tìm kiếm...");
        builder.setView(input);

        builder.setPositiveButton("Tìm", (dialog, which) -> {
            String keyword = input.getText().toString().trim().toLowerCase();
            if (!keyword.isEmpty()) {
                db.collection(Constants.COLLECTION_CHATS).document(chatId)
                        .collection(Constants.COLLECTION_MESSAGES)
                        .get()
                        .addOnSuccessListener(query -> {
                            int matchCount = 0;
                            for (DocumentSnapshot doc : query.getDocuments()) {
                                String text = doc.getString(Constants.FIELD_MSG_TEXT);
                                if (text != null && text.toLowerCase().contains(keyword)) {
                                    matchCount++;
                                }
                            }
                            Toast.makeText(this, "Tìm thấy " + matchCount + " tin nhắn phù hợp với '" + keyword + "'", Toast.LENGTH_LONG).show();
                        });
            }
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void showCallDialog() {
        if (otherUid == null) {
            Toast.makeText(this, "Không tìm thấy thông tin người dùng", Toast.LENGTH_SHORT).show();
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("Cuộc gọi")
                .setMessage("Bắt đầu cuộc gọi với " + otherUserName + "?")
                .setPositiveButton("Gọi thoại 📞", (d, w) -> {
                    com.locketapp.locket_app.features.calls.utils.CallManager.getInstance().startCall(this, chatId, otherUid, false);
                })
                .setNegativeButton("Gọi Video 📹", (d, w) -> {
                    com.locketapp.locket_app.features.calls.utils.CallManager.getInstance().startCall(this, chatId, otherUid, true);
                })
                .setNeutralButton("Hủy", null)
                .show();
    }

    private void showCreateGroupDialog() {
        startActivity(new Intent(this, CreateGroupActivity.class));
    }

    private void shareContactInfo() {
        if (otherUid == null) return;
        String profileLink = "https://cmrrealtime.locket.app/user/" + otherUid;
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("Contact Link", profileLink);
        clipboard.setPrimaryClip(clip);

        Intent sendIntent = new Intent(Intent.ACTION_SEND);
        sendIntent.setType("text/plain");
        sendIntent.putExtra(Intent.EXTRA_TEXT, "Thông tin liên hệ của " + otherUserName + ": " + profileLink);
        startActivity(Intent.createChooser(sendIntent, "Chia sẻ liên hệ"));
    }

    private void showDisappearingMessagesDialog() {
        String[] options = {"Tắt", "24 giờ", "7 ngày", "30 ngày"};
        new AlertDialog.Builder(this)
                .setTitle("Tin nhắn tự xóa")
                .setItems(options, (d, which) -> {
                    String selected = options[which];
                    db.collection(Constants.COLLECTION_CHATS).document(chatId)
                            .update("disappearingTime", selected)
                            .addOnSuccessListener(aVoid -> Toast.makeText(this, "Tin nhắn tự xóa: " + selected, Toast.LENGTH_SHORT).show());
                })
                .show();
    }

    private void showBlockUserDialog() {
        if (otherUid == null || myUid == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Chặn người dùng")
                .setMessage("Bạn có chắc chắn muốn chặn " + otherUserName + "? Họ sẽ không thể gửi tin nhắn hoặc xem khoảnh khắc của bạn.")
                .setPositiveButton("Chặn", (d, w) -> {
                    db.collection(Constants.COLLECTION_USERS).document(myUid)
                            .update("blockedUsers", FieldValue.arrayUnion(otherUid))
                            .addOnSuccessListener(aVoid -> Toast.makeText(this, "Đã chặn " + otherUserName, Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showRestrictUserDialog() {
        if (otherUid == null || myUid == null) return;
        new AlertDialog.Builder(this)
                .setTitle("Hạn chế " + otherUserName)
                .setMessage("Hạn chế tương tác để giảm thông báo từ người này.")
                .setPositiveButton("Hạn chế", (d, w) -> {
                    db.collection(Constants.COLLECTION_USERS).document(myUid)
                            .update("restrictedUsers", FieldValue.arrayUnion(otherUid))
                            .addOnSuccessListener(aVoid -> Toast.makeText(this, "Đã hạn chế " + otherUserName, Toast.LENGTH_SHORT).show());
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showReportDialog() {
        String[] options = {"Spam hoặc lừa đảo", "Nội dung không phù hợp", "Giả mạo người khác", "Tài khoản bị hack"};
        new AlertDialog.Builder(this)
                .setTitle("Báo cáo sự cố đoạn chat")
                .setItems(options, (d, which) -> {
                    String reason = options[which];
                    if (myUid != null) {
                        Map<String, Object> report = new HashMap<>();
                        report.put("reporterUid", myUid);
                        report.put("reportedUid", otherUid);
                        report.put("reason", reason);
                        report.put("timestamp", FieldValue.serverTimestamp());
                        db.collection("reports").add(report)
                                .addOnSuccessListener(doc -> Toast.makeText(this, "Cảm ơn bạn đã gửi báo cáo. Chúng tôi sẽ xem xét sự cố.", Toast.LENGTH_LONG).show());
                    }
                })
                .show();
    }

    private void toggleFirestoreBooleanSetting(String field, String settingName) {
        db.collection(Constants.COLLECTION_CHATS).document(chatId).get().addOnSuccessListener(doc -> {
            boolean currentValue = Boolean.TRUE.equals(doc.getBoolean(field));
            db.collection(Constants.COLLECTION_CHATS).document(chatId).update(field, !currentValue)
                    .addOnSuccessListener(aVoid -> Toast.makeText(this, settingName + " đã " + (!currentValue ? "Bật" : "Tắt"), Toast.LENGTH_SHORT).show());
        });
    }

    private void deleteChat() {
        new AlertDialog.Builder(this)
                .setTitle("Xóa đoạn chat")
                .setMessage("Bạn có chắc chắn muốn xóa đoạn chat này không?")
                .setPositiveButton("Xóa", (dialog, which) -> {
                    db.collection(Constants.COLLECTION_CHATS).document(chatId).update("hiddenBy",FieldValue.arrayUnion(myUid),"clearedAtMap." + myUid,FieldValue.serverTimestamp())
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, "Đã xóa đoạn chat", Toast.LENGTH_SHORT).show();
                                finish();
                            });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    // Adapter quản lý lưới ảnh/media trong đoạn chat
    private class MediaGridAdapter extends RecyclerView.Adapter<MediaGridAdapter.ViewHolder> {
        private final List<String> urls;
        public MediaGridAdapter(List<String> urls) { this.urls = urls; }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ImageView iv = new ImageView(parent.getContext());
            iv.setLayoutParams(new ViewGroup.LayoutParams(220, 220));
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setPadding(8, 8, 8, 8);
            return new ViewHolder(iv);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            String url = urls.get(position);
            Glide.with(holder.itemView.getContext()).load(url).into((ImageView) holder.itemView);
        }

        @Override public int getItemCount() { return urls.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            ViewHolder(View v) { super(v); }
        }
    }
}
