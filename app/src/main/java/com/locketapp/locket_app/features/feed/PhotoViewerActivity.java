package com.locketapp.locket_app.features.feed;

import android.os.Bundle;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.FeedPost;
import com.locketapp.locket_app.databinding.ActivityPhotoViewerBinding;
import java.util.ArrayList;
import java.util.List;

public class PhotoViewerActivity extends AppCompatActivity {
    private ActivityPhotoViewerBinding binding;
    private PhotoViewerAdapter adapter;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
    private GestureDetector gestureDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPhotoViewerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        adapter = new PhotoViewerAdapter(this);
        binding.viewPager.setAdapter(adapter);

        setupSwipeDownGesture();

        String targetPostId = getIntent().getStringExtra("targetPostId");
        ArrayList<FeedPost> posts = (ArrayList<FeedPost>) getIntent().getSerializableExtra("posts");
        int initialPos = getIntent().getIntExtra("position", 0);

        if (posts != null && !posts.isEmpty()) {
            adapter.setPosts(posts);
            binding.viewPager.setCurrentItem(initialPos, false);
        } else {
            loadPostsFromFirestore(targetPostId);
        }

        binding.btnClose.setOnClickListener(v -> finish());
    }

    private void setupSwipeDownGesture() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffY = e2.getY() - e1.getY();
                if (diffY > 150 && Math.abs(velocityY) > 100) {
                    // Vuốt xuống -> Trở lại màn chụp ảnh
                    finish();
                    return true;
                }
                return false;
            }
        });

        binding.getRoot().setOnTouchListener((v, event) -> {
            gestureDetector.onTouchEvent(event);
            return true;
        });
    }

    private void loadPostsFromFirestore(String targetPostId) {
        if (user == null) return;

        db.collection(Constants.COLLECTION_USERS).document(user.getUid()).get().addOnSuccessListener(userDoc -> {
            if (!userDoc.exists()) return;
            List<String> friends = (List<String>) userDoc.get(Constants.FIELD_USER_FRIENDS);
            List<String> myNetworkUids = friends != null ? new ArrayList<>(friends) : new ArrayList<>();
            myNetworkUids.add(user.getUid());

            db.collection(Constants.COLLECTION_FEED)
                    .orderBy(Constants.FIELD_FEED_TIMESTAMP, Query.Direction.DESCENDING)
                    .addSnapshotListener((value, error) -> {
                        if (value != null) {
                            List<FeedPost> postList = new ArrayList<>();
                            int selectedPos = 0;
                            int index = 0;
                            for (DocumentSnapshot doc : value.getDocuments()) {
                                FeedPost post = doc.toObject(FeedPost.class);
                                if (post != null) {
                                    post.setId(doc.getId());
                                    boolean isMineOrFriends = post.getUserId() != null && myNetworkUids.contains(post.getUserId());
                                    boolean isReceiver = post.getReceivers() != null && post.getReceivers().contains(user.getUid());

                                    if (isMineOrFriends || isReceiver) {
                                        postList.add(post);
                                        if (targetPostId != null && targetPostId.equals(doc.getId())) {
                                            selectedPos = index;
                                        }
                                        index++;
                                    }
                                }
                            }
                            adapter.setPosts(postList);
                            if (!postList.isEmpty()) {
                                binding.viewPager.setCurrentItem(selectedPos, false);
                            }
                        }
                    });
        });
    }

    public void show3xNGridDialog() {
        BottomSheetDialog dialog = new BottomSheetDialog(this, com.google.android.material.R.style.Theme_Design_BottomSheetDialog);
        View view = getLayoutInflater().inflate(R.layout.dialog_grid_3xn, null);

        RecyclerView rvGrid = view.findViewById(R.id.rvGrid3xN);
        TextView tvCountSubtitle = view.findViewById(R.id.tvGridCountSubtitle);
        ProgressBar pbLoading = view.findViewById(R.id.pbGridLoading);
        TextView tvEmpty = view.findViewById(R.id.tvGridEmpty);
        View btnClose = view.findViewById(R.id.btnCloseGrid);

        rvGrid.setLayoutManager(new GridLayoutManager(this, 3));

        Grid3xNAdapter gridAdapter = new Grid3xNAdapter((post, position) -> {
            dialog.dismiss();
            List<FeedPost> currentPosts = adapter.getPosts();
            if (currentPosts != null && !currentPosts.isEmpty()) {
                for (int i = 0; i < currentPosts.size(); i++) {
                    FeedPost p = currentPosts.get(i);
                    if (p.getId() != null && post.getId() != null && p.getId().equals(post.getId())) {
                        binding.viewPager.setCurrentItem(i, false);
                        break;
                    }
                }
            }
        });
        rvGrid.setAdapter(gridAdapter);

        if (btnClose != null) {
            btnClose.setOnClickListener(v -> dialog.dismiss());
        }

        List<FeedPost> currentPosts = adapter.getPosts();
        if (currentPosts != null && !currentPosts.isEmpty()) {
            gridAdapter.setPosts(currentPosts);
            tvCountSubtitle.setText(currentPosts.size() + " khoảnh khắc");
            pbLoading.setVisibility(View.GONE);
            tvEmpty.setVisibility(View.GONE);
            rvGrid.setVisibility(View.VISIBLE);
        } else {
            pbLoading.setVisibility(View.VISIBLE);
            rvGrid.setVisibility(View.GONE);
            if (user != null) {
                db.collection(Constants.COLLECTION_FEED)
                        .orderBy(Constants.FIELD_FEED_TIMESTAMP, Query.Direction.DESCENDING)
                        .get()
                        .addOnSuccessListener(querySnapshot -> {
                            pbLoading.setVisibility(View.GONE);
                            List<FeedPost> list = new ArrayList<>();
                            for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                                FeedPost post = doc.toObject(FeedPost.class);
                                if (post != null) {
                                    post.setId(doc.getId());
                                    list.add(post);
                                }
                            }
                            if (list.isEmpty()) {
                                tvEmpty.setVisibility(View.VISIBLE);
                                rvGrid.setVisibility(View.GONE);
                            } else {
                                tvEmpty.setVisibility(View.GONE);
                                rvGrid.setVisibility(View.VISIBLE);
                                gridAdapter.setPosts(list);
                                tvCountSubtitle.setText(list.size() + " khoảnh khắc");
                            }
                        })
                        .addOnFailureListener(e -> {
                            pbLoading.setVisibility(View.GONE);
                            tvEmpty.setVisibility(View.VISIBLE);
                        });
            }
        }

        dialog.setContentView(view);
        dialog.show();
    }

    public void onPostDeleted(FeedPost post) {
        if (post == null || post.getId() == null) return;
        List<FeedPost> currentList = new ArrayList<>(adapter.getPosts());
        int removedIndex = -1;
        for (int i = 0; i < currentList.size(); i++) {
            if (post.getId().equals(currentList.get(i).getId())) {
                removedIndex = i;
                currentList.remove(i);
                break;
            }
        }
        if (removedIndex != -1) {
            adapter.setPosts(currentList);
            if (currentList.isEmpty()) {
                Toast.makeText(this, "Không còn khoảnh khắc nào.", Toast.LENGTH_SHORT).show();
                finish();
            } else {
                int nextIndex = Math.min(removedIndex, currentList.size() - 1);
                binding.viewPager.setCurrentItem(nextIndex, true);
            }
        }
    }

    public void showFilterPopover(View anchorView) {
        if (user == null) return;

        BottomSheetDialog dialog = new BottomSheetDialog(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_friend_filter_popover, null);

        RecyclerView rv = view.findViewById(R.id.rvFriendFilterList);
        rv.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));

        List<FriendFilterItem> filterItems = new ArrayList<>();
        filterItems.add(new FriendFilterItem(FriendFilterItem.TYPE_ALL, "", "Mọi người", ""));
        filterItems.add(new FriendFilterItem(FriendFilterItem.TYPE_ME, user.getUid(), "Bạn", user.getPhotoUrl() != null ? user.getPhotoUrl().toString() : ""));

        FriendFilterAdapter filterAdapter = new FriendFilterAdapter(item -> {
            dialog.dismiss();
            filterPostsByUser(item);
        });
        rv.setAdapter(filterAdapter);

        db.collection(Constants.COLLECTION_USERS).document(user.getUid()).get().addOnSuccessListener(snapshot -> {
            if (snapshot.exists()) {
                List<String> friendUids = (List<String>) snapshot.get(Constants.FIELD_USER_FRIENDS);
                if (friendUids != null && !friendUids.isEmpty()) {
                    List<String> subList = friendUids.size() > 10 ? friendUids.subList(0, 10) : friendUids;
                    db.collection(Constants.COLLECTION_USERS)
                            .whereIn(com.google.firebase.firestore.FieldPath.documentId(), subList)
                            .get()
                            .addOnSuccessListener(q -> {
                                for (DocumentSnapshot doc : q.getDocuments()) {
                                    String name = doc.getString(Constants.FIELD_USER_DISPLAY_NAME);
                                    String avatar = doc.getString(Constants.FIELD_USER_AVATAR_URL);
                                    filterItems.add(new FriendFilterItem(FriendFilterItem.TYPE_FRIEND, doc.getId(), name != null ? name : "Bạn bè", avatar));
                                }
                                filterAdapter.setItems(filterItems);
                            });
                } else {
                    filterAdapter.setItems(filterItems);
                }
            }
        });

        dialog.setContentView(view);
        dialog.show();
    }

    private void filterPostsByUser(FriendFilterItem item) {
        if (user == null) return;
        db.collection(Constants.COLLECTION_FEED)
                .orderBy(Constants.FIELD_FEED_TIMESTAMP, Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    List<FeedPost> filteredList = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        FeedPost post = doc.toObject(FeedPost.class);
                        if (post != null) {
                            post.setId(doc.getId());
                            if (item.getType() == FriendFilterItem.TYPE_ALL) {
                                filteredList.add(post);
                            } else if (item.getType() == FriendFilterItem.TYPE_ME && user.getUid().equals(post.getUserId())) {
                                filteredList.add(post);
                            } else if (item.getType() == FriendFilterItem.TYPE_FRIEND && item.getId() != null && item.getId().equals(post.getUserId())) {
                                filteredList.add(post);
                            }
                        }
                    }
                    adapter.setPosts(filteredList);
                    if (!filteredList.isEmpty()) {
                        binding.viewPager.setCurrentItem(0, true);
                    }
                });
    }
}
