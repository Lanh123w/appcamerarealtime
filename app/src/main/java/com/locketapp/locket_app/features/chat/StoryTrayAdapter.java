package com.locketapp.locket_app.features.chat;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.data.model.StoryModel;
import com.locketapp.locket_app.features.profile.FriendProfileActivity;
import com.locketapp.locket_app.features.stories.MyStoryViewerActivity;
import com.locketapp.locket_app.features.stories.StoryViewerActivity;
import java.util.List;

public class StoryTrayAdapter extends RecyclerView.Adapter<StoryTrayAdapter.ViewHolder> {
    private List<StoryModel> stories;
    private final OnStoryActionListener actionListener;

    public interface OnStoryActionListener {
        void onCreateStoryClick();
        void onCreateNoteClick();
    }

    public StoryTrayAdapter(List<StoryModel> stories, OnStoryActionListener actionListener) {
        this.stories = stories;
        this.actionListener = actionListener;
    }

    private final java.util.Map<String,com.google.firebase.firestore.DocumentSnapshot> users=new java.util.HashMap<>();
    private final java.util.Map<String,com.google.firebase.firestore.DocumentSnapshot> notes=new java.util.HashMap<>();
    private final java.util.Map<String,com.google.firebase.firestore.ListenerRegistration> noteListeners=new java.util.HashMap<>();
    private final java.util.Map<String,com.google.firebase.firestore.ListenerRegistration> listeners=new java.util.HashMap<>();
    public void release() { for(com.google.firebase.firestore.ListenerRegistration r:listeners.values()) r.remove(); listeners.clear(); users.clear(); for(com.google.firebase.firestore.ListenerRegistration r:noteListeners.values()) r.remove(); noteListeners.clear(); notes.clear(); }
    public void updateList(List<StoryModel> newList) {
        java.util.Set<String> ids=new java.util.HashSet<>(); for(StoryModel story:newList) if(story.getUserId() != null) ids.add(story.getUserId());
        for(String id:new java.util.ArrayList<>(listeners.keySet())) if(!ids.contains(id)) { listeners.remove(id).remove(); users.remove(id); }
        for(String id:ids) if(!listeners.containsKey(id)) listeners.put(id,FirebaseFirestore.getInstance().collection("users").document(id).addSnapshotListener((doc,error) -> {
            if(doc != null) { users.put(id,doc); new android.os.Handler(android.os.Looper.getMainLooper()).post(this::notifyDataSetChanged); }
        }));
        for(String id:new java.util.ArrayList<>(noteListeners.keySet())) if(!ids.contains(id)) { noteListeners.remove(id).remove(); notes.remove(id); }
        for(String id:ids) if(!noteListeners.containsKey(id)) noteListeners.put(id,FirebaseFirestore.getInstance().collection("notes").document(id).addSnapshotListener((doc,error) -> {
            if(error != null || doc == null || !doc.exists()) notes.remove(id); else notes.put(id,doc);
            new android.os.Handler(android.os.Looper.getMainLooper()).post(this::notifyDataSetChanged);
        }));
        this.stories = newList;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_story_tray, parent, false);
        return new ViewHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        StoryModel story = stories.get(position);
        Context context = holder.itemView.getContext();
        String currentUid = FirebaseAuth.getInstance().getUid();
        boolean isMe = story.getUserId() != null && story.getUserId().equals(currentUid);

        if (isMe) {
            if (story.getImageUrl() != null && !story.getImageUrl().isEmpty()) {
                holder.name.setText("Tin của bạn");
                holder.viewStoryRing.setVisibility(View.VISIBLE);
                holder.flCreateBadge.setVisibility(View.GONE);
            } else {
                holder.name.setText("Tạo tin");
                holder.viewStoryRing.setVisibility(View.GONE);
                holder.flCreateBadge.setVisibility(View.VISIBLE);
            }
            holder.viewOnlineDot.setVisibility(View.GONE);
        } else {
            holder.name.setText("Bạn bè");
            holder.flCreateBadge.setVisibility(View.GONE);
            if (story.getImageUrl() != null && !story.getImageUrl().isEmpty()) {
                holder.viewStoryRing.setVisibility(View.VISIBLE);
            } else {
                holder.viewStoryRing.setVisibility(View.GONE);
            }
        }

