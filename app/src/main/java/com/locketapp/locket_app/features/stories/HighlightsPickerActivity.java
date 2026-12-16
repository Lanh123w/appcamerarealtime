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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class HighlightsPickerActivity extends AppCompatActivity {
    private final List<StoryModel> storyList = new ArrayList<>();
    private PickerAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_stories_archive);

        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.toolbarArchive);
        if (toolbar != null) {
            toolbar.setTitle("Chọn tin để ghim nổi bật");
            toolbar.setNavigationOnClickListener(v -> finish());
        }

        RecyclerView rv = findViewById(R.id.rvArchiveStories);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PickerAdapter(storyList, this::pinHighlight);
        rv.setAdapter(adapter);

        loadArchiveStories();
    }

    private void loadArchiveStories() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_STORIES)
                .whereEqualTo(Constants.FIELD_STORY_USER_ID, uid)
                .get()
                .addOnSuccessListener(value -> {
                    storyList.clear();
                    for (QueryDocumentSnapshot doc : value) {
                        StoryModel model = doc.toObject(StoryModel.class);
                        model.setId(doc.getId());
                        storyList.add(model);
                    }
                    adapter.notifyDataSetChanged();
                });
    }

    private void pinHighlight(StoryModel story) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        Map<String, Object> highlightData = new HashMap<>();
        highlightData.put("userId", uid);
        highlightData.put("imageUrl", story.getImageUrl());
        highlightData.put("caption", story.getCaption());

        FirebaseFirestore.getInstance().collection("highlights")
                .add(highlightData)
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, "Đã ghim vào tin nổi bật!", Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi ghim tin", Toast.LENGTH_SHORT).show());
    }

    private static class PickerAdapter extends RecyclerView.Adapter<PickerAdapter.PickerViewHolder> {
        private final List<StoryModel> list;
        private final OnPinListener pinListener;

        interface OnPinListener {
            void onPin(StoryModel story);
        }

        public PickerAdapter(List<StoryModel> list, OnPinListener pinListener) {
            this.list = list;
            this.pinListener = pinListener;
        }

        @NonNull
        @Override
        public PickerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_highlights_picker, parent, false);
            return new PickerViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull PickerViewHolder holder, int position) {
            StoryModel story = list.get(position);
            holder.caption.setText(story.getCaption() != null && !story.getCaption().isEmpty() ? story.getCaption() : "Tin nổi bật");
            Glide.with(holder.itemView.getContext()).load(story.getImageUrl()).into(holder.thumb);

            holder.pinBtn.setOnClickListener(v -> pinListener.onPin(story));
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class PickerViewHolder extends RecyclerView.ViewHolder {
            ImageView thumb;
            TextView caption;
            Button pinBtn;
            PickerViewHolder(View v) {
                super(v);
                thumb = v.findViewById(R.id.ivPickThumb);
                caption = v.findViewById(R.id.tvPickCaption);
                pinBtn = v.findViewById(R.id.btnPinHighlight);
            }
        }
    }
}
