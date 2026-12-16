package com.locketapp.locket_app.features.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.FriendLinkService;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.features.chat.ChatDetailActivity;
import com.locketapp.locket_app.features.friends.FriendListAdapter;
import com.locketapp.locket_app.features.stories.HighlightAdapter;
import java.util.ArrayList;
import java.util.List;

public class FriendProfileActivity extends AppCompatActivity {
    private String friendId;
    private final String myUid = FirebaseAuth.getInstance().getUid();

    private TextView tvName, tvBio, tvTopName;
    private ShapeableImageView ivAvatar;
    private ImageView ivCover;
    private Button btnMessage, btnFriendStatus, btnFollowToggle;
    private HighlightAdapter highlightAdapter;
    private com.locketapp.locket_app.features.feed.FeedAdapter friendPostsAdapter;
    private FriendListAdapter friendFriendsAdapter;
    private com.google.firebase.firestore.ListenerRegistration userRegistration, postsRegistration, highlightsRegistration;
    private int friendsGeneration;
    private UserModel viewer, peer;
    private boolean relationshipBusy;
    private com.google.firebase.firestore.ListenerRegistration viewerRegistration, followersRegistration;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_profile);

        tvName = findViewById(R.id.tvFriendName);
        tvTopName = findViewById(R.id.tvTopName);
        tvBio = findViewById(R.id.tvFriendBio);
        ivAvatar = findViewById(R.id.ivFriendAvatar);
        ivCover = findViewById(R.id.ivFriendCover);
        btnMessage = findViewById(R.id.btnMessageFriend);
        btnFriendStatus = findViewById(R.id.btnFriendStatus);
        btnFollowToggle = findViewById(R.id.btnFollowToggle);

        RecyclerView rvHighlights = findViewById(R.id.rvFriendHighlights);
        highlightAdapter = new HighlightAdapter(new ArrayList<>());
        rvHighlights.setAdapter(highlightAdapter);

        RecyclerView rvFriendPhotos = findViewById(R.id.rvFriendPhotos);
        friendPostsAdapter = new com.locketapp.locket_app.features.feed.FeedAdapter(this);
        rvFriendPhotos.setLayoutManager(new LinearLayoutManager(this));
        rvFriendPhotos.setAdapter(friendPostsAdapter);

        RecyclerView rvFriendsGrid = findViewById(R.id.rvFriendFriendsGrid);
        if (rvFriendsGrid != null) {
            friendFriendsAdapter = new FriendListAdapter(new ArrayList<>());
            rvFriendsGrid.setLayoutManager(new GridLayoutManager(this, 3));
            rvFriendsGrid.setAdapter(friendFriendsAdapter);
        }

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        
        findViewById(R.id.btnSearchProfile).setOnClickListener(v -> 
            Toast.makeText(this, "Tìm kiếm trên trang cá nhân...", Toast.LENGTH_SHORT).show()
        );
        
        findViewById(R.id.btnMoreProfile).setOnClickListener(v -> {
            new android.app.AlertDialog.Builder(this)
                .setItems(new String[]{"Sao chép liên kết đến trang cá nhân", "Chặn người dùng", "Báo cáo trang cá nhân"}, (dialog, which) -> {
                    if (which == 0) {
                        android.content.ClipboardManager cb = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        cb.setPrimaryClip(android.content.ClipData.newPlainText("profile_link", "https://cmrrealtime.locket.app/user/" + friendId));
                        Toast.makeText(this, "Đã sao chép liên kết trang cá nhân", Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "Đã gửi báo cáo / chặn", Toast.LENGTH_SHORT).show();
                    }
                }).show();
        });

        friendId = getIntent().getStringExtra("friendId");
        if (friendId == null) {
            Toast.makeText(this, "Không tìm thấy thông tin người dùng", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        if (myUid != null) viewerRegistration = FirebaseFirestore.getInstance().collection("users").document(myUid).addSnapshotListener((doc,error) -> {
            if (doc != null && doc.exists()) { viewer = com.locketapp.locket_app.core.services.UserDirectory.from(doc); renderRelationship(); }
        });
        followersRegistration = FirebaseFirestore.getInstance().collection("users").whereArrayContains("following",friendId).addSnapshotListener((docs,error) -> {
            if (docs != null) ((TextView)findViewById(R.id.tvFriendFollowers)).setText("• " + docs.size() + " người theo dõi");
        });
        loadFriendData();
        loadFriendPosts();
        loadFriendHighlights();
    }

    private void loadFriendData() {
        userRegistration = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                .document(friendId)
                .addSnapshotListener((documentSnapshot, e) -> {
                    if (documentSnapshot != null && documentSnapshot.exists()) {
                        UserModel user = documentSnapshot.toObject(UserModel.class);
                        if (user != null) {
                            peer = user; renderRelationship();
                            String displayName = user.getDisplayName() != null ? user.getDisplayName() : "Người dùng";
                            tvName.setText(displayName);
                            if (tvTopName != null) tvTopName.setText(displayName);
                            
                            tvBio.setText(user.getBio() != null && !user.getBio().isEmpty() ? user.getBio() : "Không có tiểu sử");

                            List<String> friendsList = user.getFriends();
                            boolean isViewerFriend = friendsList != null && friendsList.contains(myUid);
                            boolean isOwner = friendId.equals(myUid);
                            boolean friendsVisible = ProfileSettingsPolicy.canView(user.audienceFor("friends"), isOwner, isViewerFriend);
                            boolean followersVisible = ProfileSettingsPolicy.canView(user.audienceFor("followers"), isOwner, isViewerFriend);
                            findViewById(R.id.tvFriendCount).setVisibility(friendsVisible ? View.VISIBLE : View.GONE);
                            findViewById(R.id.tvFriendFollowers).setVisibility(followersVisible ? View.VISIBLE : View.GONE);
                            findViewById(R.id.rvFriendFriendsGrid).setVisibility(friendsVisible ? View.VISIBLE : View.GONE);
                            for (int id : new int[]{R.id.tvFriendWork, R.id.tvFriendEdu, R.id.tvFriendLocation, R.id.tvFriendEmail}) findViewById(id).setVisibility(View.GONE);
                            int friendCount = friendsList != null ? friendsList.size() : 0;
                            ((TextView) findViewById(R.id.tvFriendCount)).setText(friendCount + " bạn bè");
                            TextView tvSubCount = findViewById(R.id.tvFriendSubCount);
                            if (tvSubCount != null) tvSubCount.setText(friendsVisible ? friendCount + " người bạn" : "Danh sách bạn bè đã được ẩn");

                            List<String> followersList = user.getFollowers();
                            int followers = followersList != null ? followersList.size() : 0;


                            // Hiển thị thông tin Intro bạn bè
                            if (ProfileSettingsPolicy.canView(user.audienceFor("work"), isOwner, isViewerFriend) && user.getWork() != null && !user.getWork().isEmpty()) {
                                TextView tvWork = findViewById(R.id.tvFriendWork);
                                tvWork.setText("💼 Làm việc tại " + user.getWork());
                                tvWork.setVisibility(View.VISIBLE);
                            }
                            if (ProfileSettingsPolicy.canView(user.audienceFor("education"), isOwner, isViewerFriend) && user.getEducation() != null && !user.getEducation().isEmpty()) {
                                TextView tvEdu = findViewById(R.id.tvFriendEdu);
                                tvEdu.setText("🎓 Từng học tại " + user.getEducation());
                                tvEdu.setVisibility(View.VISIBLE);
                            }
                            if (ProfileSettingsPolicy.canView(user.audienceFor("currentCity"), isOwner, isViewerFriend) && user.getCurrentCity() != null && !user.getCurrentCity().isEmpty()) {
                                TextView tvLoc = findViewById(R.id.tvFriendLocation);
                                tvLoc.setText("🏠 Sống tại " + user.getCurrentCity());
                                tvLoc.setVisibility(View.VISIBLE);
                            }
                            if (ProfileSettingsPolicy.canView(user.audienceFor("email"), isOwner, isViewerFriend) && user.getEmail() != null && !user.getEmail().isEmpty()) {
                                TextView tvEmail = findViewById(R.id.tvFriendEmail);
                                tvEmail.setText("📧 Email: " + user.getEmail());
                                tvEmail.setVisibility(View.VISIBLE);
                            }

                            findViewById(R.id.btnViewAllInfo).setOnClickListener(v -> {
                                new android.app.AlertDialog.Builder(this)
                                    .setTitle("Thông tin giới thiệu")
                                    .setMessage("Tiểu sử: " + (user.getBio() != null ? user.getBio() : "Không có") +
                                                "\nQuê quán: " + (ProfileSettingsPolicy.canView(user.audienceFor("hometown"), isOwner, isViewerFriend) && user.getHometown() != null ? user.getHometown() : "Không hiển thị"))
                                    .setPositiveButton("Đóng", null)
                                    .show();
                            });

                            if (user.getAvatarUrl() != null && !user.getAvatarUrl().isEmpty()) {
                                Glide.with(this).load(user.getAvatarUrl()).into(ivAvatar);
                            }
                            if (user.getCoverUrl() != null && !user.getCoverUrl().isEmpty() && ivCover != null) {
                                Glide.with(this).load(user.getCoverUrl()).into(ivCover);
                            }

                            btnMessage.setOnClickListener(v -> {
                                Intent intent = new Intent(this, ChatDetailActivity.class);
                                intent.putExtra("friendId", friendId);
                                startActivity(intent);
                            });

                            friendsGeneration++;
                            friendFriendsAdapter.updateList(new ArrayList<>());
                            if (friendsVisible) loadFriendFriendsGrid(friendsList);
                        }
                    }
                });
    }

    private void renderRelationship() {
        if (peer == null || viewer == null) { btnFriendStatus.setEnabled(false); btnFollowToggle.setEnabled(false); return; }
        com.locketapp.locket_app.core.services.RelationshipPolicy.State state =
            com.locketapp.locket_app.core.services.RelationshipPolicy.resolve(myUid,friendId,viewer.getFriends(),peer.getFriends(),
                viewer.getFriendRequestsSent(),peer.getFriendRequestsSent(),viewer.getBlockedUsers(),peer.getBlockedUsers());
        boolean allowed = state != com.locketapp.locket_app.core.services.RelationshipPolicy.State.BLOCKED && state != com.locketapp.locket_app.core.services.RelationshipPolicy.State.SELF;
        btnMessage.setEnabled(allowed); btnFriendStatus.setEnabled(allowed && !relationshipBusy); btnFollowToggle.setEnabled(allowed && !relationshipBusy);
        boolean following = com.locketapp.locket_app.core.services.RelationshipPolicy.contains(viewer.getFollowing(),friendId);
        btnFollowToggle.setText(following ? "Đang theo dõi" : "Theo dõi");
        switch (state) {
            case FRIENDS: btnFriendStatus.setText("Bạn bè ▾"); break;
            case RECEIVED: btnFriendStatus.setText("Trả lời lời mời ▾"); break;
            case SENT: btnFriendStatus.setText("Đã gửi lời mời ▾"); break;
            case BLOCKED: btnFriendStatus.setText("Đã chặn"); break;
            case SELF: btnFriendStatus.setText("Trang cá nhân của bạn"); break;
            default: btnFriendStatus.setText("Thêm bạn bè");
        }
        btnFriendStatus.setOnClickListener(v -> {
            switch (state) {
                case FRIENDS:
                    new android.app.AlertDialog.Builder(this).setTitle("Hủy kết bạn?").setMessage("Bạn vẫn có thể nhắn tin và gọi sau khi hủy kết bạn.")
                        .setPositiveButton("Hủy kết bạn",(d,w) -> social(FriendLinkService.getInstance().unfriend(myUid,friendId),"Đã hủy kết bạn."))
                        .setNegativeButton("Đóng",null).show(); break;
                case RECEIVED:
                    new android.app.AlertDialog.Builder(this).setItems(new String[]{"Chấp nhận","Xóa lời mời"},(d,w) -> {
                        if(w == 0) social(FriendLinkService.getInstance().acceptFriendRequest(myUid,friendId),"Đã chấp nhận lời mời.");
                        else social(FriendLinkService.getInstance().rejectFriendRequest(myUid,friendId),"Đã xóa lời mời.");
                    }).show(); break;
                case SENT: social(FriendLinkService.getInstance().cancelSentRequest(myUid,friendId),"Đã hủy lời mời."); break;
                case NONE: social(FriendLinkService.getInstance().sendFriendRequest(myUid,friendId),"Đã gửi lời mời kết bạn."); break;
                default: break;
            }
        });
        btnFollowToggle.setOnClickListener(v -> social(following ? FriendLinkService.getInstance().unfollowUser(myUid,friendId)
            : FriendLinkService.getInstance().followUser(myUid,friendId), following ? "Đã bỏ theo dõi." : "Đã theo dõi."));
    }
    private void social(com.google.android.gms.tasks.Task<?> task,String message) {
        relationshipBusy = true; renderRelationship();
        task.addOnCompleteListener(result -> {
            if (isDestroyed()) return;
            relationshipBusy = false; renderRelationship();
            Toast.makeText(this,result.isSuccessful() ? message : result.getException() instanceof IllegalArgumentException
                ? result.getException().getMessage() : "Không thể cập nhật. Kiểm tra mạng và thử lại.",Toast.LENGTH_LONG).show();
        });
    }
    private void updateFriendButtonUI(boolean isFriend, boolean isPendingSent) {
        if (btnFriendStatus == null) return;
        if (isFriend) {
            btnFriendStatus.setText("👥 Bạn bè ˅");
            btnFriendStatus.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#3A3B3C")));
        } else if (isPendingSent) {
            btnFriendStatus.setText("📩 Đã gửi lời mời");
            btnFriendStatus.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#3A3B3C")));
        } else {
            btnFriendStatus.setText("➕ Thêm bạn bè");
            btnFriendStatus.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#1877F2")));
        }
    }

    private void updateFollowButtonUI(boolean isFollowing) {
        if (btnFollowToggle == null) return;
        if (isFollowing) {
            btnFollowToggle.setText("Đang theo dõi ✓");
            btnFollowToggle.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#3A3B3C")));
        } else {
            btnFollowToggle.setText("Theo dõi");
            btnFollowToggle.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor("#3A3B3C")));
        }
    }

    private void loadFriendFriendsGrid(List<String> friendsList) {
        int request = friendsGeneration;
        if (friendFriendsAdapter == null || friendsList == null || friendsList.isEmpty()) return;

        List<String> subList = friendsList.size() > 9 ? friendsList.subList(0, 9) : friendsList;
        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                .whereIn(com.google.firebase.firestore.FieldPath.documentId(), subList)
                .get()
                .addOnSuccessListener(q -> {
                    if (request != friendsGeneration || isFinishing() || isDestroyed()) return;
                    List<UserModel> friends = q.toObjects(UserModel.class);
                    friendFriendsAdapter.updateList(friends);
                });
    }

    private void loadFriendPosts() {
        postsRegistration = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_FEED)
                .whereEqualTo(Constants.FIELD_FEED_USER_ID, friendId)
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
                        friendPostsAdapter.setPosts(posts);
                    }
                });
    }

    @Override protected void onDestroy() {
        if (viewerRegistration != null) viewerRegistration.remove();
        if (followersRegistration != null) followersRegistration.remove();
        if (userRegistration != null) userRegistration.remove();
        if (postsRegistration != null) postsRegistration.remove();
        if (highlightsRegistration != null) highlightsRegistration.remove();
        super.onDestroy();
    }

    private void loadFriendHighlights() {
        highlightsRegistration = FirebaseFirestore.getInstance().collection("highlights")
                .whereEqualTo("userId", friendId)
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        List<com.locketapp.locket_app.data.model.StoryModel> list = value.toObjects(com.locketapp.locket_app.data.model.StoryModel.class);
                        highlightAdapter.updateList(list);
                    }
                });
    }
}
