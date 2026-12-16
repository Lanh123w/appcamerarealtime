package com.locketapp.locket_app.features.friends;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.UserModel;
import java.util.ArrayList;
import java.util.List;

public class FriendListAdapter extends RecyclerView.Adapter<FriendListAdapter.ViewHolder> implements Filterable {
    private List<UserModel> fullList;
    private List<UserModel> filteredList;

    public FriendListAdapter(List<UserModel> list) {
        this.fullList = list;
        this.filteredList = new ArrayList<>(list);
    }

    public void updateList(List<UserModel> newList) {
        this.fullList = newList;
        this.filteredList = new ArrayList<>(newList);
        notifyDataSetChanged();
    }

    @NonNull @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_friend_manage, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        UserModel user = filteredList.get(position);
        holder.tvName.setText(user.getDisplayName() != null ? user.getDisplayName() : "Người dùng");
        if (user.getAvatarUrl() != null && !user.getAvatarUrl().isEmpty()) {
            Glide.with(holder.itemView.getContext()).load(user.getAvatarUrl()).into(holder.ivAvatar);
        } else {
            holder.ivAvatar.setImageResource(R.drawable.default_avatar);
        }

        // Bấm vào avatar/item -> Mở trang cá nhân của bạn bè (FriendProfileActivity)
        View.OnClickListener openProfileListener = v -> {
            if (user.getUid() != null && !user.getUid().isEmpty()) {
                android.content.Intent intent = new android.content.Intent(holder.itemView.getContext(), com.locketapp.locket_app.features.profile.FriendProfileActivity.class);
                intent.putExtra("friendId", user.getUid());
                holder.itemView.getContext().startActivity(intent);
            }
        };

        holder.ivAvatar.setOnClickListener(openProfileListener);
        holder.itemView.setOnClickListener(openProfileListener);
    }

    @Override public int getItemCount() { return filteredList.size(); }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override protected FilterResults performFiltering(CharSequence constraint) {
                List<UserModel> filtered = new ArrayList<>();
                if (constraint == null || constraint.length() == 0) filtered.addAll(fullList);
                else {
                    String pattern = constraint.toString().toLowerCase().trim();
                    for (UserModel u : fullList) {
                        if (u.getDisplayName() != null && u.getDisplayName().toLowerCase().contains(pattern))
                            filtered.add(u);
                    }
                }
                FilterResults res = new FilterResults();
                res.values = filtered;
                return res;
            }
            @SuppressWarnings("unchecked")
            @Override protected void publishResults(CharSequence constraint, FilterResults results) {
                filteredList = (List<UserModel>) results.values;
                notifyDataSetChanged();
            }
        };
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar; TextView tvName;
        ViewHolder(View v) { super(v); ivAvatar = v.findViewById(R.id.ivFriendAvatar); tvName = v.findViewById(R.id.tvFriendName); }
    }
}
