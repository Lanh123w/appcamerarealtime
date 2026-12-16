package com.locketapp.locket_app.features.chat;

import android.app.Activity;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import java.util.HashMap;
import java.util.Map;

public class NicknameManager {

    public static void showNicknamesDialog(Activity activity, String chatId, String friendId, String friendName, Runnable onUpdated) {
        if (activity == null || chatId == null) return;

        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null) return;

        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_friend_filter_popover, null);
        dialog.setContentView(view);
        TextView tvTitle = new TextView(activity);
        tvTitle.setText("Biệt danh");
        tvTitle.setTextColor(Color.WHITE);
        tvTitle.setTextSize(18f);
        tvTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        tvTitle.setPadding(40, 30, 40, 20);

        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.addView(tvTitle);
        dialog.setContentView(container);

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS).document(chatId).get()
                .addOnSuccessListener(chatDoc -> {
                    if (!chatDoc.exists()) return;

                    Map<String, String> nicknames = (Map<String, String>) chatDoc.get("nicknames");
                    if (nicknames == null) nicknames = new HashMap<>();

                    String myNick = nicknames.get(myUid);
                    String friendNick = nicknames.get(friendId);
                    if (friendNick == null || friendNick.isEmpty()) {
                        friendNick = chatDoc.getString("customNickname");
                    }

                    // Item 1: Bạn (Chính mình)
                    View rowMy = createNicknameRow(activity, myUid, "Bạn", myNick);
                    final String finalMyNick = myNick;
                    rowMy.setOnClickListener(v -> {
                        dialog.dismiss();
                        showEditNicknameDialog(activity, chatId, myUid, "bản thân", friendName, finalMyNick, onUpdated);
                    });
                    container.addView(rowMy);

                    // Item 2: Bạn bè
                    View rowFriend = createNicknameRow(activity, friendId, friendName != null ? friendName : "Bạn bè", friendNick);
                    final String finalFriendNick = friendNick;
                    rowFriend.setOnClickListener(v -> {
                        dialog.dismiss();
                        showEditNicknameDialog(activity, chatId, friendId, friendName != null ? friendName : "Bạn bè", friendName, finalFriendNick, onUpdated);
                    });
                    container.addView(rowFriend);

                    dialog.setContentView(container);
                    dialog.show();
                });
    }

    private static View createNicknameRow(Activity activity, String uid, String displayName, String currentNick) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.setPadding(40, 24, 40, 24);
        row.setClickable(true);
        row.setFocusable(true);
        row.setBackgroundResource(android.R.drawable.list_selector_background);

        com.google.android.material.imageview.ShapeableImageView ivAvatar = new com.google.android.material.imageview.ShapeableImageView(activity);
        LinearLayout.LayoutParams lpImg = new LinearLayout.LayoutParams(110, 110);
        ivAvatar.setLayoutParams(lpImg);
        ivAvatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ivAvatar.setImageResource(R.drawable.default_avatar);

        if (uid != null) {
            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(uid).get()
                    .addOnSuccessListener(doc -> {
                        if (doc.exists()) {
                            String avt = doc.getString(Constants.FIELD_USER_AVATAR_URL);
                            if (avt != null && !avt.isEmpty()) {
                                Glide.with(activity).load(avt).into(ivAvatar);
                            }
                        }
                    });
        }

        LinearLayout col = new LinearLayout(activity);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lpCol = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lpCol.setMargins(30, 0, 0, 0);
        col.setLayoutParams(lpCol);

        TextView tvName = new TextView(activity);
        tvName.setText(displayName);
        tvName.setTextColor(Color.WHITE);
        tvName.setTextSize(16f);
        tvName.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView tvNick = new TextView(activity);
        tvNick.setText(currentNick != null && !currentNick.trim().isEmpty() ? currentNick : "Đặt biệt danh");
        tvNick.setTextColor(Color.parseColor("#B0B3B8"));
        tvNick.setTextSize(14f);

        col.addView(tvName);
        col.addView(tvNick);

        row.addView(ivAvatar);
        row.addView(col);

        return row;
    }

    private static void showEditNicknameDialog(Activity activity, String chatId, String targetUid, String targetLabel, String friendName, String currentNick, Runnable onUpdated) {
        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null) return;

        boolean isSelf = targetUid.equals(myUid);

        AlertDialog.Builder builder = new AlertDialog.Builder(activity);
        builder.setTitle("Đặt biệt danh cho " + (isSelf ? "chính bạn" : displayNameFor(targetLabel, friendName)));

        final EditText input = new EditText(activity);
        input.setHint("Nhập biệt danh...");
        if (currentNick != null) input.setText(currentNick);
        builder.setView(input);

        builder.setPositiveButton("Lưu", (d, w) -> {
            String newNick = input.getText().toString().trim();
            saveNicknameToFirestore(activity, chatId, targetUid, newNick, isSelf, friendName, onUpdated);
        });

        if (currentNick != null && !currentNick.isEmpty()) {
            builder.setNeutralButton("Gỡ", (d, w) -> {
                saveNicknameToFirestore(activity, chatId, targetUid, "", isSelf, friendName, onUpdated);
            });
        }

        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private static String displayNameFor(String targetLabel, String friendName) {
        if (targetLabel.equals("bản thân")) return "bạn";
        return friendName != null ? friendName : targetLabel;
    }

    private static void saveNicknameToFirestore(Activity activity, String chatId, String targetUid, String newNick, boolean isSelf, String friendName, Runnable onUpdated) {
        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null) return;

        Map<String, Object> update = new HashMap<>();
        if (newNick.isEmpty()) {
            update.put("nicknames." + targetUid, FieldValue.delete());
            if (!isSelf) update.put("customNickname", FieldValue.delete());
        } else {
            update.put("nicknames." + targetUid, newNick);
            if (!isSelf) update.put("customNickname", newNick);
        }

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS).document(chatId)
                .update(update)
                .addOnSuccessListener(aVoid -> {
                    String displayName = isSelf ? "chính bạn" : (friendName != null ? friendName : "bạn bè");
                    String sysText;
                    if (newNick.isEmpty()) {
                        sysText = isSelf ? "Bạn đã gỡ biệt danh của chính mình" : "Bạn đã gỡ biệt danh của " + displayName;
                    } else {
                        sysText = isSelf ? "Bạn đã đặt biệt danh cho chính mình là " + newNick : "Bạn đã đặt biệt danh cho " + displayName + " là " + newNick;
                    }

                    Map<String, Object> sysMsg = new HashMap<>();
                    sysMsg.put(Constants.FIELD_MSG_SENDER_ID, "SYSTEM");
                    sysMsg.put(Constants.FIELD_MSG_TEXT, sysText);
                    sysMsg.put(Constants.FIELD_MSG_TYPE, "system_nickname");
                    sysMsg.put(Constants.FIELD_MSG_CREATED_AT, FieldValue.serverTimestamp());

                    FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS)
                            .document(chatId)
                            .collection(Constants.COLLECTION_MESSAGES)
                            .add(sysMsg);

                    // Update chat doc
                    Map<String, Object> chatMsgUpdate = new HashMap<>();
                    chatMsgUpdate.put(Constants.FIELD_CHAT_LAST_MESSAGE, sysText);
                    chatMsgUpdate.put(Constants.FIELD_CHAT_LAST_SENDER_ID, "SYSTEM");
                    chatMsgUpdate.put(Constants.FIELD_CHAT_LAST_TIMESTAMP, FieldValue.serverTimestamp());

                    FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS)
                            .document(chatId)
                            .update(chatMsgUpdate)
                            .addOnSuccessListener(a2 -> {
                                Toast.makeText(activity, "Đã cập nhật biệt danh!", Toast.LENGTH_SHORT).show();
                                if (onUpdated != null) onUpdated.run();
                            });
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(activity, "Lỗi cập nhật: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}
