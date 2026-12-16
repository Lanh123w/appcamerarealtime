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
    private final ArrayList<String> taggedUids = new ArrayList<>();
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
        binding.btnColorFilter.setVisibility(isVideo ? View.GONE : View.VISIBLE);
        binding.btnTagFriend.setVisibility(View.VISIBLE);
    }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state); state.putString("mediaPath",imagePath); state.putBoolean("isVideo",isVideo); state.putString("selectedUri",selectedUri); state.putStringArrayList("taggedUids", taggedUids); }
    private ScaleGestureDetector scaleGestureDetector;
    private float scaleFactor = 1.0f;
    private float lastTouchX, lastTouchY;
    private float posX = 0f, posY = 0f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCreateStoryBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null && savedInstanceState.getStringArrayList("taggedUids") != null)
            taggedUids.addAll(savedInstanceState.getStringArrayList("taggedUids"));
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
        binding.btnColorFilter.setOnClickListener(v -> showColorFilters());
        binding.btnShareStory.setOnClickListener(v -> uploadAndShareStory());
    }

    private void showColorFilters() {
        String[] options = {"Gốc", "Đen trắng", "Ấm áp", "Rực rỡ"};
        new AlertDialog.Builder(this).setTitle("Bộ lọc màu").setItems(options, (dialog, index) -> {
            android.graphics.ColorMatrix matrix = new android.graphics.ColorMatrix();
            if (index == 1) matrix.setSaturation(0f);
            if (index == 2) matrix.set(new float[]{1.1f,0,0,0,12, 0,1.02f,0,0,4, 0,0,0.88f,0,0, 0,0,0,1,0});
            if (index == 3) matrix.setSaturation(1.5f);
            binding.ivStoryCanvas.setColorFilter(new android.graphics.ColorMatrixColorFilter(matrix));
        }).show();
    }

    private void editSticker(TextView sticker) {
        String[] choices = {"Sửa chữ", "Xóa chữ"};
        new AlertDialog.Builder(this).setItems(choices, (dialog, which) -> {
            if (which == 1) { binding.flStickersContainer.removeView(sticker); return; }
            EditText input = new EditText(this);
            input.setText(sticker.getText());
            input.setSelection(input.length());
            new AlertDialog.Builder(this).setTitle("Sửa chữ").setView(input)
                    .setPositiveButton("Lưu", (d, w) -> {
                        String text = input.getText().toString().trim();
                        if (text.isEmpty()) binding.flStickersContainer.removeView(sticker);
                        else sticker.setText(text);
                    }).setNegativeButton("Hủy", null).show();
        }).show();
    }

    /** Render only the media and stickers, never the editing controls. */
    private android.graphics.Bitmap renderEditedImage() {
        View image = binding.ivStoryCanvas;
        int width = binding.storyRoot.getWidth(), height = binding.storyRoot.getHeight();
        if (width <= 0 || height <= 0 || binding.ivStoryCanvas.getDrawable() == null)
            throw new IllegalStateException("Ảnh chưa tải xong. Vui lòng thử lại.");
        float factor = Math.min(1f, 1080f / Math.max(width, height));
        android.graphics.Bitmap result = android.graphics.Bitmap.createBitmap(Math.max(1, Math.round(width * factor)), Math.max(1, Math.round(height * factor)), android.graphics.Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(result);
        canvas.scale(factor, factor);
        canvas.drawColor(Color.BLACK);
        canvas.save();
        canvas.translate(image.getLeft(), image.getTop());
        canvas.concat(image.getMatrix());
        image.draw(canvas);
        canvas.restore();
        canvas.save();
        canvas.translate(binding.flStickersContainer.getLeft(), binding.flStickersContainer.getTop());
        binding.flStickersContainer.draw(canvas);
        canvas.restore();
        return result;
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

        android.view.GestureDetector detector = new android.view.GestureDetector(this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override public boolean onDown(MotionEvent e) { return true; }
                    @Override public void onLongPress(MotionEvent e) { editSticker(tv); }
                });
        final float[] dX = new float[1];
        final float[] dY = new float[1];
        tv.setOnTouchListener((View v, MotionEvent event) -> {
            detector.onTouchEvent(event);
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
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;
        binding.btnTagFriend.setEnabled(false);
        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    List<String> ids = (List<String>) snapshot.get(Constants.FIELD_USER_FRIENDS);
                    if (ids == null || ids.isEmpty()) {
                        binding.btnTagFriend.setEnabled(true);
                        Toast.makeText(this, "Chưa có bạn bè để gắn thẻ.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    List<com.google.android.gms.tasks.Task<com.google.firebase.firestore.QuerySnapshot>> tasks = new ArrayList<>();
                    for (int start = 0; start < ids.size(); start += 30) {
                        List<String> page = new ArrayList<>(ids.subList(start, Math.min(start + 30, ids.size())));
                        tasks.add(FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                                .whereIn(com.google.firebase.firestore.FieldPath.documentId(), page).get());
                    }
                    com.google.android.gms.tasks.Tasks.whenAllSuccess(tasks).addOnSuccessListener(results -> {
                        binding.btnTagFriend.setEnabled(true);
                        if (isFinishing() || isDestroyed()) return;
                        List<UserModel> friends = new ArrayList<>();
                        for (Object result : results) for (com.google.firebase.firestore.DocumentSnapshot doc : ((com.google.firebase.firestore.QuerySnapshot) result).getDocuments()) {
                            UserModel friend = com.locketapp.locket_app.core.services.UserDirectory.from(doc);
                            if (friend != null) friends.add(friend);
                        }
                        friends.sort((a, b) -> String.valueOf(a.getDisplayName()).compareToIgnoreCase(String.valueOf(b.getDisplayName())));
                        String[] names = new String[friends.size()];
                        boolean[] checked = new boolean[friends.size()];
                        for (int i = 0; i < friends.size(); i++) {
                            names[i] = friends.get(i).getDisplayName() == null ? friends.get(i).getUid() : friends.get(i).getDisplayName();
                            checked[i] = taggedUids.contains(friends.get(i).getUid());
                        }
                        new AlertDialog.Builder(this).setTitle("Gắn thẻ bạn bè")
                                .setMultiChoiceItems(names, checked, (dialog, which, value) -> checked[which] = value)
                                .setNegativeButton("Hủy", null)
                                .setPositiveButton("Lưu", (dialog, which) -> {
                                    taggedUids.clear();
                                    for (int i = 0; i < friends.size(); i++) if (checked[i]) taggedUids.add(friends.get(i).getUid());
                                    Toast.makeText(this, "Đã chọn " + taggedUids.size() + " người.", Toast.LENGTH_SHORT).show();
                                }).show();
                    }).addOnFailureListener(error -> {
                        binding.btnTagFriend.setEnabled(true);
                        Toast.makeText(this, "Không tải được danh sách bạn bè.", Toast.LENGTH_SHORT).show();
                    });
                }).addOnFailureListener(error -> {
                    binding.btnTagFriend.setEnabled(true);
                    Toast.makeText(this, "Không tải được danh sách bạn bè.", Toast.LENGTH_SHORT).show();
                });
    }

    private void uploadAndShareStory() {
        if (imagePath == null) return;
        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid == null) return;

        binding.loadingOverlay.setVisibility(View.VISIBLE);
        binding.btnShareStory.setEnabled(false);

        if (isVideo) { uploadFile(new File(imagePath), false); return; }
        final android.graphics.Bitmap edited;
        try { edited = renderEditedImage(); }
        catch (RuntimeException error) {
            binding.loadingOverlay.setVisibility(View.GONE);
            binding.btnShareStory.setEnabled(true);
            Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
            return;
        }
        com.locketapp.locket_app.core.util.AppExecutors.getInstance().diskIO().execute(() -> {
            File output = null;
            try {
                output = File.createTempFile("edited_story_", ".jpg", getCacheDir());
                try (java.io.FileOutputStream stream = new java.io.FileOutputStream(output)) {
                    if (!edited.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, stream)) throw new IOException("Không thể lưu ảnh đã chỉnh sửa.");
                }
                uploadFile(output, true);
            } catch (IOException error) {
                if (output != null) output.delete();
                runOnUiThread(() -> {
                    binding.loadingOverlay.setVisibility(View.GONE); binding.btnShareStory.setEnabled(true);
                    Toast.makeText(this, "Không thể xử lý ảnh. Vui lòng thử lại.", Toast.LENGTH_LONG).show();
                });
            } finally { edited.recycle(); }
        });
    }

    private void uploadFile(File file, boolean deleteAfterUpload) {
        CloudinaryService.getInstance().uploadFile(file, "stories", isVideo, new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                if (deleteAfterUpload) file.delete();
                runOnUiThread(() -> {
                    Toast.makeText(CreateStoryActivity.this, "Lỗi upload: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    binding.loadingOverlay.setVisibility(View.GONE);
                    binding.btnShareStory.setEnabled(true);
                });
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                String body;
                boolean success = response.isSuccessful();
                try (Response closed = response) { body = response.body() != null ? response.body().string() : ""; }
                if (deleteAfterUpload) file.delete();
                if (success) {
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
