package com.locketapp.locket_app.features.stories;

import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.util.AppExecutors;
import com.locketapp.locket_app.data.model.UserModel;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MyStoryViewerActivity extends AppCompatActivity {
    private String storyImageUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_my_story_viewer);

        storyImageUrl = getIntent().getStringExtra("imageUrl");
        String userName = getIntent().getStringExtra("userName");
        String avatarUrl = getIntent().getStringExtra("avatarUrl");

        if (storyImageUrl != null && !storyImageUrl.isEmpty()) {
            new StoryMedia(this,(ImageView)findViewById(R.id.ivMyStoryImage)).show(storyImageUrl,getIntent().getBooleanExtra("isVideo",false));
        } else {
            Toast.makeText(this, "Không tìm thấy hình ảnh bài tin", Toast.LENGTH_SHORT).show();
        }

        if (userName != null) {
            ((TextView) findViewById(R.id.tvMyNameTime)).setText(userName + " • Tin của bạn");
        } else {
            ((TextView) findViewById(R.id.tvMyNameTime)).setText("Khoảnh khắc của bạn");
        }

        ShapeableImageView ivMyAvatar = findViewById(R.id.ivMyAvatar);
        if (avatarUrl != null && !avatarUrl.isEmpty()) {
            Glide.with(this).load(avatarUrl).into(ivMyAvatar);
        } else {
            ivMyAvatar.setImageResource(R.drawable.default_avatar);
        }

        // Top bar buttons
        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        findViewById(R.id.btnSaveStory).setOnClickListener(v -> saveImageToGallery(storyImageUrl));
        findViewById(R.id.btnDeleteStory).setOnClickListener(v -> deleteStory(storyImageUrl));

        // Bottom action buttons
        findViewById(R.id.btnActionSave).setOnClickListener(v -> saveImageToGallery(storyImageUrl));
        findViewById(R.id.btnActionShare).setOnClickListener(v -> shareStoryUrl(storyImageUrl));
        findViewById(R.id.btnActionHighlight).setOnClickListener(v -> addToHighlights(storyImageUrl));

        // Viewers count & list
        findViewById(R.id.btnViewers).setOnClickListener(v -> showViewersBottomSheet());
        loadRealViewersCount();

        setupGestureDetector();
        setupTouchEvents();
    }

    private android.view.GestureDetector gestureDetector;

    private void setupGestureDetector() {
        gestureDetector = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            private static final int SWIPE_THRESHOLD = 100;
            private static final int SWIPE_VELOCITY_THRESHOLD = 100;

            @Override
            public boolean onFling(android.view.MotionEvent e1, @NonNull android.view.MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffY = e2.getY() - e1.getY();
                if (Math.abs(diffY) > SWIPE_THRESHOLD && Math.abs(velocityY) > SWIPE_VELOCITY_THRESHOLD) {
                    if (diffY > 0) { // Vuốt xuống
                        finish();
                        return true;
                    }
                }
                return false;
            }

            @Override
            public boolean onSingleTapConfirmed(android.view.MotionEvent e) {
                float width = getResources().getDisplayMetrics().widthPixels;
                if (e.getX() > width * 0.7f) {
                    // Chạm phải -> Sang tin tiếp (hiện tại chưa có mảng tin, tạm thời finish nếu hết)
                    Toast.makeText(MyStoryViewerActivity.this, "Hết tin", Toast.LENGTH_SHORT).show();
                    finish();
                } else if (e.getX() < width * 0.3f) {
                    // Chạm trái -> Lùi lại tin trước
                    Toast.makeText(MyStoryViewerActivity.this, "Tin đầu tiên", Toast.LENGTH_SHORT).show();
                }
                return true;
            }
        });
    }

    private void setupTouchEvents() {
        View root = findViewById(android.R.id.content);
        if (root != null) {
            root.setOnTouchListener((v, event) -> {
                v.performClick();
                gestureDetector.onTouchEvent(event);
                return true;
            });
        }
    }

    private void loadRealViewersCount() {
        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null || storyImageUrl == null) return;

        FirebaseFirestore.getInstance().collection("stories")
                .whereEqualTo("userId", myUid)
                .whereEqualTo("imageUrl", storyImageUrl)
                .addSnapshotListener((query, error) -> {
                    if (query != null && !query.isEmpty()) {
                        DocumentSnapshot doc = query.getDocuments().get(0);
                        List<String> viewers = (List<String>) doc.get("viewers");
                        int count = viewers != null ? viewers.size() : 0;
                        ((TextView) findViewById(R.id.tvViewerCount)).setText(count + " người xem");
                    }
                });
    }

    private void saveImageToGallery(String url) {
        if(url == null || url.isEmpty()) return;
        boolean video=getIntent().getBooleanExtra("isVideo",false);
        Toast.makeText(this,"Đang lưu tin…",Toast.LENGTH_SHORT).show();
        AppExecutors.getInstance().diskIO().execute(() -> {
            Uri target=null;
            try {
                ContentValues values=new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME,"story_"+System.currentTimeMillis()+(video ? ".mp4" : ".jpg"));
                values.put(MediaStore.MediaColumns.MIME_TYPE,video ? "video/mp4" : "image/jpeg");
                if(android.os.Build.VERSION.SDK_INT >= 29) { values.put(MediaStore.MediaColumns.RELATIVE_PATH,video ? "Movies/CMRREALTIME" : "Pictures/CMRREALTIME"); values.put(MediaStore.MediaColumns.IS_PENDING,1); }
                target=getContentResolver().insert(video ? MediaStore.Video.Media.EXTERNAL_CONTENT_URI : MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
                if(target == null) throw new java.io.IOException("Cannot create media entry");
                okhttp3.OkHttpClient client=new okhttp3.OkHttpClient();
                try(okhttp3.Response response=client.newCall(new okhttp3.Request.Builder().url(url).build()).execute()) {
                    if(!response.isSuccessful() || response.body() == null) throw new java.io.IOException("Download failed");
                    try(InputStream input=response.body().byteStream(); OutputStream output=getContentResolver().openOutputStream(target)) {
                        if(output == null) throw new java.io.IOException("Cannot save file");
                        byte[] buffer=new byte[65536];int count;while((count=input.read(buffer))!=-1) output.write(buffer,0,count);
                    }
                }
                if(android.os.Build.VERSION.SDK_INT >= 29) { ContentValues ready=new ContentValues(); ready.put(MediaStore.MediaColumns.IS_PENDING,0);getContentResolver().update(target,ready,null,null); }
                runOnUiThread(() -> Toast.makeText(this,"Đã lưu vào thư viện.",Toast.LENGTH_SHORT).show());
            } catch(Exception error) {
                if(target != null) getContentResolver().delete(target,null,null);
                runOnUiThread(() -> Toast.makeText(this,"Không lưu được tin. Kiểm tra mạng và quyền lưu trữ.",Toast.LENGTH_LONG).show());
            }
        });
    }

    private void deleteStory(String url) {
        new AlertDialog.Builder(this)
                .setTitle("Xóa tin")
                .setMessage("Bạn có chắc chắn muốn xóa tin này không?")
                .setPositiveButton("Xóa", (d, w) -> {
                    String myUid = FirebaseAuth.getInstance().getUid();
                    if (myUid != null && url != null) {
                        FirebaseFirestore.getInstance().collection("stories")
                                .whereEqualTo("userId", myUid)
                                .whereEqualTo("imageUrl", url)
                                .get()
                                .addOnSuccessListener(query -> {
                                    for (DocumentSnapshot doc : query.getDocuments()) {
                                        doc.getReference().delete();
                                    }
                                    Toast.makeText(this, "Đã xóa tin thành công!", Toast.LENGTH_SHORT).show();
                                    finish();
                                });
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void shareStoryUrl(String url) {
        if (url == null || url.isEmpty()) return;
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, "Xem tin của tôi: " + url);
        startActivity(Intent.createChooser(intent, "Chia sẻ tin"));
    }

    private void addToHighlights(String url) {
        EditText input = new EditText(this);
        input.setHint("Nhập tên album nổi bật...");
        new AlertDialog.Builder(this)
                .setTitle("Thêm vào mục Nổi bật")
                .setView(input)
                .setPositiveButton("Thêm", (d, w) -> {
                    String title = input.getText().toString().trim();
                    if (title.isEmpty()) title = "Kỷ niệm";
                    String myUid = FirebaseAuth.getInstance().getUid();
                    if (myUid != null) {
                        Map<String, Object> highlight = new HashMap<>();
                        highlight.put("userId", myUid);
                        highlight.put("title", title);
                        highlight.put("coverUrl", url);
                        highlight.put("createdAt", com.google.firebase.firestore.FieldValue.serverTimestamp());

                        FirebaseFirestore.getInstance().collection("highlights").add(highlight)
                                .addOnSuccessListener(doc -> Toast.makeText(this, "Đã thêm vào mục Nổi bật! ✨", Toast.LENGTH_SHORT).show());
                    }
                })
                .setNegativeButton("Hủy", null)
                .show();
    }

    private void showViewersBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_story_viewers, null);

        RecyclerView rv = view.findViewById(R.id.rvViewers);
        rv.setLayoutManager(new LinearLayoutManager(this));
        
        TextView tvHeader = view.findViewById(R.id.tvViewerCountHeader);

        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid != null && storyImageUrl != null) {
            FirebaseFirestore.getInstance().collection("stories")
                    .whereEqualTo("userId", myUid)
                    .whereEqualTo("imageUrl", storyImageUrl)
                    .get()
                    .addOnSuccessListener(query -> {
                        if (!query.isEmpty()) {
                            DocumentSnapshot doc = query.getDocuments().get(0);
                            List<String> viewerUids = (List<String>) doc.get("viewers");
                            if (viewerUids != null && !viewerUids.isEmpty()) {
                                List<String> subList = viewerUids.size() > 10 ? viewerUids.subList(0, 10) : viewerUids;
                                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                                        .whereIn(com.google.firebase.firestore.FieldPath.documentId(), subList)
                                        .get()
                                        .addOnSuccessListener(q -> {
                                            List<UserModel> friendUsers = q.toObjects(UserModel.class);
                                            List<ViewerModel> viewers = new ArrayList<>();
                                            for (UserModel u : friendUsers) {
                                                viewers.add(new ViewerModel(
                                                        u.getDisplayName() != null ? u.getDisplayName() : "Bạn bè",
                                                        u.getAvatarUrl(),
                                                        "👀"
                                                ));
                                            }
                                            int totalViewers = viewers.size();
                                            ((TextView) findViewById(R.id.tvViewerCount)).setText(totalViewers + " người xem");
                                            tvHeader.setText(totalViewers + " người xem");
                                            ViewerAdapter adapter = new ViewerAdapter(viewers);
                                            rv.setAdapter(adapter);
                                        });
                            } else {
                                ((TextView) findViewById(R.id.tvViewerCount)).setText("0 người xem");
                                tvHeader.setText("0 người xem");
                                rv.setAdapter(new ViewerAdapter(new ArrayList<>()));
                            }
                        } else {
                            ((TextView) findViewById(R.id.tvViewerCount)).setText("0 người xem");
                            tvHeader.setText("0 người xem");
                            rv.setAdapter(new ViewerAdapter(new ArrayList<>()));
                        }
                    });
        }

        dialog.setContentView(view);
        dialog.show();
    }

    public static class ViewerModel {
        String name, avatarUrl, reaction;
        public ViewerModel(String name, String avatarUrl, String reaction) {
            this.name = name; this.avatarUrl = avatarUrl; this.reaction = reaction;
        }
    }

    public static class ViewerAdapter extends RecyclerView.Adapter<ViewerAdapter.ViewerViewHolder> {
        private List<ViewerModel> list;
        public ViewerAdapter(List<ViewerModel> list) { this.list = list; }

        @NonNull
        @Override
        public ViewerViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_story_viewer, parent, false);
            return new ViewerViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewerViewHolder holder, int position) {
            ViewerModel model = list.get(position);
            holder.name.setText(model.name);
            holder.reaction.setText(model.reaction);
            Glide.with(holder.itemView.getContext()).load(model.avatarUrl).into(holder.avatar);
        }

        @Override
        public int getItemCount() { return list.size(); }

        static class ViewerViewHolder extends RecyclerView.ViewHolder {
            ShapeableImageView avatar; TextView name, reaction;
            ViewerViewHolder(View v) {
                super(v);
                avatar = v.findViewById(R.id.ivViewerAvatar);
                name = v.findViewById(R.id.tvViewerName);
                reaction = v.findViewById(R.id.ivReactionIcon);
            }
        }
    }
}