        holder.avatar.setImageResource(R.drawable.default_avatar);
        holder.cardNoteBubbleTray.setVisibility(isMe ? View.VISIBLE : View.INVISIBLE);
        holder.tvNoteBubbleText.setText(isMe ? "Đang nghĩ về…" : "");
        holder.viewOnlineDot.setVisibility(View.GONE);
        com.google.firebase.firestore.DocumentSnapshot userDoc=users.get(story.getUserId());
        if(userDoc != null && userDoc.exists()) {
            String name=userDoc.getString("displayName"),avatar=userDoc.getString("avatarUrl");
            com.google.firebase.firestore.DocumentSnapshot noteDoc = notes.get(story.getUserId());
            String note = noteDoc == null ? null : noteDoc.getString("noteText");
            if(!isMe && name != null) holder.name.setText(name);
            if(avatar != null && !avatar.isEmpty()) Glide.with(context).load(avatar).placeholder(R.drawable.default_avatar).into(holder.avatar);
            boolean active=com.locketapp.locket_app.core.services.NoteService.isActive(note,noteDoc == null ? null : noteDoc.getTimestamp("noteExpiresAt"));
            holder.cardNoteBubbleTray.setVisibility(active || isMe ? View.VISIBLE : View.INVISIBLE);
            holder.tvNoteBubbleText.setText(active ? note : isMe ? "Đang nghĩ về…" : "");
            holder.tvNoteBubbleText.setTextColor(active ? Color.WHITE : Color.LTGRAY);
            holder.cardNoteBubbleTray.setCardBackgroundColor(Color.parseColor("#3A3B3C"));
            if(!isMe && Boolean.TRUE.equals(userDoc.getBoolean("isOnline"))) holder.viewOnlineDot.setVisibility(View.VISIBLE);
        }
        holder.flCreateBadge.setVisibility(isMe ? View.VISIBLE : View.GONE);
        holder.flCreateBadge.setOnClickListener(v -> { if(isMe && actionListener != null) actionListener.onCreateStoryClick(); });
        // Click on Note Bubble
        holder.cardNoteBubbleTray.setOnClickListener(v -> {
            if (isMe) {
                if(actionListener != null) actionListener.onCreateNoteClick();
            } else {
                String currentText = holder.tvNoteBubbleText.getText().toString();
                if (!currentText.isEmpty()) {
                    Intent intent = new Intent(context, com.locketapp.locket_app.features.stories.FriendNoteViewerActivity.class);
                    intent.putExtra("noteContent", currentText);
                    intent.putExtra("userName", holder.name.getText().toString());
                    intent.putExtra("userId", story.getUserId());
                    
                    FirebaseFirestore.getInstance().collection(com.locketapp.locket_app.core.Constants.COLLECTION_USERS)
                        .document(story.getUserId())
                        .get().addOnSuccessListener(doc -> {
                            if (doc.exists()) {
                                intent.putExtra("avatarUrl", doc.getString(com.locketapp.locket_app.core.Constants.FIELD_USER_AVATAR_URL));
                                context.startActivity(intent);
                            } else {
                                context.startActivity(intent);
                            }
                        });
                }
            }
        });

        // Click listener for avatar / story
        holder.itemView.setOnClickListener(v -> {
            if (isMe) {
                if (story.getImageUrl() != null && !story.getImageUrl().isEmpty()) {
                    Intent intent = new Intent(context, MyStoryViewerActivity.class);
                    intent.putExtra("imageUrl", story.getImageUrl());
                    intent.putExtra("isVideo", "video".equals(story.getMediaType()));
                    intent.putExtra("userName", "Bạn");
                    context.startActivity(intent);
                } else {
                    if(actionListener != null) actionListener.onCreateStoryClick();
                }
            } else {
                if (story.getImageUrl() != null && !story.getImageUrl().isEmpty()) {
                    Intent intent = new Intent(context, StoryViewerActivity.class);
                    intent.putExtra("imageUrl", story.getImageUrl());
                    intent.putExtra("isVideo", "video".equals(story.getMediaType()));
                    intent.putExtra("userId", story.getUserId());
                    intent.putExtra("userName", holder.name.getText().toString());
                    context.startActivity(intent);
                } else if (holder.tvNoteBubbleText.getText() != null && !holder.tvNoteBubbleText.getText().toString().isEmpty() && holder.cardNoteBubbleTray.getVisibility() == View.VISIBLE) {
                    Intent intent = new Intent(context, com.locketapp.locket_app.features.stories.FriendNoteViewerActivity.class);
                    intent.putExtra("noteContent", holder.tvNoteBubbleText.getText().toString());
                    intent.putExtra("userName", holder.name.getText().toString());
                    intent.putExtra("userId", story.getUserId());
                    
                    FirebaseFirestore.getInstance().collection(com.locketapp.locket_app.core.Constants.COLLECTION_USERS)
                        .document(story.getUserId())
                        .get().addOnSuccessListener(doc -> {
                            if (doc.exists()) {
                                intent.putExtra("avatarUrl", doc.getString(com.locketapp.locket_app.core.Constants.FIELD_USER_AVATAR_URL));
                                context.startActivity(intent);
                            } else {
                                context.startActivity(intent);
                            }
                        });
                } else {
                    Intent intent = new Intent(context, FriendProfileActivity.class);
                    intent.putExtra("friendId", story.getUserId());
                    context.startActivity(intent);
                }
            }
        });
    }

    @Override
    public int getItemCount() { return stories != null ? stories.size() : 0; }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView avatar; 
        TextView name, tvNoteBubbleText;
        View viewStoryRing;
        View flCreateBadge;
        View viewOnlineDot;
        com.google.android.material.card.MaterialCardView cardNoteBubbleTray;

        ViewHolder(View v) { 
            super(v); 
            avatar = v.findViewById(R.id.ivTrayAvatar); 
            name = v.findViewById(R.id.tvTrayName); 
            tvNoteBubbleText = v.findViewById(R.id.tvNoteBubbleText);
            viewStoryRing = v.findViewById(R.id.viewStoryRing);
            flCreateBadge = v.findViewById(R.id.flCreateBadge);
            viewOnlineDot = v.findViewById(R.id.viewOnlineDot);
            cardNoteBubbleTray = v.findViewById(R.id.cardNoteBubbleTray);
        }
    }
}
