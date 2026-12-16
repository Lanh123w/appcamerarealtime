package com.locketapp.locket_app.features.stories;

import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.CloudinaryService;
import com.locketapp.locket_app.core.services.StoryService;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.databinding.ActivityCreateStoryBinding;
import com.locketapp.locket_app.features.friends.FriendListAdapter;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import org.json.JSONException;
import org.json.JSONObject;

public class CreateStoryActivity extends AppCompatActivity {
    private ActivityCreateStoryBinding binding;
    private String imagePath;
    private boolean isVideo;
    private StoryMedia media;
    private final androidx.activity.result.ActivityResultLauncher<String[]> pickMedia=registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),this::loadPickedMedia);
    private String selectedUri;
    private void loadPickedMedia(android.net.Uri uri) {
        selectedUri=uri == null ? null : uri.toString();
        if(uri == null) { if(imagePath == null) finish(); return; }
        String mime=getContentResolver().getType(uri);
        if(mime == null || (!mime.startsWith("image/") && !mime.startsWith("video/"))) { Toast.makeText(this,"Chọn ảnh hoặc video.",Toast.LENGTH_SHORT).show(); return; }
        isVideo=mime.startsWith("video/");
        binding.loadingOverlay.setVisibility(View.VISIBLE);
        com.locketapp.locket_app.core.util.AppExecutors.getInstance().diskIO().execute(() -> {
            try(java.io.InputStream input=getContentResolver().openInputStream(uri)) {
                if(input == null) throw new IOException("Cannot read media");
                File file=File.createTempFile("story_",isVideo ? ".mp4" : ".jpg",getCacheDir());
                try(java.io.OutputStream output=new java.io.FileOutputStream(file)) { byte[] buffer=new byte[65536]; int count; while((count=input.read(buffer)) != -1) output.write(buffer,0,count); }
                runOnUiThread(() -> { if(isDestroyed()) return; imagePath=file.getAbsolutePath(); binding.loadingOverlay.setVisibility(View.GONE); showSelectedMedia(); });
            } catch(Exception error) { runOnUiThread(() -> { if(!isDestroyed()) { binding.loadingOverlay.setVisibility(View.GONE); Toast.makeText(this,"Không đọc được tệp. Vui lòng chọn lại.",Toast.LENGTH_LONG).show(); pickMedia.launch(new String[]{"image/*","video/*"}); } }); }
        });
    }
    private void showSelectedMedia() {
        media.show(android.net.Uri.fromFile(new File(imagePath)).toString(),isVideo);
        binding.btnAddText.setVisibility(isVideo ? View.GONE : View.VISIBLE);
    }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state); state.putString("mediaPath",imagePath); state.putBoolean("isVideo",isVideo); state.putString("selectedUri",selectedUri); }
    private ScaleGestureDetector scaleGestureDetector;
    private float scaleFactor = 1.0f;
    private float lastTouchX, lastTouchY;
    private float posX = 0f, posY = 0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCreateStoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        media=new StoryMedia(this,binding.ivStoryCanvas);
        imagePath=savedInstanceState == null ? getIntent().getStringExtra("imagePath") : savedInstanceState.getString("mediaPath");
        isVideo=savedInstanceState == null ? getIntent().getBooleanExtra("isVideo",false) : savedInstanceState.getBoolean("isVideo");
        if(imagePath != null) showSelectedMedia();
        else if(savedInstanceState != null && savedInstanceState.getString("selectedUri") != null) loadPickedMedia(android.net.Uri.parse(savedInstanceState.getString("selectedUri")));
        else if(savedInstanceState == null) pickMedia.launch(new String[]{"image/*","video/*"});

        setupGestures();
        setupActions();
    }

    private void setupGestures() {
        scaleGestureDetector = new ScaleGestureDetector(this, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(@NonNull ScaleGestureDetector detector) {
                scaleFactor *= detector.getScaleFactor();
                scaleFactor = Math.max(0.5f, Math.min(scaleFactor, 5.0f));
                binding.ivStoryCanvas.setScaleX(scaleFactor);
                binding.ivStoryCanvas.setScaleY(scaleFactor);
                return true;
            }
        });

        binding.storyRoot.setOnTouchListener((View v, MotionEvent event) -> {
            scaleGestureDetector.onTouchEvent(event);
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    lastTouchX = event.getX();
                    lastTouchY = event.getY();
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dx = event.getX() - lastTouchX;
                    float dy = event.getY() - lastTouchY;
                    posX += dx;
                    posY += dy;
                    binding.ivStoryCanvas.setTranslationX(posX);
                    binding.ivStoryCanvas.setTranslationY(posY);
                    lastTouchX = event.getX();
                    lastTouchY = event.getY();
                    break;
            }
            return true;
        });
    }

    private void setupActions() {
        binding.btnClose.setOnClickListener(v -> finish());
        binding.btnAddText.setOnClickListener(v -> showAddTextDialog());
        binding.btnTagFriend.setOnClickListener(v -> showTagFriendBottomSheet());
        binding.btnShareStory.setOnClickListener(v -> uploadAndShareStory());
    }

    private void showAddTextDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Nhập văn bản lên tin");
        final EditText input = new EditText(this);
        input.setHint("Nhập nội dung chữ...");
        input.setTextColor(Color.WHITE);
        builder.setView(input);

        builder.setPositiveButton("Thêm", (dialog, which) -> {
            String text = input.getText().toString().trim();
            if (!text.isEmpty()) {
                addDraggableTextSticker(text);
            }
        });
        builder.setNegativeButton("Hủy", null);
        builder.show();
    }

    private void addDraggableTextSticker(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(26f);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setShadowLayer(6f, 2f, 2f, Color.BLACK);
        tv.setPadding(24, 16, 24, 16);

        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.gravity = Gravity.CENTER;
        tv.setLayoutParams(params);

        final float[] dX = new float[1];
        final float[] dY = new float[1];
        tv.setOnTouchListener((View v, MotionEvent event) -> {
            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    dX[0] = v.getX() - event.getRawX();
                    dY[0] = v.getY() - event.getRawY();
                    return true;
                case MotionEvent.ACTION_MOVE:
                    v.animate()
                            .x(event.getRawX() + dX[0])
                            .y(event.getRawY() + dY[0])
                            .setDuration(0)
                            .start();
                    return true;
            }
            return false;
        });

        binding.flStickersContainer.addView(tv);
        Toast.makeText(this, "Đã thêm chữ. Kéo để di chuyển!", Toast.LENGTH_SHORT).show();
    }

    private void showTagFriendBottomSheet() {
        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_friend_filter_popover, null);

        RecyclerView rv = view.findViewById(R.id.rvFriendFilterList);
        rv.setLayoutManager(new LinearLayoutManager(this));

        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null) return;

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(myUid).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        List<String> friendUids = (List<String>) snapshot.get(Constants.FIELD_USER_FRIENDS);
                        if (friendUids != null && !friendUids.isEmpty()) {
                            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                                    .whereIn(com.google.firebase.firestore.FieldPath.documentId(), friendUids.size() > 10 ? friendUids.subList(0, 10) : friendUids)
                                    .get()
                                    .addOnSuccessListener(q -> {
                                        List<UserModel> friends = q.toObjects(UserModel.class);
                                        FriendListAdapter adapter = new FriendListAdapter(friends);
                                        rv.setAdapter(adapter);
                                    });
                        }
                    }
                });

        dialog.setContentView(view);
        dialog.show();
    }

    private void uploadAndShareStory() {
        if (imagePath == null) return;
        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null) return;

        binding.loadingOverlay.setVisibility(View.VISIBLE);
        binding.btnShareStory.setEnabled(false);

        File file = new File(imagePath);
        CloudinaryService.getInstance().uploadFile(file, "stories", isVideo, new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                runOnUiThread(() -> {
                    Toast.makeText(CreateStoryActivity.this, "Lỗi upload: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    binding.loadingOverlay.setVisibility(View.GONE);
                    binding.btnShareStory.setEnabled(true);
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String body = response.body() != null ? response.body().string() : "";
                if (response.isSuccessful()) {
                    try {
                        JSONObject json = new JSONObject(body);
                        String url = json.getString("secure_url");
                        runOnUiThread(() -> saveStoryToFirestore(url));
                    } catch (JSONException e) {
                        onFailure(call, new IOException("JSON error: " + e.getMessage()));
                    }
                } else {
                    onFailure(call, new IOException("Cloudinary error: " + body));
                }
            }
        });
    }

    private void saveStoryToFirestore(String imageUrl) {
        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null) return;

        StoryService.getInstance().uploadStory(myUid, imageUrl, "Tin mới", isVideo, new StoryService.OnStoryUploadedListener() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    Toast.makeText(CreateStoryActivity.this, "Đã chia sẻ lên tin thành công! ✨", Toast.LENGTH_SHORT).show();
                    finish();
                });
            }

            @Override
            public void onFailure(Exception e) {
                runOnUiThread(() -> {
                    Toast.makeText(CreateStoryActivity.this, "Lỗi lưu tin: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    binding.loadingOverlay.setVisibility(View.GONE);
                    binding.btnShareStory.append("");
                    binding.btnShareStory.setEnabled(true);
                });
            }
        });
    }
}
