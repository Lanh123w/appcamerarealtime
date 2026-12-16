package com.locketapp.locket_app.features.stories;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.imageview.ShapeableImageView;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.StoryModel;
import java.util.List;

public class HighlightAdapter extends RecyclerView.Adapter<HighlightAdapter.HighlightViewHolder> {
    private List<StoryModel> highlights;

    public HighlightAdapter(List<StoryModel> highlights) {
        this.highlights = highlights;
    }

    public void updateList(List<StoryModel> newList) {
        this.highlights = newList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HighlightViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_highlight_profile, parent, false);
        return new HighlightViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull HighlightViewHolder holder, int position) {
        StoryModel item = highlights.get(position);
        holder.title.setText(item.getCaption() != null && !item.getCaption().isEmpty() ? item.getCaption() : "Nổi bật");
        Glide.with(holder.itemView.getContext()).load(item.getImageUrl()).into(holder.thumb);

        holder.itemView.setOnClickListener(v -> {
            android.content.Intent intent = new android.content.Intent(holder.itemView.getContext(), StoryViewerActivity.class);
            intent.putExtra("imageUrl", item.getImageUrl());
            intent.putExtra("userId", item.getUserId());
            intent.putExtra("userName", "Tin nổi bật");
            holder.itemView.getContext().startActivity(intent);
        });
    }

    @Override
    public int getItemCount() { return highlights.size(); }

    static class HighlightViewHolder extends RecyclerView.ViewHolder {
        ShapeableImageView thumb;
        TextView title;
        HighlightViewHolder(View v) {
            super(v);
            thumb = v.findViewById(R.id.ivHighlightThumb);
            title = v.findViewById(R.id.tvHighlightTitle);
        }
    }
}
