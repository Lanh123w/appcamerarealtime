package com.locketapp.locket_app.features.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.ConversationModel;
import java.util.List;

public class ConversationAdapter extends RecyclerView.Adapter<ConversationAdapter.ViewHolder> {
    private List<ConversationModel> list;

    public ConversationAdapter(List<ConversationModel> list) {
        this.list = list;
    }

    public void updateList(List<ConversationModel> newList) {
        this.list = newList;
        notifyDataSetChanged();
    }

    public static String formatConversationTime(com.google.firebase.Timestamp timestamp) {
        if (timestamp == null) return "";
        java.util.Date postDate = timestamp.toDate();
        long now = System.currentTimeMillis();

        java.util.Calendar postCal = java.util.Calendar.getInstance();
        postCal.setTime(postDate);

        java.util.Calendar nowCal = java.util.Calendar.getInstance();
        nowCal.setTimeInMillis(now);

        // Cùng ngày -> Hiện giờ HH:mm (VD: 17:20)
        if (postCal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR) &&
            postCal.get(java.util.Calendar.DAY_OF_YEAR) == nowCal.get(java.util.Calendar.DAY_OF_YEAR)) {
            java.text.SimpleDateFormat sdfTime = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault());
            return sdfTime.format(postDate);
        }

        // Cùng năm -> Hiện ngày/tháng (VD: 01/10)
        if (postCal.get(java.util.Calendar.YEAR) == nowCal.get(java.util.Calendar.YEAR)) {
            java.text.SimpleDateFormat sdfDate = new java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault());
            return sdfDate.format(postDate);
        }

        // Khác năm -> Hiện ngày/tháng/năm (VD: 01/10/2025)
        java.text.SimpleDateFormat sdfFull = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault());
        return sdfFull.format(postDate);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_conversation, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ConversationModel item = list.get(position);
        holder.boundItem = item;
        holder.title.setText(item.getOtherUserName() == null ? "Đoạn chat" : item.getOtherUserName());
        com.bumptech.glide.Glide.with(holder.itemView).clear(holder.ivUserAvatar);
        holder.ivUserAvatar.setImageResource(R.drawable.default_avatar);
        
        // Lấy tên và avatar thật từ Firebase cho cuộc trò chuyện trực tiếp
        String currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().getUid();
        List<String> participants = item.getParticipants();
        if (participants != null && currentUid != null) {
            String otherUid = null;
            for (String p : participants) {
                if (!p.equals(currentUid)) {
                    otherUid = p;
                    break;
                }
            }
            if (otherUid != null) {
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection(com.locketapp.locket_app.core.Constants.COLLECTION_USERS)
                        .document(otherUid)
                        .get()
                        .addOnSuccessListener(doc -> {
                            if (holder.boundItem == item && doc.exists()) {
                                String name = doc.getString(com.locketapp.locket_app.core.Constants.FIELD_USER_DISPLAY_NAME);
                                String avatar = doc.getString(com.locketapp.locket_app.core.Constants.FIELD_USER_AVATAR_URL);

                                String customNick = item.getCustomNickname();
                                if (customNick != null && !customNick.trim().isEmpty()) {
                                    holder.title.setText(customNick);
                                } else if (name != null && !name.trim().isEmpty()) {
                                    holder.title.setText(name);
                                } else {
                                    holder.title.setText(item.getOtherUserName() != null ? item.getOtherUserName() : "Đoạn chat");
                                }

                                if (avatar != null && !avatar.isEmpty()) {
                                    com.bumptech.glide.Glide.with(holder.itemView.getContext()).load(avatar).into(holder.ivUserAvatar);
                                }
                            }
                        });

                // Tải thông tin Lửa Chuỗi (Streak) giữa 2 người
                String streakId = currentUid.compareTo(otherUid) < 0 ? currentUid + "_" + otherUid : otherUid + "_" + currentUid;
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection(com.locketapp.locket_app.core.Constants.COLLECTION_STREAKS)
                        .document(streakId)
                        .get()
                        .addOnSuccessListener(streakDoc -> {
                            if (holder.boundItem != item) return;
                            if (streakDoc.exists() && Boolean.TRUE.equals(streakDoc.getBoolean(com.locketapp.locket_app.core.Constants.FIELD_STREAK_IS_ACTIVE))) {
                                Long count = streakDoc.getLong(com.locketapp.locket_app.core.Constants.FIELD_STREAK_COUNT);
                                if (count != null && count > 0) {
                                    holder.tvStreakBadge.setVisibility(View.VISIBLE);
                                    holder.tvStreakBadge.setText("🔥 " + count);
                                } else {
                                    holder.tvStreakBadge.setVisibility(View.GONE);
                                }
                            } else {
                                holder.tvStreakBadge.setVisibility(View.GONE);
                            }
                        });
            } else {
                holder.title.setText(item.getOtherUserName() != null ? item.getOtherUserName() : "Đoạn chat");
                holder.tvStreakBadge.setVisibility(View.GONE);
            }
        } else {
            holder.title.setText(item.getOtherUserName() != null ? item.getOtherUserName() : "Đoạn chat");
            holder.tvStreakBadge.setVisibility(View.GONE);
        }

        String lastMsg = item.getLastMessage();
        if (lastMsg != null && !lastMsg.isEmpty()) {
            try {
                String decrypted = com.locketapp.locket_app.core.services.EncryptionService.getInstance().decrypt(lastMsg);
                holder.subtitle.setText(decrypted);
            } catch (Exception e) {
                holder.subtitle.setText(lastMsg);
            }
        } else {
            holder.subtitle.setText("Bắt đầu cuộc trò chuyện...");
        }

        // Định dạng thời gian thông minh chuẩn Messenger (Hôm nay: HH:mm, Khác ngày: dd/MM, Khác năm: dd/MM/yyyy)
        if (holder.tvTime != null) {
            holder.tvTime.setText(formatConversationTime(item.getLastTimestamp()));
        }

        // 1. Trạng thái Đánh dấu chưa đọc / đã đọc (Ảnh 1)
        boolean isUnread = currentUid != null && item.getUnreadBy() != null && item.getUnreadBy().contains(currentUid);
        if (isUnread) {
            holder.subtitle.setTextColor(android.graphics.Color.WHITE);
            holder.subtitle.setTypeface(null, android.graphics.Typeface.BOLD);
            if (holder.tvTime != null) holder.tvTime.setTextColor(android.graphics.Color.parseColor("#1877F2"));
            if (holder.vUnreadDot != null) holder.vUnreadDot.setVisibility(View.VISIBLE);

            // Nếu số tin chưa đọc > 1 -> Hiển thị "X tin nhắn mới" (Ảnh 1: 2 tin nhắn mới)
            int unreadCount = 0;
            if (currentUid != null && item.getUnreadCountMap() != null && item.getUnreadCountMap().containsKey(currentUid)) {
                Integer c = item.getUnreadCountMap().get(currentUid);
                if (c != null) unreadCount = c;
            }
            if (unreadCount > 1) {
                holder.subtitle.setText(unreadCount + " tin nhắn mới");
            }
        } else {
            holder.subtitle.setTextColor(android.graphics.Color.parseColor("#B0B3B8"));
            holder.subtitle.setTypeface(null, android.graphics.Typeface.NORMAL);
            if (holder.tvTime != null) holder.tvTime.setTextColor(android.graphics.Color.parseColor("#B0B3B8"));
            if (holder.vUnreadDot != null) holder.vUnreadDot.setVisibility(View.GONE);
        }

        // 2. Trạng thái Ghim
        boolean isPinned = currentUid != null && item.getPinnedBy() != null && item.getPinnedBy().contains(currentUid);
        if (holder.tvPinBadge != null) {
            holder.tvPinBadge.setVisibility(isPinned ? View.VISIBLE : View.GONE);
        }

        // 3. Trạng thái Tắt thông báo
        boolean isMuted = false;
        if (currentUid != null && item.getMutedUntilMap() != null && item.getMutedUntilMap().containsKey(currentUid)) {
            Long until = item.getMutedUntilMap().get(currentUid);
            if (until != null && until > System.currentTimeMillis()) {
                isMuted = true;
            }
        }
        if (holder.tvMuteBadge != null) {
            holder.tvMuteBadge.setVisibility(isMuted ? View.VISIBLE : View.GONE);
        }

        // Bấm chọn để mở chat
        holder.itemView.setOnClickListener(v -> {
            android.content.Intent intent = new android.content.Intent(holder.itemView.getContext(), ChatDetailActivity.class);
            if (item.getId() != null) intent.putExtra("chatId", item.getId());
            
            String friendId = "";
            if (participants != null && currentUid != null) {
                for (String p : participants) {
                    if (!p.equals(currentUid)) {
                        friendId = p;
                        break;
                    }
                }
            }
            intent.putExtra("friendId", friendId);
            intent.putExtra("friendName", holder.title.getText().toString());
            holder.itemView.getContext().startActivity(intent);
        });

        // Nhấn giữ vào mục chat -> Mở POPUP Xem trước tin nhắn & Menu Tùy chọn (Ảnh 2)
        final boolean finalIsUnread = isUnread;
        final boolean finalIsPinned = isPinned;
        final boolean finalIsMuted = isMuted;

        holder.itemView.setOnLongClickListener(v -> {
            if (item.getId() == null) return false;
            showConversationPreviewDialog(v.getContext(), item, holder.title.getText().toString(), finalIsUnread, finalIsPinned, finalIsMuted, currentUid);
            return true;
        });
    }

    private void showConversationPreviewDialog(android.content.Context context, ConversationModel item, String friendName, boolean isUnread, boolean isPinned, boolean isMuted, String currentUid) {
        android.app.Dialog dialog = new android.app.Dialog(context, android.R.style.Theme_Translucent_NoTitleBar_Fullscreen);
        View view = LayoutInflater.from(context).inflate(R.layout.dialog_conversation_preview, null);
        dialog.setContentView(view);

        RecyclerView rvPreviewMessages = view.findViewById(R.id.rvPreviewMessages);
        TextView tvOptRead = view.findViewById(R.id.tvOptRead);
        TextView tvOptPin = view.findViewById(R.id.tvOptPin);
        TextView tvOptMute = view.findViewById(R.id.tvOptMute);

        if (tvOptRead != null) tvOptRead.setText(isUnread ? "Đánh dấu là đã đọc" : "Đánh dấu là chưa đọc");
        if (tvOptPin != null) tvOptPin.setText(isPinned ? "Bỏ ghim" : "Ghim");
        if (tvOptMute != null) tvOptMute.setText(isMuted ? "Bật thông báo" : "Tắt thông báo");

        // Load recent messages for preview
        MessageAdapter previewAdapter = new MessageAdapter(null);
        LinearLayoutManager layoutManager = new LinearLayoutManager(context);
        layoutManager.setReverseLayout(true);
        layoutManager.setStackFromEnd(true);
        rvPreviewMessages.setLayoutManager(layoutManager);
        rvPreviewMessages.setAdapter(previewAdapter);

        com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection(com.locketapp.locket_app.core.Constants.COLLECTION_CHATS)
                .document(item.getId())
                .collection(com.locketapp.locket_app.core.Constants.COLLECTION_MESSAGES)
                .orderBy(com.locketapp.locket_app.core.Constants.FIELD_MSG_CREATED_AT, com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(10)
                .get()
                .addOnSuccessListener(query -> {
                    if (query != null) {
                        List<com.locketapp.locket_app.data.model.Message> list = new java.util.ArrayList<>();
                        for (com.google.firebase.firestore.DocumentSnapshot doc : query.getDocuments()) {
                            com.locketapp.locket_app.data.model.Message msg = doc.toObject(com.locketapp.locket_app.data.model.Message.class);
                            if (msg != null) {
                                msg.setId(doc.getId());
                                if (!"SYSTEM".equals(msg.getSenderId()) && !"audio".equals(msg.getType())) {
                                    msg.setText(com.locketapp.locket_app.core.services.EncryptionService.getInstance().decrypt(msg.getText()));
                                }
                                list.add(msg);
                            }
                        }
                        previewAdapter.setMessages(list);
                    }
                });

        // Click handlers for menu options
        View btnOptRead = view.findViewById(R.id.btnOptRead);
        if (btnOptRead != null) {
            btnOptRead.setOnClickListener(v -> {
                dialog.dismiss();
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection(com.locketapp.locket_app.core.Constants.COLLECTION_CHATS)
                        .document(item.getId())
                        .update("unreadBy", isUnread ? com.google.firebase.firestore.FieldValue.arrayRemove(currentUid) : com.google.firebase.firestore.FieldValue.arrayUnion(currentUid));
            });
        }

        View btnOptPin = view.findViewById(R.id.btnOptPin);
        if (btnOptPin != null) {
            btnOptPin.setOnClickListener(v -> {
                dialog.dismiss();
                com.google.firebase.firestore.FirebaseFirestore.getInstance()
                        .collection(com.locketapp.locket_app.core.Constants.COLLECTION_CHATS)
                        .document(item.getId())
                        .update("pinnedBy", isPinned ? com.google.firebase.firestore.FieldValue.arrayRemove(currentUid) : com.google.firebase.firestore.FieldValue.arrayUnion(currentUid));
            });
        }

        View btnOptMute = view.findViewById(R.id.btnOptMute);
        if (btnOptMute != null) {
            btnOptMute.setOnClickListener(v -> {
                dialog.dismiss();
                if (isMuted) {
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection(com.locketapp.locket_app.core.Constants.COLLECTION_CHATS)
                            .document(item.getId())
                            .update("mutedUntilMap." + currentUid, com.google.firebase.firestore.FieldValue.delete());
                } else {
                    showMuteOptionsDialog(context, item.getId(), currentUid);
                }
            });
        }

        View btnOptDelete = view.findViewById(R.id.btnOptDelete);
        if (btnOptDelete != null) {
            btnOptDelete.setOnClickListener(v -> {
                dialog.dismiss();
                deleteChatDialog(context, item.getId());
            });
        }

        dialog.setOnDismissListener(d -> previewAdapter.release());

        // Tap outside preview to dismiss
        view.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void showMuteOptionsDialog(android.content.Context context, String chatId, String currentUid) {
        String[] choices = {"Trong 1 giờ", "Trong 3 giờ", "Trong 5 giờ", "Trong 8 giờ", "Trong 24 giờ", "Cho đến khi tôi bật lại"};
        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle("Tắt thông báo")
                .setItems(choices, (dialog, which) -> {
                    long durationMillis = 0;
                    switch (which) {
                        case 0: durationMillis = 3600_000L; break;
                        case 1: durationMillis = 3 * 3600_000L; break;
                        case 2: durationMillis = 5 * 3600_000L; break;
                        case 3: durationMillis = 8 * 3600_000L; break;
                        case 4: durationMillis = 24 * 3600_000L; break;
                        case 5: durationMillis = Long.MAX_VALUE; break;
                    }
                    long mutedUntil = durationMillis == Long.MAX_VALUE ? Long.MAX_VALUE : System.currentTimeMillis() + durationMillis;
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection(com.locketapp.locket_app.core.Constants.COLLECTION_CHATS)
                            .document(chatId)
                            .update("mutedUntilMap." + currentUid, mutedUntil)
                            .addOnSuccessListener(aVoid -> {
                                android.widget.Toast.makeText(context, "Đã tắt thông báo", android.widget.Toast.LENGTH_SHORT).show();
                            });
                })
                .show();
    }

    private void deleteChatDialog(android.content.Context context, String chatId) {
        new androidx.appcompat.app.AlertDialog.Builder(context)
                .setTitle("Xóa đoạn chat")
                .setMessage("Bạn có chắc chắn muốn xóa đoạn chat này không?")
                .setPositiveButton("Xóa", (dialog, which) -> {
                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                            .collection(com.locketapp.locket_app.core.Constants.COLLECTION_CHATS)
                            .document(chatId)
                            .update("hiddenBy",com.google.firebase.firestore.FieldValue.arrayUnion(com.google.firebase.auth.FirebaseAuth.getInstance().getUid()),
                                "clearedAtMap." + com.google.firebase.auth.FirebaseAuth.getInstance().getUid(),com.google.firebase.firestore.FieldValue.serverTimestamp())
                            .addOnSuccessListener(aVoid -> {
                                android.widget.Toast.makeText(context, "Đã xóa đoạn chat thành công", android.widget.Toast.LENGTH_SHORT).show();
                            });
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    @Override
    public int getItemCount() { return list != null ? list.size() : 0; }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ConversationModel boundItem;
        TextView title, subtitle, tvStreakBadge, tvPinBadge, tvMuteBadge, tvTime;
        View vUnreadDot;
        android.widget.ImageView ivUserAvatar;

        ViewHolder(View v) {
            super(v);
            title = v.findViewById(R.id.tvUserName);
            subtitle = v.findViewById(R.id.tvLastMessage);
            tvStreakBadge = v.findViewById(R.id.tvStreakBadge);
            tvPinBadge = v.findViewById(R.id.tvPinBadge);
            tvMuteBadge = v.findViewById(R.id.tvMuteBadge);
            tvTime = v.findViewById(R.id.tvTime);
            vUnreadDot = v.findViewById(R.id.vUnreadDot);
            ivUserAvatar = v.findViewById(R.id.ivUserAvatar);
        }
    }
}
