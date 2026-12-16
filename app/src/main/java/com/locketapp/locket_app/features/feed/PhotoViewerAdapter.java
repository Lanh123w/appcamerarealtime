package com.locketapp.locket_app.features.feed;

import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.target.CustomTarget;
import com.bumptech.glide.request.transition.Transition;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.FeedPost;
import com.locketapp.locket_app.databinding.ItemPhotoViewerPageBinding;

import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PhotoViewerAdapter extends RecyclerView.Adapter<PhotoViewerAdapter.ViewHolder> {
    private final Context context;
    private List<FeedPost> posts = new ArrayList<>();

    public PhotoViewerAdapter(Context context) {
        this.context = context;
    }

    public void setPosts(List<FeedPost> posts) {
        this.posts = posts != null ? posts : new ArrayList<>();
        notifyDataSetChanged();
    }

    public List<FeedPost> getPosts() {
        return posts;
    }

    public static String formatTimeAgo(Timestamp timestamp) {
        if (timestamp == null) return "Gần đây";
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
            return diffMinutes + " phút";
        } else if (diffHours < 24) {
            return diffHours + "g";
        } else if (diffDays < 7) {
            return diffDays + " ngày";
        } else {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            return sdf.format(timestamp.toDate());
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemPhotoViewerPageBinding binding = ItemPhotoViewerPageBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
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
        private final ItemPhotoViewerPageBinding binding;
        private ExoPlayer player;

        public ViewHolder(ItemPhotoViewerPageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(FeedPost post) {
            String userName = post.getUserDisplayName() != null ? post.getUserDisplayName() : "Locket User";
            String timeAgoStr = formatTimeAgo(post.getTimestamp());

            binding.tvDropdownName.setText("Mọi người ˅");
            binding.tvUserNameTime.setText(userName + " " + timeAgoStr);

            // Bấm vào viên thuốc lọc người xem góc trên
            binding.btnFilterDropdownPill.setOnClickListener(v -> {
                if (context instanceof PhotoViewerActivity) {
                    ((PhotoViewerActivity) context).showFilterPopover(v);
                }
            });

            String note = post.getNote();
            if (note != null && !note.trim().isEmpty()) {
                binding.cvCaptionPill.setVisibility(View.VISIBLE);
                binding.tvCaptionPill.setText(note);
            } else {
                binding.cvCaptionPill.setVisibility(View.GONE);
            }

            // Fetch user info (display name & avatar) real-time from Firestore
            if (post.getUserId() != null) {
                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                        .document(post.getUserId())
                        .get()
                        .addOnSuccessListener(doc -> {
                            if (doc.exists()) {
                                String name = doc.getString(Constants.FIELD_USER_DISPLAY_NAME);
                                if (name != null && !name.trim().isEmpty()) {
                                    binding.tvUserNameTime.setText(name + " " + timeAgoStr);
                                }
                                String avatarUrl = doc.getString(Constants.FIELD_USER_AVATAR_URL);
                                if (avatarUrl != null && !avatarUrl.isEmpty()) {
                                    Glide.with(context).load(avatarUrl).into(binding.ivUserAvatarSmall);
                                    if (binding.ivProfileAvatarViewer != null) {
                                        Glide.with(context).load(avatarUrl).into(binding.ivProfileAvatarViewer);
                                    }
                                }
                            }
                        });
            }

            // Quick Emoji & Text Reaction handlers
            binding.btnEmojiFire.setOnClickListener(v -> sendReaction(post, "🔥"));
            binding.btnEmojiHeart.setOnClickListener(v -> sendReaction(post, "💛"));
            if (binding.btnEmojiHands != null) {
                binding.btnEmojiHands.setOnClickListener(v -> sendReaction(post, "🙌"));
            }

            binding.etQuickReply.setOnEditorActionListener((v, actionId, event) -> {
                String text = binding.etQuickReply.getText().toString().trim();
                if (!text.isEmpty()) {
                    sendReaction(post, text);
                    binding.etQuickReply.setText("");
                    return true;
                }
                return false;
            });

            if (post.isVideo()) {
                binding.playerView.setVisibility(View.VISIBLE);
                binding.ivMain.setVisibility(View.GONE);
                setupPlayer(post.getVideoUrl());
            } else {
                binding.playerView.setVisibility(View.GONE);
                binding.ivMain.setVisibility(View.VISIBLE);
                Glide.with(context).load(post.getImageUrl()).into(binding.ivMain);
                releasePlayer();
            }

            FirebaseUser currUser = FirebaseAuth.getInstance().getCurrentUser();
            boolean isMyPost = currUser != null && currUser.getUid().equals(post.getUserId());

            // 1. Nút 1: Lưới 3xN (btnDockGrid)
            if (binding.btnDockGrid != null) {
                binding.btnDockGrid.setOnClickListener(v -> {
                    if (context instanceof PhotoViewerActivity) {
                        ((PhotoViewerActivity) context).show3xNGridDialog();
                    }
                });
            }

            // 2. Nút 2: Lưu ảnh/video về máy (btnDockSave)
            if (binding.btnDockSave != null) {
                binding.btnDockSave.setOnClickListener(v -> saveMediaToGallery(post));
            }

            // 3. Nút 3: Nút chụp tròn giữa -> Trở về Camera (btnDockCapture)
            if (binding.btnDockCapture != null) {
                binding.btnDockCapture.setOnClickListener(v -> {
                    if (context instanceof android.app.Activity) {
                        ((android.app.Activity) context).finish();
                    }
                });
            }

            // 4. Nút 4: Xóa khoảnh khắc (btnDockDelete)
            if (binding.btnDockDelete != null) {
                binding.btnDockDelete.setOnClickListener(v -> {
                    if (isMyPost) {
                        new AlertDialog.Builder(context)
                                .setTitle("Xóa khoảnh khắc")
                                .setMessage("Bạn có chắc chắn muốn xóa khoảnh khắc này khỏi CAMERA REAL TIME không?")
                                .setPositiveButton("Xóa", (dialog, which) -> {
                                    if (post.getId() != null) {
                                        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_FEED)
                                                .document(post.getId())
                                                .delete()
                                                .addOnSuccessListener(aVoid -> {
                                                    Toast.makeText(context, "Đã xóa khoảnh khắc thành công", Toast.LENGTH_SHORT).show();
                                                    if (context instanceof PhotoViewerActivity) {
                                                        ((PhotoViewerActivity) context).onPostDeleted(post);
                                                    }
                                                })
                                                .addOnFailureListener(e -> Toast.makeText(context, "Lỗi xóa bài: " + e.getMessage(), Toast.LENGTH_SHORT).show());
                                    }
                                })
                                .setNegativeButton("Hủy", null)
                                .show();
                    } else {
                        Toast.makeText(context, "Bạn chỉ có thể xóa khoảnh khắc do chính mình đăng", Toast.LENGTH_SHORT).show();
                    }
                });
            }

            // 5. Nút 5: Chia sẻ bài đăng (btnDockShare)
            if (binding.btnDockShare != null) {
                binding.btnDockShare.setOnClickListener(v -> {
                    String shareUrl = post.isVideo() ? post.getVideoUrl() : post.getImageUrl();
                    if (shareUrl != null && !shareUrl.isEmpty()) {
                        Intent sendIntent = new Intent();
                        sendIntent.setAction(Intent.ACTION_SEND);
                        sendIntent.putExtra(Intent.EXTRA_TEXT, "Xem khoảnh khắc CAMERA REAL TIME của mình nhé: " + shareUrl);
                        sendIntent.setType("text/plain");
                        context.startActivity(Intent.createChooser(sendIntent, "Chia sẻ khoảnh khắc"));
                    }
                });
            }
        }

        private void saveMediaToGallery(FeedPost post) {
            String imageUrl = post.getImageUrl();
            if (imageUrl != null && !imageUrl.isEmpty()) {
                Toast.makeText(context, "Đang tải khoảnh khắc xuống...", Toast.LENGTH_SHORT).show();
                Glide.with(context)
                        .asBitmap()
                        .load(imageUrl)
                        .into(new CustomTarget<Bitmap>() {
                            @Override
                            public void onResourceReady(@NonNull Bitmap resource, Transition<? super Bitmap> transition) {
                                try {
                                    ContentValues values = new ContentValues();
                                    values.put(MediaStore.Images.Media.DISPLAY_NAME, "LOCKET_" + System.currentTimeMillis() + ".jpg");
                                    values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                                    values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/CMRREALTIME");
                                    Uri uri = context.getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
                                    if (uri != null) {
                                        OutputStream out = context.getContentResolver().openOutputStream(uri);
                                        if (out != null) {
                                            resource.compress(Bitmap.CompressFormat.JPEG, 100, out);
                                            out.close();
                                            Toast.makeText(context, "Đã lưu ảnh vào Thư viện thành công! 📸", Toast.LENGTH_LONG).show();
                                        }
                                    }
                                } catch (Exception e) {
                                    Toast.makeText(context, "Lỗi lưu ảnh: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                }
                            }

                            @Override
                            public void onLoadCleared(android.graphics.drawable.Drawable placeholder) {}
                        });
            } else if (post.getVideoUrl() != null && !post.getVideoUrl().isEmpty()) {
                Toast.makeText(context, "Đang xử lý video...", Toast.LENGTH_SHORT).show();
                // Direct video link copy or share
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(post.getVideoUrl()));
                context.startActivity(intent);
            }
        }

        private void sendReaction(FeedPost post, String content) {
            FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
            if (currentUser == null || post.getUserId() == null || post.getId() == null) return;

            String myUid = currentUser.getUid();
            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_FEED)
                    .document(post.getId())
                    .update("reactions." + myUid, content);

            Toast.makeText(context, "Đã gửi " + content, Toast.LENGTH_SHORT).show();
        }

        private void setupPlayer(String url) {
            releasePlayer();
            player = new ExoPlayer.Builder(context).build();
            binding.playerView.setPlayer(player);
            MediaItem mediaItem = MediaItem.fromUri(url);
            player.setMediaItem(mediaItem);
            player.setRepeatMode(ExoPlayer.REPEAT_MODE_ALL);
            player.prepare();
            player.play();
        }

        private void releasePlayer() {
            if (player != null) {
                player.release();
                player = null;
            }
        }
    }
}
