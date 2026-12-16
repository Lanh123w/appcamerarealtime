package com.locketapp.locket_app.features.profile;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.LocaleManager;
import com.locketapp.locket_app.core.ThemeManager;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.databinding.ActivityProfileBinding;
import com.locketapp.locket_app.features.stories.HighlightAdapter;
import com.locketapp.locket_app.ui.SplashActivity;
import com.locketapp.locket_app.core.services.CloudinaryService;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {
    private ActivityProfileBinding binding;
    private ProfileViewModel viewModel;
    private ProfileSettingsController settings;
    private String appliedTheme;
    private boolean profileImageUploading;
    private com.google.firebase.firestore.ListenerRegistration postsRegistration, highlightsRegistration, followersRegistration;
    private HighlightAdapter highlightAdapter;
    private com.locketapp.locket_app.features.feed.FeedAdapter myPostsAdapter;

    private final androidx.activity.result.ActivityResultLauncher<String> pickCoverLauncher =
        registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> { if (uri != null) uploadProfileImage(uri, false); });
    private final androidx.activity.result.ActivityResultLauncher<String> pickAvatarLauncher =
        registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> { if (uri != null) uploadProfileImage(uri, true); });

    private void uploadProfileImage(android.net.Uri uri, boolean avatar) {
        if (profileImageUploading) return;
        profileImageUploading = true;
        Toast.makeText(this, "Đang tải ảnh lên…", Toast.LENGTH_SHORT).show();
        ProfileImageUploader.upload(this, uri, avatar ? "avatars" : "covers").continueWithTask(upload -> {
            if (!upload.isSuccessful()) return com.google.android.gms.tasks.Tasks.forException(upload.getException());
            Map<String, Object> fields = new HashMap<>();
            fields.put(avatar ? Constants.FIELD_USER_AVATAR_URL : Constants.FIELD_USER_COVER_URL, upload.getResult());
            return viewModel.saveProfile(fields);
        }).addOnCompleteListener(this, saved -> {
            profileImageUploading = false;
            Toast.makeText(this, saved.isSuccessful() ? "Đã cập nhật ảnh." : "Không thể lưu ảnh. Vui lòng thử lại.", Toast.LENGTH_LONG).show();
        });
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        LocaleManager.applyLocale(this);
        super.onCreate(savedInstanceState);
        binding = ActivityProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        settings = new ProfileSettingsController(this, viewModel, savedInstanceState);
        getSupportFragmentManager().setFragmentResultListener("profile_theme", this, (key, result) -> applySelectedTheme(result.getString("theme")));

        setupHighlights();
        setupMyPostsFeed();
        setupActions();
        observeViewModel();
        String uid = FirebaseAuth.getInstance().getUid();
        if(uid != null) followersRegistration = FirebaseFirestore.getInstance().collection("users").whereArrayContains("following",uid).addSnapshotListener((users,error) -> {
            if(users != null) binding.tvFollowersCount.setText("• " + users.size() + " người theo dõi");
        });
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        settings.saveState(state);
    }

    private void setupMyPostsFeed() {
        myPostsAdapter = new com.locketapp.locket_app.features.feed.FeedAdapter(this);
        binding.rvMyPhotos.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));
        binding.rvMyPhotos.setAdapter(myPostsAdapter);

        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        postsRegistration = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_FEED)
                .whereEqualTo(Constants.FIELD_FEED_USER_ID, uid)
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        List<com.locketapp.locket_app.data.model.FeedPost> posts = new ArrayList<>();
                        for (com.google.firebase.firestore.DocumentSnapshot doc : value.getDocuments()) {
                            com.locketapp.locket_app.data.model.FeedPost post = doc.toObject(com.locketapp.locket_app.data.model.FeedPost.class);
                            if (post != null) {
                                post.setId(doc.getId());
                                posts.add(post);
                            }
                        }
                        myPostsAdapter.setPosts(posts);
                        binding.tvEmptyPhotos.setVisibility(posts.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                });
    }

    private void setupHighlights() {
        highlightAdapter = new HighlightAdapter(new ArrayList<>());
        binding.rvHighlights.setAdapter(highlightAdapter);
        loadHighlights();
    }

    private void loadHighlights() {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        highlightsRegistration = FirebaseFirestore.getInstance().collection("highlights")
                .whereEqualTo("userId", uid)
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        List<com.locketapp.locket_app.data.model.StoryModel> list = value.toObjects(com.locketapp.locket_app.data.model.StoryModel.class);
                        highlightAdapter.updateList(list);
                    }
                });
    }

    private void setupActions() {
        binding.btnChangeCover.setOnClickListener(v -> pickCoverLauncher.launch("image/*"));
        binding.btnChangeAvatar.setOnClickListener(v -> pickAvatarLauncher.launch("image/*"));
        binding.ivAvatar.setOnClickListener(v -> pickAvatarLauncher.launch("image/*"));

        binding.btnAddStory.setOnClickListener(v -> {
            startActivity(new Intent(this, com.locketapp.locket_app.features.stories.CreateStoryActivity.class));
        });

        binding.tvDisplayName.setOnClickListener(v -> showEditNameDialog());
        binding.tvBio.setOnClickListener(v -> {
            startActivity(new Intent(this, EditProfileActivity.class));
        });

        binding.btnEditProfile.setOnClickListener(v -> {
            startActivity(new Intent(this, EditProfileActivity.class));
        });

        binding.btnEditDetails.setOnClickListener(v -> {
            startActivity(new Intent(this, EditProfileActivity.class));
        });

        binding.btnActivityLog.setOnClickListener(v -> {
            startActivity(new Intent(this, ActivityLogActivity.class));
        });

        binding.tvFriendsCount.setOnClickListener(v -> {
            startActivity(new Intent(this, com.locketapp.locket_app.features.friends.FriendListActivity.class));
        });

        binding.btnSeeMoreFriendsProfile.setOnClickListener(v -> {
            startActivity(new Intent(this, com.locketapp.locket_app.features.friends.FriendListActivity.class));
        });

        binding.tvFollowersCount.setOnClickListener(v -> {
            startActivity(new Intent(this, com.locketapp.locket_app.features.friends.FriendListActivity.class).putExtra("relationship", "followers"));
        });

        View.OnClickListener createPostListener = v -> showCreatePostDialog();
        binding.cardCreatePost.setOnClickListener(createPostListener);
        binding.btnPostAddPhoto.setOnClickListener(createPostListener);
        binding.btnPostTagFriends.setOnClickListener(createPostListener);

        binding.btnBack.setOnClickListener(v -> finish());

        binding.btnAddHighlight.setOnClickListener(v -> {
            startActivity(new Intent(this, com.locketapp.locket_app.features.stories.HighlightsPickerActivity.class));
        });

        View btnMenu = binding.getRoot().findViewById(R.id.btnMenu);
        if (btnMenu != null) {
            btnMenu.setOnClickListener(v -> showProfileMenuBottomSheet());
        }
    }

    private void observeViewModel() {
        viewModel.getUser().observe(this, user -> {
            if (user == null) return;
            binding.tvDisplayName.setText(user.getDisplayName());
            binding.tvEmail.setText(user.getEmail());
            
            List<String> friendsList = user.getFriends();
            int friendCount = friendsList != null ? friendsList.size() : 0;
            binding.tvFriendsCount.setText(friendCount + " bạn bè");
            
            List<String> followersList = user.getFollowers();
            int followerCount = followersList != null ? followersList.size() : 0;


            binding.spinnerFriendsPrivacy.setOnItemSelectedListener(null);
            String[] privacyOptions = {"Công khai", "Bạn bè", "Chỉ mình tôi"};
            binding.spinnerFriendsPrivacy.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, privacyOptions));
            int selectedPrivacy = ProfileSettingsPolicy.audienceIndex(user.audienceFor("friends"));
            binding.spinnerFriendsPrivacy.setSelection(selectedPrivacy, false);
            binding.spinnerFriendsPrivacy.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                    if (position == selectedPrivacy) return;
                    binding.spinnerFriendsPrivacy.setEnabled(false);
                    viewModel.updateAudience("friends", ProfileSettingsPolicy.AUDIENCES[position]).addOnCompleteListener(ProfileActivity.this, result -> {
                        binding.spinnerFriendsPrivacy.setEnabled(true);
                        if (!result.isSuccessful()) {
                            binding.spinnerFriendsPrivacy.setSelection(selectedPrivacy, false);
                            Toast.makeText(ProfileActivity.this, "Không thể lưu quyền riêng tư.", Toast.LENGTH_LONG).show();
                        }
                    });
                }
                @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
            });
            String themeSignature = user.getThemeName() + ":" + user.getCustomThemeUrl();
            if (!themeSignature.equals(appliedTheme)) {
                appliedTheme = themeSignature;
                ProfileTheme.apply(binding.getRoot(), user.getThemeName(), user.getCustomThemeUrl());
            }

            if (friendsList != null && !friendsList.isEmpty()) {
                binding.tvFriendsCountSub.setText(friendsList.size() + " người bạn");
                binding.rvMyFriends.setLayoutManager(new androidx.recyclerview.widget.GridLayoutManager(this, 3));
                com.locketapp.locket_app.features.friends.FriendListAdapter friendsAdapter = 
                        new com.locketapp.locket_app.features.friends.FriendListAdapter(new ArrayList<>());
                binding.rvMyFriends.setAdapter(friendsAdapter);

                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                    .whereIn(com.google.firebase.firestore.FieldPath.documentId(), friendsList.size() > 9 ? friendsList.subList(0, 9) : friendsList)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        List<UserModel> friends = querySnapshot.toObjects(UserModel.class);
                        friendsAdapter.updateList(friends);
                        binding.tvEmptyFriends.setVisibility(friends.isEmpty() ? View.VISIBLE : View.GONE);
                    });
            } else {
                binding.tvFriendsCountSub.setText("0 người bạn");
                binding.tvEmptyFriends.setVisibility(View.VISIBLE);
                binding.rvMyFriends.setAdapter(new com.locketapp.locket_app.features.friends.FriendListAdapter(new ArrayList<>()));
            }

            if (user.getAvatarUrl() != null && !user.getAvatarUrl().isEmpty()) {
                Glide.with(this).load(user.getAvatarUrl()).into(binding.ivAvatar);
                Glide.with(this).load(user.getAvatarUrl()).into(binding.ivCreatePostAvatar);
            }
            if (user.getCoverUrl() != null && !user.getCoverUrl().isEmpty()) {
                Glide.with(this).load(user.getCoverUrl()).into(binding.ivCover);
            }

            binding.tvBio.setText(user.getBio() != null ? user.getBio() : "Thêm tiểu sử để bạn bè biết thêm về bạn");
            
            if (user.getWork() != null && !user.getWork().isEmpty()) {
                binding.tvWorkInfo.setText("💼 Làm việc tại " + user.getWork());
                binding.tvWorkInfo.setVisibility(View.VISIBLE);
            } else binding.tvWorkInfo.setVisibility(View.GONE);

            if (user.getEducation() != null && !user.getEducation().isEmpty()) {
                binding.tvEduInfo.setText("🎓 Từng học tại " + user.getEducation());
                binding.tvEduInfo.setVisibility(View.VISIBLE);
            } else binding.tvEduInfo.setVisibility(View.GONE);

            if (user.getCurrentCity() != null && !user.getCurrentCity().isEmpty()) {
                binding.tvLocationInfo.setText("🏠 Sống tại " + user.getCurrentCity());
                binding.tvLocationInfo.setVisibility(View.VISIBLE);
            } else binding.tvLocationInfo.setVisibility(View.GONE);
        });
    }

    private void showEditNameDialog() { settings.rename(); }

    private final androidx.activity.result.ActivityResultLauncher<String> pickThemeBackgroundLauncher =
        registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> {
            if (uri == null) return;
            ProfileImageUploader.upload(this, uri, "themes").continueWithTask(upload -> {
                if (!upload.isSuccessful()) return com.google.android.gms.tasks.Tasks.forException(upload.getException());
                Map<String, Object> fields = new HashMap<>();
                fields.put(Constants.FIELD_USER_THEME_NAME, "Custom");
                fields.put(Constants.FIELD_USER_CUSTOM_THEME_URL, upload.getResult());
                return viewModel.saveProfile(fields);
            }).addOnCompleteListener(this, result -> Toast.makeText(this, result.isSuccessful() ? "Đã lưu giao diện trang cá nhân." : "Không thể lưu giao diện.", Toast.LENGTH_LONG).show());
        });

    private void showThemeSelector() {
        new ThemeBottomSheet().show(getSupportFragmentManager(), "themes");
    }
    private void applySelectedTheme(String themeName) {
            if ("Tùy chỉnh".equals(themeName)) pickThemeBackgroundLauncher.launch("image/*");
            else {
                Map<String, Object> fields = new HashMap<>();
                fields.put(Constants.FIELD_USER_THEME_NAME, themeName);
                viewModel.saveProfile(fields).addOnCompleteListener(this, result ->
                    Toast.makeText(this, result.isSuccessful() ? "Đã lưu giao diện trang cá nhân." : "Không thể lưu giao diện.", Toast.LENGTH_SHORT).show());
            }
    }
    private void showChangePasswordDialog() { settings.password(); }
    private void showDeleteAccountDialog() { settings.deleteAccount(); }

    private final java.util.List<android.net.Uri> selectedMediaUris = new ArrayList<>();
    private final java.util.List<String> selectedTagFriendUids = new ArrayList<>();
    private final java.util.List<String> selectedTagFriendNames = new ArrayList<>();

    private final androidx.activity.result.ActivityResultLauncher<String> pickMultipleMediaLauncher =
            registerForActivityResult(new androidx.activity.result.contract.ActivityResultContracts.GetMultipleContents(), uris -> {
                if (uris != null && !uris.isEmpty()) {
                    selectedMediaUris.clear();
                    selectedMediaUris.addAll(uris);
                    Toast.makeText(this, "Đã chọn " + uris.size() + " tệp media", Toast.LENGTH_SHORT).show();
                }
            });

    private void showCreatePostDialog() {
        com.google.android.material.bottomsheet.BottomSheetDialog dialog = new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_create_post_facebook, null);
        dialog.setContentView(view);

        if (dialog.getWindow() != null) {
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        }

        EditText etContent = view.findViewById(R.id.etPostContent);
        TextView tvUserName = view.findViewById(R.id.tvPostUserName);
        TextView tvTaggedInfo = view.findViewById(R.id.tvTaggedFriendsInfo);
        com.google.android.material.imageview.ShapeableImageView ivAvatar = view.findViewById(R.id.ivPostUserAvatar);
        LinearLayout llMediaContainer = view.findViewById(R.id.llMediaPreviewContainer);
        View svMedia = view.findViewById(R.id.svMediaPreview);

        com.google.firebase.auth.FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser != null) {
            tvUserName.setText(currentUser.getDisplayName() != null ? currentUser.getDisplayName() : "Bạn");
            if (currentUser.getPhotoUrl() != null) {
                Glide.with(this).load(currentUser.getPhotoUrl()).into(ivAvatar);
            }
        }

        view.findViewById(R.id.btnCloseDialog).setOnClickListener(v -> dialog.dismiss());

        view.findViewById(R.id.btnSelectMedia).setOnClickListener(v -> {
            pickMultipleMediaLauncher.launch("*/*");
        });

        view.findViewById(R.id.btnTagFriends).setOnClickListener(v -> {
            showTagFriendsDialog(tvTaggedInfo);
        });

        view.findViewById(R.id.btnSubmitPost).setOnClickListener(v -> {
            String content = etContent.getText().toString().trim();
            if (content.isEmpty() && selectedMediaUris.isEmpty()) {
                Toast.makeText(this, "Vui lòng nhập nội dung hoặc chọn ảnh/video", Toast.LENGTH_SHORT).show();
                return;
            }

            Toast.makeText(this, "Đang đăng bài viết...", Toast.LENGTH_SHORT).show();
            dialog.dismiss();

            String uid = FirebaseAuth.getInstance().getUid();
            if (uid == null) return;

            if (!selectedMediaUris.isEmpty()) {
                uploadFirstMediaAndPost(uid, content, 0);
            } else {
                savePostToFirestore(uid, content, "", false);
            }
        });

        dialog.show();
    }

    private void showTagFriendsDialog(TextView tvTaggedInfo) {
        String uid = FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        List<String> friendUids = (List<String>) snapshot.get(Constants.FIELD_USER_FRIENDS);
                        if (friendUids != null && !friendUids.isEmpty()) {
                            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                                    .whereIn(com.google.firebase.firestore.FieldPath.documentId(), friendUids.size() > 10 ? friendUids.subList(0, 10) : friendUids)
                                    .get()
                                    .addOnSuccessListener(q -> {
                                        List<UserModel> friends = q.toObjects(UserModel.class);
                                        String[] names = new String[friends.size()];
                                        boolean[] checked = new boolean[friends.size()];
                                        for (int i = 0; i < friends.size(); i++) {
                                            names[i] = friends.get(i).getDisplayName() != null ? friends.get(i).getDisplayName() : "Bạn bè";
                                        }

                                        new AlertDialog.Builder(this)
                                                .setTitle("Gắn thẻ bạn bè")
                                                .setMultiChoiceItems(names, checked, (d, which, isChecked) -> {
                                                    checked[which] = isChecked;
                                                })
                                                .setPositiveButton("Xác nhận", (d, w) -> {
                                                    selectedTagFriendUids.clear();
                                                    selectedTagFriendNames.clear();
                                                    for (int i = 0; i < friends.size(); i++) {
                                                        if (checked[i]) {
                                                            selectedTagFriendUids.add(friends.get(i).getUid());
                                                            selectedTagFriendNames.add(names[i]);
                                                        }
                                                    }
                                                    if (!selectedTagFriendNames.isEmpty()) {
                                                        tvTaggedInfo.setVisibility(View.VISIBLE);
                                                        tvTaggedInfo.setText("— cùng với " + String.join(", ", selectedTagFriendNames));
                                                    } else {
                                                        tvTaggedInfo.setVisibility(View.GONE);
                                                    }
                                                })
                                                .setNegativeButton("Hủy", null)
                                                .show();
                                    });
                        } else {
                            Toast.makeText(this, "Bạn chưa có bạn bè để gắn thẻ", Toast.LENGTH_SHORT).show();
                        }
                    }
                });
    }

    private void uploadFirstMediaAndPost(String uid, String content, int index) {
        if (index >= selectedMediaUris.size()) return;

        android.net.Uri uri = selectedMediaUris.get(index);
        try {
            java.io.InputStream inputStream = getContentResolver().openInputStream(uri);
            if (inputStream != null) {
                java.io.File tempFile = java.io.File.createTempFile("post_media_", ".jpg", getCacheDir());
                java.io.FileOutputStream fos = new java.io.FileOutputStream(tempFile);
                byte[] buf = new byte[1024];
                int len;
                while ((len = inputStream.read(buf)) > 0) {
                    fos.write(buf, 0, len);
                }
                fos.close();
                inputStream.close();

                CloudinaryService.getInstance().uploadFile(tempFile, "feed_posts", false, new okhttp3.Callback() {
                    @Override
                    public void onFailure(okhttp3.Call call, java.io.IOException e) {
                        runOnUiThread(() -> Toast.makeText(ProfileActivity.this, "Lỗi tải media lên", Toast.LENGTH_SHORT).show());
                    }

                    @Override
                    public void onResponse(okhttp3.Call call, okhttp3.Response response) throws java.io.IOException {
                        if (response.isSuccessful() && response.body() != null) {
                            try {
                                String body = response.body().string();
                                org.json.JSONObject json = new org.json.JSONObject(body);
                                String url = json.getString("secure_url");
                                runOnUiThread(() -> savePostToFirestore(uid, content, url, false));
                            } catch (Exception e) {
                                runOnUiThread(() -> savePostToFirestore(uid, content, "", false));
                            }
                        }
                    }
                });
            }
        } catch (Exception e) {
            savePostToFirestore(uid, content, "", false);
        }
    }

    private void savePostToFirestore(String uid, String content, String mediaUrl, boolean isVideo) {
        String displayName = FirebaseAuth.getInstance().getCurrentUser() != null && FirebaseAuth.getInstance().getCurrentUser().getDisplayName() != null
                ? FirebaseAuth.getInstance().getCurrentUser().getDisplayName() : "Bạn";

        Map<String, Object> postData = new HashMap<>();
        postData.put(Constants.FIELD_FEED_USER_ID, uid);
        postData.put(Constants.FIELD_FEED_USER_DISPLAY_NAME, displayName);
        postData.put(Constants.FIELD_FEED_NOTE, content);
        postData.put(Constants.FIELD_FEED_IMAGE_URL, mediaUrl);
        postData.put(Constants.FIELD_FEED_IS_VIDEO, isVideo);
        postData.put(Constants.FIELD_FEED_TIMESTAMP, com.google.firebase.firestore.FieldValue.serverTimestamp());
        postData.put("taggedUserIds", selectedTagFriendUids);

        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_FEED)
                .add(postData)
                .addOnSuccessListener(aVoid -> Toast.makeText(this, "Đã đăng bài viết mới! 🎉", Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> Toast.makeText(this, "Lỗi đăng bài viết", Toast.LENGTH_SHORT).show());
    }

    private void showProfileMenuBottomSheet() {
        com.google.android.material.bottomsheet.BottomSheetDialog dialog = new com.google.android.material.bottomsheet.BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_profile_menu, null);

        view.findViewById(R.id.menuArchive).setOnClickListener(v -> {
            dialog.dismiss();
            startActivity(new Intent(this, com.locketapp.locket_app.features.stories.MyStoriesArchiveActivity.class));
        });

        view.findViewById(R.id.menuTheme).setOnClickListener(v -> {
            dialog.dismiss();
            showThemeSelector();
        });

        view.findViewById(R.id.menuRename).setOnClickListener(v -> {
            dialog.dismiss();
            showEditNameDialog();
        });

        view.findViewById(R.id.menuPremium).setOnClickListener(v -> {
            dialog.dismiss();
            new PremiumSheet().show(getSupportFragmentManager(), "premium");
        });

        view.findViewById(R.id.menuPassword).setOnClickListener(v -> {
            dialog.dismiss();
            showChangePasswordDialog();
        });

        view.findViewById(R.id.menuFriendPrivacy).setOnClickListener(v -> {
            dialog.dismiss();
            settings.privacy();
        });

        view.findViewById(R.id.menuDeleteAccount).setOnClickListener(v -> {
            dialog.dismiss();
            showDeleteAccountDialog();
        });

        view.findViewById(R.id.menuLogout).setOnClickListener(v -> {
            dialog.dismiss();
            settings.logout();
        });

        view.findViewById(R.id.menuActiveStatus).setOnClickListener(v -> {
            dialog.dismiss();
            settings.activeStatus();
        });

        dialog.setContentView(view);
        dialog.show();
    }

    @Override protected void onDestroy() {
        if(followersRegistration != null) followersRegistration.remove();
        if (postsRegistration != null) postsRegistration.remove();
        if (highlightsRegistration != null) highlightsRegistration.remove();
        if (settings != null) settings.destroy();
        super.onDestroy();
    }
}
