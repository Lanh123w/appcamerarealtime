package com.locketapp.locket_app.features.feed;

import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.FeedPost;
import com.locketapp.locket_app.databinding.ActivityFeedBinding;
import java.util.ArrayList;
import java.util.List;

public class FeedActivity extends AppCompatActivity {
    private ActivityFeedBinding binding;
    private FeedAdapter adapter;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final String myUid = FirebaseAuth.getInstance().getUid();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFeedBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setupToolbar();
        setupRecyclerView();
        loadFeed("Everyone");
        
        binding.chipEveryone.setOnClickListener(v -> loadFeed("Everyone"));
        binding.chipFriends.setOnClickListener(v -> loadFeed("Friends"));
    }

    private void setupToolbar() {
        setSupportActionBar(binding.toolbar);
        binding.toolbar.setNavigationOnClickListener(v -> finish());
    }

    private void setupRecyclerView() {
        adapter = new FeedAdapter(this);
        binding.rvFeed.setLayoutManager(new LinearLayoutManager(this));
        binding.rvFeed.setAdapter(adapter);
    }

    private void loadFeed(String filter) {
        if (myUid == null) return;

        if ("Friends".equals(filter)) {
            db.collection(Constants.COLLECTION_USERS).document(myUid).get().addOnSuccessListener(userDoc -> {
                List<String> friends = userDoc.exists() ? (List<String>) userDoc.get(Constants.FIELD_USER_FRIENDS) : new ArrayList<>();
                fetchPostsWithFilter(friends != null ? friends : new ArrayList<>(), true);
            });
        } else {
            fetchPostsWithFilter(null, false);
        }
    }

    private void fetchPostsWithFilter(List<String> friendUids, boolean filterByFriends) {
        db.collection(Constants.COLLECTION_FEED)
                .orderBy(Constants.FIELD_FEED_TIMESTAMP, Query.Direction.DESCENDING)
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        List<FeedPost> posts = new ArrayList<>();
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            FeedPost post = doc.toObject(FeedPost.class);
                            if (post != null) {
                                post.setId(doc.getId());
                                List<String> hidden = (List<String>) doc.get(Constants.FIELD_FEED_HIDDEN_FOR_USERS);
                                boolean isNotHidden = hidden == null || !hidden.contains(myUid);
                                
                                if (isNotHidden) {
                                    if (filterByFriends) {
                                        if (post.getUserId() != null && friendUids.contains(post.getUserId())) {
                                            posts.add(post);
                                        }
                                    } else {
                                        posts.add(post);
                                    }
                                }
                            }
                        }
                        adapter.setPosts(posts);
                        binding.tvEmptyFeed.setVisibility(posts.isEmpty() ? View.VISIBLE : View.GONE);
                    }
                });
    }
}
