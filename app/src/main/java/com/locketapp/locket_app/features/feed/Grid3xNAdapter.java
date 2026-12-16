package com.locketapp.locket_app.features.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.FeedPost;
import java.util.ArrayList;
import java.util.List;

public class Grid3xNAdapter extends RecyclerView.Adapter<Grid3xNAdapter.ViewHolder> {
    private List<FeedPost> posts = new ArrayList<>();
    private final OnPostClickListener listener;

    public interface OnPostClickListener {
        void onPostClick(FeedPost post, int position);
    }

    public Grid3xNAdapter(OnPostClickListener listener) {
        this.listener = listener;
    }

    public void setPosts(List<FeedPost> posts) {
        this.posts = posts != null ? posts : new ArrayList<>();
        notifyDataSetChanged();
    }

    public List<FeedPost> getPosts() {
        return posts;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_grid_3xn, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FeedPost post = posts.get(position);
        holder.bind(post, position);
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivGridThumb;
        private final ImageView ivVideoBadge;
        private final TextView tvGridTime;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivGridThumb = itemView.findViewById(R.id.ivGridThumb);
            ivVideoBadge = itemView.findViewById(R.id.ivVideoBadge);
            tvGridTime = itemView.findViewById(R.id.tvGridTime);
        }

        public void bind(FeedPost post, int position) {
            if (post.getImageUrl() != null && !post.getImageUrl().isEmpty()) {
                Glide.with(itemView.getContext())
                        .load(post.getImageUrl())
                        .into(ivGridThumb);
            } else if (post.getVideoUrl() != null && !post.getVideoUrl().isEmpty()) {
                Glide.with(itemView.getContext())
                        .load(post.getVideoUrl())
                        .into(ivGridThumb);
            }

            if (post.isVideo()) {
                ivVideoBadge.setVisibility(View.VISIBLE);
            } else {
                ivVideoBadge.setVisibility(View.GONE);
            }

            String timeStr = PhotoViewerAdapter.formatTimeAgo(post.getTimestamp());
            tvGridTime.setText(timeStr);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPostClick(post, position);
                }
            });
        }
    }
}
