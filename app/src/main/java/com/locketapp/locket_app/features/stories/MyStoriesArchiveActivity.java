package com.locketapp.locket_app.features.stories;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.StoryModel;
import java.util.ArrayList;
import java.util.List;

public class MyStoriesArchiveActivity extends AppCompatActivity {
    private RecyclerView rvArchive;
    private ArchiveAdapter adapter;
    private com.google.firebase.firestore.ListenerRegistration archiveListener;
    private final List<StoryModel> storyList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_stories_archive);

        findViewById(R.id.toolbarArchive).setOnClickListener(v -> finish());
        
        rvArchive = findViewById(R.id.rvArchiveStories);
        rvArchive.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ArchiveAdapter(storyList, this::confirmDeleteStory, this::showStory);
        rvArchive.setAdapter(adapter);

        loadMyStories();
    }

    private void loadMyStories() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        archiveListener = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_STORIES)
                .whereEqualTo(Constants.FIELD_STORY_USER_ID, uid)
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        storyList.clear();
                        for (QueryDocumentSnapshot doc : value) {
                            StoryModel model = doc.toObject(StoryModel.class);
                            model.setId(doc.getId());
                            storyList.add(model);
                        }
                        java.util.Collections.sort(storyList, (a, b) -> {
                            if (a.getCreatedAt() == null) return b.getCreatedAt() == null ? 0 : 1;
                            if (b.getCreatedAt() == null) return -1;
                            return b.getCreatedAt().compareTo(a.getCreatedAt());
                        });
                        adapter.notifyDataSetChanged();
                    }
                });
    }

    @Override protected void onDestroy() {
        if (archiveListener != null) archiveListener.remove();
        super.onDestroy();
    }

    private void confirmDeleteStory(String storyId) {
        new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Xóa tin khỏi kho lưu trữ?")
                .setMessage("Tin sẽ bị xóa khỏi tài khoản của bạn.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Xóa", (dialog, which) -> deleteStory(storyId)).show();
    }

    private void showStory(StoryModel story) {
        if (story.getImageUrl() == null || story.getImageUrl().isEmpty()) {
            Toast.makeText(this, "Không tìm thấy nội dung tin.", Toast.LENGTH_SHORT).show(); return;
        }
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        container.setBackgroundColor(android.graphics.Color.BLACK);
        ImageView image = new ImageView(this);
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        container.addView(image, new android.widget.FrameLayout.LayoutParams(-1, -1));
        androidx.appcompat.app.AlertDialog dialog = new androidx.appcompat.app.AlertDialog.Builder(this)
                .setView(container).setPositiveButton("Đóng", null).create();
        StoryMedia media = new StoryMedia(this, image);
        dialog.setOnDismissListener(unused -> media.release());
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setLayout(-1, (int) (getResources().getDisplayMetrics().heightPixels * 0.8f));
        media.show(story.getImageUrl(), "video".equals(story.getMediaType()));
    }

    private void deleteStory(String storyId) {
        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_STORIES)
                .document(storyId)
                .delete()
                .addOnSuccessListener(aVoid -> Toast.makeText(this, "Đã xóa tin vĩnh viễn", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi khi xóa tin", Toast.LENGTH_SHORT).show());
    }

    // Adapter nội bộ quản lý danh sách tin đã lưu
    private static class ArchiveAdapter extends RecyclerView.Adapter<ArchiveAdapter.ArchiveViewHolder> {
        private final List<StoryModel> list;
        private final OnDeleteListener deleteListener;
        private final java.util.function.Consumer<StoryModel> openListener;

        interface OnDeleteListener {
            void onDelete(String storyId);
        }

        public ArchiveAdapter(List<StoryModel> list, OnDeleteListener deleteListener, java.util.function.Consumer<StoryModel> openListener) {
            this.list = list;
            this.deleteListener = deleteListener;
            this.openListener = openListener;
        }

        @NonNull
        @Override
        public ArchiveViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_archive_story, parent, false);
            return new ArchiveViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ArchiveViewHolder holder, int position) {
            StoryModel story = list.get(position);
            holder.caption.setText(story.getCaption() != null && !story.getCaption().isEmpty() ? story.getCaption() : "Không có chú thích");
            Glide.with(holder.itemView.getContext()).load(story.getImageUrl()).into(holder.thumb);

            holder.itemView.setOnClickListener(v -> openListener.accept(story));
            holder.deleteBtn.setOnClickListener(v -> {
                if (story.getId() != null) {
                    deleteListener.onDelete(story.getId());
                }
            });
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class ArchiveViewHolder extends RecyclerView.ViewHolder {
            ImageView thumb;
            TextView caption;
            Button deleteBtn;
            ArchiveViewHolder(View v) {
                super(v);
                thumb = v.findViewById(R.id.ivArchiveThumb);
                caption = v.findViewById(R.id.tvArchiveCaption);
                deleteBtn = v.findViewById(R.id.btnDeleteArchive);
            }
        }
    }
}
