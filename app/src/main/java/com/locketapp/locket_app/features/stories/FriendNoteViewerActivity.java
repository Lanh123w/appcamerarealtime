package com.locketapp.locket_app.features.stories;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;

public class FriendNoteViewerActivity extends AppCompatActivity {
    private String targetUserId;
    private EditText etReplyInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_note_viewer);

        String noteContent = getIntent().getStringExtra("noteContent");
        String userName = getIntent().getStringExtra("userName");
        targetUserId = getIntent().getStringExtra("userId");
        String avatarUrl = getIntent().getStringExtra("avatarUrl");

        TextView tvTopNameTime = findViewById(R.id.tvTopNameTime);
        TextView tvCenterNote = findViewById(R.id.tvCenterNote);
        ShapeableImageView ivSmallAvatar = findViewById(R.id.ivSmallAvatar);
        ShapeableImageView ivCenterAvatar = findViewById(R.id.ivCenterAvatar);
        ImageView ivBlurredBg = findViewById(R.id.ivBlurredBg);
        etReplyInput = findViewById(R.id.etReplyInput);

        if (userName != null) {
            tvTopNameTime.setText(userName + " • Mới");
        }
        if (noteContent != null) {
            tvCenterNote.setText(noteContent);
        }
        if (avatarUrl != null && !avatarUrl.isEmpty()) {
            Glide.with(this).load(avatarUrl).into(ivSmallAvatar);
            Glide.with(this).load(avatarUrl).into(ivCenterAvatar);
            Glide.with(this).load(avatarUrl).into(ivBlurredBg);
        }

        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid != null && targetUserId != null && !myUid.equals(targetUserId)) {
            FirebaseFirestore.getInstance().collection("notes").document(targetUserId).collection("views").document(myUid)
                    .set(java.util.Collections.singletonMap("viewedAt", com.google.firebase.firestore.FieldValue.serverTimestamp()));
        }

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());

        findViewById(R.id.btnSendReply).setOnClickListener(v -> {
            String text = etReplyInput.getText().toString().trim();
            if (!text.isEmpty()) {
                sendDirectMessage(text, false);
            }
        });

        setupReaction(R.id.btnReact1, "👏");
        setupReaction(R.id.btnReact2, "😂");
        setupReaction(R.id.btnReact3, "😭");
        setupReaction(R.id.btnReact4, "😮");
        setupReaction(R.id.btnReact5, "😍");
    }

    private void setupReaction(int viewId, String emoji) {
        findViewById(viewId).setOnClickListener(v -> {
            sendDirectMessage(emoji, true);
        });
    }

    private void sendDirectMessage(String message, boolean isReaction) {
        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null || targetUserId == null) return;

        if (isReaction) {
            FirebaseFirestore.getInstance().collection("notes").document(targetUserId).collection("views").document(myUid)
                    .set(java.util.Collections.singletonMap("reaction", message), com.google.firebase.firestore.SetOptions.merge());
        }

        com.locketapp.locket_app.features.calls.utils.CallManager.getInstance().getOrCreateChatId(myUid, targetUserId, chatId -> {
            if (chatId != null) {
                java.util.Map<String, Object> msg = new java.util.HashMap<>();
                msg.put(Constants.FIELD_MSG_SENDER_ID, myUid);
                msg.put(Constants.FIELD_MSG_TEXT, isReaction ? "Đã thả cảm xúc " + message + " vào ghi chú của bạn." : message);
                msg.put(Constants.FIELD_MSG_CREATED_AT, com.google.firebase.firestore.FieldValue.serverTimestamp());
                msg.put("type", "note_reply");

                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS).document(chatId)
                        .collection(Constants.COLLECTION_MESSAGES).add(msg)
                        .addOnSuccessListener(aVoid -> {
                            Toast.makeText(this, "Đã gửi " + (isReaction ? "cảm xúc" : "tin nhắn") + "!", Toast.LENGTH_SHORT).show();
                            finish();
                        });

                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS).document(chatId)
                        .update(Constants.FIELD_CHAT_LAST_MESSAGE, isReaction ? "Thả cảm xúc " + message : message,
                                Constants.FIELD_CHAT_LAST_TIMESTAMP, com.google.firebase.firestore.FieldValue.serverTimestamp());
            }
        });
    }
}
