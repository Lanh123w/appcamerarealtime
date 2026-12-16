package com.locketapp.locket_app.features.feed;

import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.FeedPost;
import java.util.ArrayList;
import java.util.List;

public class MemoryThumbnailAdapter extends RecyclerView.Adapter<MemoryThumbnailAdapter.ViewHolder> {
    private List<FeedPost> posts = new ArrayList<>();
    private int selectedPosition = 0;
    private final OnThumbnailClickListener listener;

    public interface OnThumbnailClickListener {
        void onThumbnailClick(FeedPost post, int position);
    }

    public MemoryThumbnailAdapter(OnThumbnailClickListener listener) {
        this.listener = listener;
    }

    public void setPosts(List<FeedPost> posts) {
        this.posts = posts != null ? posts : new ArrayList<>();
        notifyDataSetChanged();
    }

    public void setSelectedPosition(int position) {
        if (position >= 0 && position < posts.size()) {
            int old = selectedPosition;
            selectedPosition = position;
            notifyItemChanged(old);
            notifyItemChanged(selectedPosition);
        }
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_memory_bottom_thumb, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FeedPost post = posts.get(position);
        String url = post.isVideo() ? post.getVideoUrl() : post.getImageUrl();
        
        if (url != null && !url.isEmpty()) {
            Glide.with(holder.itemView.getContext()).load(url).into(holder.ivThumb);
        }

        if (position == selectedPosition) {
            holder.cardThumb.setStrokeWidth(4);
            holder.cardThumb.setStrokeColor(Color.WHITE);
        } else {
            holder.cardThumb.setStrokeWidth(0);
            holder.cardThumb.setStrokeColor(Color.TRANSPARENT);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onThumbnailClick(post, position);
            }
        });
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        MaterialCardView cardThumb;
        ImageView ivThumb;

        ViewHolder(View v) {
            super(v);
            cardThumb = v.findViewById(R.id.cardThumb);
            ivThumb = v.findViewById(R.id.ivThumb);
        }
    }
}
