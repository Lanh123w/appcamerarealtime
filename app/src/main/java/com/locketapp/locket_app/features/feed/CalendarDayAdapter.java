package com.locketapp.locket_app.features.feed;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.FeedPost;
import java.util.List;

public class CalendarDayAdapter extends RecyclerView.Adapter<CalendarDayAdapter.ViewHolder> {
    private final List<CalendarDayItem> days;
    private final OnDayClickListener listener;

    public interface OnDayClickListener {
        void onDayClick(FeedPost post);
    }

    public CalendarDayAdapter(List<CalendarDayItem> days, OnDayClickListener listener) {
        this.days = days;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_calendar_day, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        CalendarDayItem item = days.get(position);
        
        if (item.isOffset) {
            holder.vEmptyDot.setVisibility(View.INVISIBLE);
            holder.cardPhotoThumbnail.setVisibility(View.GONE);
            holder.cardTodayPlus.setVisibility(View.GONE);
            holder.itemView.setOnClickListener(null);
            return;
        }

        if (item.post != null) {
            holder.vEmptyDot.setVisibility(View.GONE);
            holder.cardTodayPlus.setVisibility(View.GONE);
            holder.cardPhotoThumbnail.setVisibility(View.VISIBLE);
            Glide.with(holder.itemView.getContext()).load(item.post.getImageUrl()).into(holder.ivDayPhoto);
            holder.itemView.setOnClickListener(v -> listener.onDayClick(item.post));
        } else if (item.isToday) {
            holder.vEmptyDot.setVisibility(View.GONE);
            holder.cardPhotoThumbnail.setVisibility(View.GONE);
            holder.cardTodayPlus.setVisibility(View.VISIBLE);
            holder.itemView.setOnClickListener(v -> listener.onDayClick(null));
        } else {
            holder.vEmptyDot.setVisibility(View.VISIBLE);
            holder.cardPhotoThumbnail.setVisibility(View.GONE);
            holder.cardTodayPlus.setVisibility(View.GONE);
            holder.itemView.setOnClickListener(null);
        }
    }

    @Override
    public int getItemCount() { return days.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        View vEmptyDot;
        View cardPhotoThumbnail;
        View cardTodayPlus;
        ImageView ivDayPhoto;

        ViewHolder(View itemView) {
            super(itemView);
            vEmptyDot = itemView.findViewById(R.id.vEmptyDot);
            cardPhotoThumbnail = itemView.findViewById(R.id.cardPhotoThumbnail);
            cardTodayPlus = itemView.findViewById(R.id.cardTodayPlus);
            ivDayPhoto = itemView.findViewById(R.id.ivDayPhoto);
        }
    }

    public static class CalendarDayItem {
        public String dateKey;
        public FeedPost post;
        public boolean isToday;
        public boolean isOffset;

        public CalendarDayItem(String dateKey, FeedPost post, boolean isToday, boolean isOffset) {
            this.dateKey = dateKey;
            this.post = post;
            this.isToday = isToday;
            this.isOffset = isOffset;
        }
    }
}
