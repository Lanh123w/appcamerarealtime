package com.locketapp.locket_app.features.friends;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.UserModel;
import java.util.List;

public class FriendRequestsAdapter extends RecyclerView.Adapter<FriendRequestsAdapter.ViewHolder> {
    private List<UserModel> requests;
    private final boolean isSent;
    private boolean searchMode;
    private UserModel viewer;
    private final java.util.Set<String> busy = new java.util.HashSet<>();
    public void setSearchMode(boolean value) { searchMode = value; notifyDataSetChanged(); }
    public void setViewer(UserModel value) { viewer = value; notifyDataSetChanged(); }
    public void setBusy(String uid, boolean value) { if (value) busy.add(uid); else busy.remove(uid); notifyDataSetChanged(); }
    private final OnRequestActionListener listener;

    public interface OnRequestActionListener {
        void onAccept(UserModel user);
        void onReject(UserModel user);
        void onCancelSent(UserModel user);
    }

    public FriendRequestsAdapter(List<UserModel> requests, boolean isSent, OnRequestActionListener listener) {
        this.requests = requests;
        this.isSent = isSent;
        this.listener = listener;
    }

    public void updateList(List<UserModel> newRequests) {
        this.requests = newRequests;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_friend_request, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        UserModel user = requests.get(position);
        holder.tvName.setText(user.getDisplayName() != null ? user.getDisplayName() : "Người dùng");

        if (user.getAvatarUrl() != null && !user.getAvatarUrl().isEmpty()) {
            Glide.with(holder.itemView.getContext()).load(user.getAvatarUrl()).into(holder.ivAvatar);
        } else {
            holder.ivAvatar.setImageResource(R.drawable.default_avatar);
        }

        com.locketapp.locket_app.core.services.RelationshipPolicy.State state = isSent
            ? com.locketapp.locket_app.core.services.RelationshipPolicy.State.SENT
            : com.locketapp.locket_app.core.services.RelationshipPolicy.State.RECEIVED;
        if (searchMode) {
            state = com.locketapp.locket_app.core.services.RelationshipPolicy.resolve(viewer == null ? null : viewer.getUid(), user.getUid(),
                viewer == null ? null : viewer.getFriends(), user.getFriends(), viewer == null ? null : viewer.getFriendRequestsSent(), user.getFriendRequestsSent(),
                viewer == null ? null : viewer.getBlockedUsers(), user.getBlockedUsers());

        }
        holder.btnAccept.setVisibility(View.VISIBLE); holder.btnReject.setVisibility(View.GONE);
        holder.btnAccept.setEnabled(!busy.contains(user.getUid())); holder.btnReject.setEnabled(!busy.contains(user.getUid()));
        switch (state) {
            case SENT:
                holder.tvSubtitle.setText("Đã gửi lời mời kết bạn"); holder.btnAccept.setVisibility(View.GONE);
                holder.btnReject.setVisibility(View.VISIBLE); holder.btnReject.setText("Hủy lời mời");
                holder.btnReject.setOnClickListener(v -> listener.onCancelSent(user)); break;
            case RECEIVED:
                holder.tvSubtitle.setText("Đã gửi lời mời kết bạn cho bạn"); holder.btnAccept.setText("Chấp nhận");
                holder.btnReject.setVisibility(View.VISIBLE); holder.btnReject.setText("Xóa");
                holder.btnAccept.setOnClickListener(v -> listener.onAccept(user)); holder.btnReject.setOnClickListener(v -> listener.onReject(user)); break;
            case FRIENDS:
                holder.tvSubtitle.setText("Bạn bè"); holder.btnAccept.setText("Bạn bè"); holder.btnAccept.setEnabled(false); break;
            case NONE:
                holder.tvSubtitle.setText("Chưa kết bạn"); holder.btnAccept.setText("Thêm bạn bè");
                holder.btnAccept.setOnClickListener(v -> listener.onAccept(user)); break;
            default:
                holder.tvSubtitle.setText("Không khả dụng"); holder.btnAccept.setVisibility(View.GONE);
        }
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

    @Override
    public int getItemCount() { return requests != null ? requests.size() : 0; }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvName, tvSubtitle;
        Button btnAccept, btnReject;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvName = itemView.findViewById(R.id.tvName);
            tvSubtitle = itemView.findViewById(R.id.tvSubtitle);
            btnAccept = itemView.findViewById(R.id.btnAccept);
            btnReject = itemView.findViewById(R.id.btnReject);
        }
    }
}
