package com.locketapp.locket_app.features.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.Message;
import com.locketapp.locket_app.databinding.ItemMessageBinding;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MessageViewHolder> {
    private android.media.MediaPlayer audioPlayer;
    private String playingId;
    public void release() { if(audioPlayer != null) { audioPlayer.release(); audioPlayer = null; } playingId = null; }
    private List<Message> messages = new ArrayList<>();
    private final String myUid;
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
    private final SimpleDateFormat fullDateTimeFormat = new SimpleDateFormat("EEE, dd/MM, HH:mm", new Locale("vi"));
    private final OnMessageLongClickListener longClickListener;
    private OnSystemMessageClickListener systemClickListener;

    public interface OnMessageLongClickListener {
        void onLongClick(Message message, View view);
    }

    public interface OnSystemMessageClickListener {
        void onSystemMessageClick(Message message);
    }

    public MessageAdapter(OnMessageLongClickListener listener) {
        this.myUid = FirebaseAuth.getInstance().getUid();
        this.longClickListener = listener;
    }

    public void setOnSystemMessageClickListener(OnSystemMessageClickListener listener) {
        this.systemClickListener = listener;
    }

    public void setMessages(List<Message> messages) {
        this.messages = messages;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemMessageBinding binding = ItemMessageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new MessageViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {
        Message message = messages.get(position);
        // Lưu ý: List tin nhắn trong RecyclerView đảo ngược (pos 0 là mới nhất)
        // Tin nhắn trước đó theo thời gian nằm ở position + 1
        Message prevMessage = (position + 1 < messages.size()) ? messages.get(position + 1) : null;
        holder.bind(message, prevMessage);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    class MessageViewHolder extends RecyclerView.ViewHolder {
        private final ItemMessageBinding binding;

        public MessageViewHolder(ItemMessageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Message message, Message prevMessage) {
            boolean isMe = myUid != null && myUid.equals(message.getSenderId());
            binding.bubbleContainer.setOnClickListener(null);
            binding.tvSeenText.setVisibility(View.GONE);
            binding.ivSeenAvatar.setVisibility(View.GONE);
            boolean isSystem = "SYSTEM".equals(message.getSenderId());

            if (isSystem) {
                binding.tvSystemMessage.setVisibility(View.VISIBLE);
                binding.tvSystemMessage.setText(message.getText());
                binding.messageBubbleLayout.setVisibility(View.GONE);
                binding.tvDateSeparator.setVisibility(View.GONE);

                binding.tvSystemMessage.setOnClickListener(v -> {
                    if (systemClickListener != null) {
                        systemClickListener.onSystemMessageClick(message);
                    }
                });
            } else {
                binding.tvSystemMessage.setVisibility(View.GONE);
                binding.messageBubbleLayout.setVisibility(View.VISIBLE);
                binding.tvMessageText.setText(message.getText());
                if("audio".equals(message.getType()) && message.getAudioUrl() != null) {
                    binding.tvMessageText.setText("▶  Tin nhắn thoại  " + String.format(Locale.ROOT,"%d:%02d",message.getDurationSec()/60,message.getDurationSec()%60));
                    binding.bubbleContainer.setOnClickListener(v -> {
                        if(message.getId().equals(playingId)) { release(); return; }
                        release(); playingId = message.getId(); audioPlayer = new android.media.MediaPlayer();
                        android.media.MediaPlayer player = audioPlayer;
                        try {
                            player.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build());
                            player.setDataSource(message.getAudioUrl());
                            player.setOnPreparedListener(p -> { if(audioPlayer == p) p.start(); });
                            player.setOnCompletionListener(p -> release());
                            player.setOnErrorListener((p,what,extra) -> { release(); android.widget.Toast.makeText(v.getContext(),"Không phát được bản ghi.",android.widget.Toast.LENGTH_SHORT).show(); return true; });
                            player.prepareAsync();
                        } catch(Exception error) { release(); android.widget.Toast.makeText(v.getContext(),"Không tải được bản ghi.",android.widget.Toast.LENGTH_SHORT).show(); }
                    });
                }
                if(isMe && getAdapterPosition() == 0) {
                    boolean seen = message.getSeenBy() != null && message.getSeenBy().stream().anyMatch(uid -> !uid.equals(myUid));
                    binding.tvSeenText.setText(message.getCreatedAt() == null ? "Đang gửi…" : seen ? "Đã xem" : "Đã gửi");
                    binding.tvSeenText.setVisibility(View.VISIBLE);
                }

                android.widget.RelativeLayout.LayoutParams params = (android.widget.RelativeLayout.LayoutParams) binding.bubbleContainer.getLayoutParams();
                if (isMe) {
                    binding.bubbleContainer.setBackgroundResource(R.drawable.bg_bubble_me);
                    params.removeRule(android.widget.RelativeLayout.ALIGN_PARENT_START);
                    params.addRule(android.widget.RelativeLayout.ALIGN_PARENT_END);
                } else {
                    binding.bubbleContainer.setBackgroundResource(R.drawable.bg_bubble_friend);
                    params.removeRule(android.widget.RelativeLayout.ALIGN_PARENT_END);
                    params.addRule(android.widget.RelativeLayout.ALIGN_PARENT_START);
                }
                binding.bubbleContainer.setLayoutParams(params);

                // Logic thời gian chuẩn Messenger:
                // 1. Khác ngày -> Hiện mốc ngày (ví dụ: T2, 25/09, 14:30 hoặc 25/09/2026)
                // 2. Cùng ngày nhưng cách nhau quá 15 phút -> Hiện mốc giờ (ví dụ: 15:42)
                // 3. Nhắn liên tục dưới 15 phút -> Âm ẩn mốc thời gian
                if (shouldShowTimeHeader(message, prevMessage)) {
                    binding.tvDateSeparator.setVisibility(View.VISIBLE);
                    binding.tvDateSeparator.setText(getFormattedTimeHeader(message, prevMessage));
                } else {
                    binding.tvDateSeparator.setVisibility(View.GONE);
                }
            }

            binding.getRoot().setOnLongClickListener(v -> {
                if (longClickListener != null) {
                    longClickListener.onLongClick(message, v);
                    return true;
                }
                return false;
            });
        }

        private boolean shouldShowTimeHeader(Message current, Message prev) {
            if (current == null || current.getCreatedAt() == null) return false;
            if (prev == null || prev.getCreatedAt() == null) return true;

            long currentMillis = current.getCreatedAt().toDate().getTime();
            long prevMillis = prev.getCreatedAt().toDate().getTime();
            long diffMillis = Math.abs(currentMillis - prevMillis);

            // Hiện thời gian nếu khác ngày hoặc cách nhau trên 15 phút (15 * 60 * 1000 ms)
            return !isSameDay(current, prev) || (diffMillis > 15 * 60 * 1000);
        }

        private String getFormattedTimeHeader(Message current, Message prev) {
            if (current.getCreatedAt() == null) return "";
            java.util.Date currentDate = current.getCreatedAt().toDate();

            if (prev == null || !isSameDay(current, prev)) {
                // Khác ngày -> Hiện ngày + giờ
                return fullDateTimeFormat.format(currentDate);
            } else {
                // Cùng ngày nhưng cách quá 15 phút -> Hiện giờ
                return timeFormat.format(currentDate);
            }
        }

        private boolean isSameDay(Message m1, Message m2) {
            if (m1 == null || m2 == null || m1.getCreatedAt() == null || m2.getCreatedAt() == null) return false;
            SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd", Locale.US);
            return fmt.format(m1.getCreatedAt().toDate()).equals(fmt.format(m2.getCreatedAt().toDate()));
        }
    }
}
