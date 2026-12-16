package com.locketapp.locket_app.features.feed;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.FeedPost;
import com.locketapp.locket_app.databinding.ItemFeedBinding;
import java.util.ArrayList;
import java.util.List;

public class FeedAdapter extends RecyclerView.Adapter<FeedAdapter.ViewHolder> {
    private final Context context;
    private List<FeedPost> posts = new ArrayList<>();
    private final String myUid = FirebaseAuth.getInstance().getUid();

    public FeedAdapter(Context context) {
        this.context = context;
    }

    public void setPosts(List<FeedPost> posts) {
        this.posts = posts;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemFeedBinding binding = ItemFeedBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(posts.get(position));
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemFeedBinding binding;

        public ViewHolder(ItemFeedBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(FeedPost post) {
            binding.tvUserName.setText(post.getUserDisplayName() != null ? post.getUserDisplayName() : "Người dùng");
            binding.tvCaption.setText(post.getNote());
            
            if (post.getTimestamp() != null) {
                java.util.Date postDate = post.getTimestamp().toDate();
                long diffMillis = System.currentTimeMillis() - postDate.getTime();
                long diffHours = diffMillis / (3600 * 1000);
                long diffDays = diffMillis / (24 * 3600 * 1000);

                if (diffHours < 24) {
                    long diffMinutes = diffMillis / (60 * 1000);
                    if (diffMinutes < 1) binding.tvTimestamp.setText("Vừa xong");
                    else if (diffMinutes < 60) binding.tvTimestamp.setText(diffMinutes + " phút trước");
                    else binding.tvTimestamp.setText(diffHours + " giờ trước");
                } else if (diffDays < 7) {
                    java.text.SimpleDateFormat sdfDay = new java.text.SimpleDateFormat("EEEE", new java.util.Locale("vi"));
                    binding.tvTimestamp.setText(sdfDay.format(postDate) + " lúc " + new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(postDate));
                } else {
                    java.text.SimpleDateFormat sdfFull = new java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault());
                    binding.tvTimestamp.setText(sdfFull.format(postDate) + " lúc " + new java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(postDate));
                }
            } else {
                binding.tvTimestamp.setText("Gần đây");
            }
            
            String mediaUrl = post.isVideo() ? post.getVideoUrl() : post.getImageUrl();
            Glide.with(context).load(mediaUrl).into(binding.ivPostImage);

            // Load user avatar from Firestore
            if (post.getUserId() != null) {
                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(post.getUserId())
                        .get()
                        .addOnSuccessListener(documentSnapshot -> {
                            if (documentSnapshot.exists()) {
                                String avatar = documentSnapshot.getString(Constants.FIELD_USER_AVATAR_URL);
                                if (avatar != null && !avatar.isEmpty()) {
                                    Glide.with(context).load(avatar).into(binding.ivUserAvatar);
                                }
                            }
                        });
            }

            binding.btnQuickReply.setOnClickListener(v -> {
                android.content.Intent intent = new android.content.Intent(context, com.locketapp.locket_app.features.chat.ChatDetailActivity.class);
                intent.putExtra("friendId", post.getUserId());
                context.startActivity(intent);
            });

            setupEmojiActions(post);
        }

        private void setupEmojiActions(FeedPost post) {
            // Simplified: adding listener to first emoji for example
            ViewGroup container = binding.emojiContainer;
            for (int i = 0; i < container.getChildCount(); i++) {
                final int idx = i;
                container.getChildAt(i).setOnClickListener(v -> {
                    String emoji = ((android.widget.TextView)v).getText().toString();
                    addReaction(post.getId(), emoji);
                });
            }
        }

        private void addReaction(String postId, String emoji) {
            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_FEED)
                    .document(postId)
                    .update(Constants.FIELD_FEED_REACTIONS + "." + myUid, emoji)
                    .addOnSuccessListener(aVoid -> Toast.makeText(context, "Bạn đã thả " + emoji, Toast.LENGTH_SHORT).show());
        }
    }
}
