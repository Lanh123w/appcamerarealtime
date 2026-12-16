package com.locketapp.locket_app.features.feed;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.locketapp.locket_app.databinding.ItemFriendFilterPopoverBinding;
import java.util.ArrayList;
import java.util.List;

public class FriendFilterAdapter extends RecyclerView.Adapter<FriendFilterAdapter.ViewHolder> {
    public interface OnFilterSelectedListener {
        void onFilterSelected(FriendFilterItem item);
    }

    private List<FriendFilterItem> items = new ArrayList<>();
    private final OnFilterSelectedListener listener;

    public FriendFilterAdapter(OnFilterSelectedListener listener) {
        this.listener = listener;
    }

    public void setItems(List<FriendFilterItem> items) {
        this.items = items;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemFriendFilterPopoverBinding binding = ItemFriendFilterPopoverBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemFriendFilterPopoverBinding binding;

        ViewHolder(ItemFriendFilterPopoverBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(FriendFilterItem item) {
            binding.tvItemName.setText(item.getName());
            if (item.getAvatarUrl() != null && !item.getAvatarUrl().isEmpty()) {
                Glide.with(binding.getRoot().getContext())
                        .load(item.getAvatarUrl())
                        .into(binding.ivItemAvatar);
            } else {
                if (item.getType() == FriendFilterItem.TYPE_ALL) {
                    binding.ivItemAvatar.setImageResource(android.R.drawable.ic_menu_myplaces);
                } else {
                    binding.ivItemAvatar.setImageResource(android.R.drawable.ic_menu_report_image);
                }
            }

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null) {
                    listener.onFilterSelected(item);
                }
            });
        }
    }
}
