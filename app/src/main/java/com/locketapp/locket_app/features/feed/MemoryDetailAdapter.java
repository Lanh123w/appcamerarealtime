package com.locketapp.locket_app.features.feed;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.media3.common.MediaItem;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.google.firebase.Timestamp;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.FeedPost;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MemoryDetailAdapter extends RecyclerView.Adapter<MemoryDetailAdapter.ViewHolder> {
    private final Context context;
    private List<FeedPost> posts = new ArrayList<>();

    public MemoryDetailAdapter(Context context) {
        this.context = context;
    }

    public void setPosts(List<FeedPost> posts) {
        this.posts = posts != null ? posts : new ArrayList<>();
        notifyDataSetChanged();
    }

    public List<FeedPost> getPosts() {
        return posts;
    }

    public static String formatHHmm(Timestamp timestamp) {
        if (timestamp == null) return "12:00";
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
        return sdf.format(timestamp.toDate());
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_memory_detail_page, parent, false);
        return new ViewHolder(view);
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
        private final ImageView ivMain;
        private final PlayerView playerView;
        private final MaterialCardView cvCaptionPill;
        private final TextView tvCaptionPill;
        private final TextView tvTimeBottom;
        private ExoPlayer player;

        public ViewHolder(View itemView) {
            super(itemView);
            ivMain = itemView.findViewById(R.id.ivMain);
            playerView = itemView.findViewById(R.id.playerView);
            cvCaptionPill = itemView.findViewById(R.id.cvCaptionPill);
            tvCaptionPill = itemView.findViewById(R.id.tvCaptionPill);
            tvTimeBottom = itemView.findViewById(R.id.tvTimeBottom);
        }

        public void bind(FeedPost post) {
            String timeStr = formatHHmm(post.getTimestamp());
            tvTimeBottom.setText(timeStr);

            String note = post.getNote();
            if (note != null && !note.trim().isEmpty()) {
                cvCaptionPill.setVisibility(View.VISIBLE);
                tvCaptionPill.setText(note);
            } else {
                cvCaptionPill.setVisibility(View.GONE);
            }

            if (post.isVideo()) {
                playerView.setVisibility(View.VISIBLE);
                ivMain.setVisibility(View.GONE);
                setupPlayer(post.getVideoUrl());
            } else {
                playerView.setVisibility(View.GONE);
                ivMain.setVisibility(View.VISIBLE);
                Glide.with(context).load(post.getImageUrl()).into(ivMain);
                releasePlayer();
            }
        }

        private void setupPlayer(String url) {
            releasePlayer();
            player = new ExoPlayer.Builder(context).build();
            playerView.setPlayer(player);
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
