package com.locketapp.locket_app.features.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.locketapp.locket_app.data.model.FeedPost;
import com.locketapp.locket_app.databinding.ItemMemoryCellBinding;
import java.util.List;

public class MemoriesAdapter extends RecyclerView.Adapter<MemoriesAdapter.ViewHolder> {
    private final List<FeedPost> posts;
    private final OnMemoryClickListener listener;

    public interface OnMemoryClickListener {
        void onMemoryClick(FeedPost post);
    }

    public MemoriesAdapter(List<FeedPost> posts, OnMemoryClickListener listener) {
        this.posts = posts;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemMemoryCellBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FeedPost post = posts.get(position);
        if (post == null) {
            holder.binding.cardImage.setVisibility(View.GONE);
            holder.binding.vEmptyDot.setVisibility(View.VISIBLE);
        } else {
            holder.binding.cardImage.setVisibility(View.VISIBLE);
            holder.binding.vEmptyDot.setVisibility(View.GONE);
            Glide.with(holder.itemView.getContext()).load(post.getImageUrl()).into(holder.binding.ivMemoryImage);
            holder.itemView.setOnClickListener(v -> listener.onMemoryClick(post));
        }
    }

    @Override
    public int getItemCount() { return posts.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ItemMemoryCellBinding binding;
        ViewHolder(ItemMemoryCellBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
