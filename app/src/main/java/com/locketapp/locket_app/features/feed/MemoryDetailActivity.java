package com.locketapp.locket_app.features.feed;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.FeedPost;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MemoryDetailActivity extends AppCompatActivity {
    private ViewPager2 viewPagerDetail;
    private RecyclerView rvBottomThumbnails;
    private TextView tvYearHeader, tvDateHeader;
    private ImageView btnCloseDetail, btnShareDetail;

    private MemoryDetailAdapter adapter;
    private MemoryThumbnailAdapter thumbnailAdapter;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

    private final SimpleDateFormat sdfYear = new SimpleDateFormat("yyyy", Locale.getDefault());
    private final SimpleDateFormat sdfDate = new SimpleDateFormat("'tháng' M 'ngày' d", Locale.getDefault());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_memory_detail);

        viewPagerDetail = findViewById(R.id.viewPagerDetail);
        rvBottomThumbnails = findViewById(R.id.rvBottomThumbnails);
        tvYearHeader = findViewById(R.id.tvYearHeader);
        tvDateHeader = findViewById(R.id.tvDateHeader);
        btnCloseDetail = findViewById(R.id.btnCloseDetail);
        btnShareDetail = findViewById(R.id.btnShareDetail);

        adapter = new MemoryDetailAdapter(this);
        viewPagerDetail.setAdapter(adapter);
        viewPagerDetail.setOrientation(ViewPager2.ORIENTATION_HORIZONTAL);

        thumbnailAdapter = new MemoryThumbnailAdapter((post, position) -> viewPagerDetail.setCurrentItem(position, true));

        rvBottomThumbnails.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        rvBottomThumbnails.setAdapter(thumbnailAdapter);

        viewPagerDetail.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                super.onPageSelected(position);
                updateHeaderAndThumbnail(position);
            }
        });

        btnCloseDetail.setOnClickListener(v -> finish());
        btnShareDetail.setOnClickListener(v -> shareCurrentPost());

        String targetPostId = getIntent().getStringExtra("targetPostId");
        loadPostsFromFirestore(targetPostId);
    }

    private void updateHeaderAndThumbnail(int position) {
        List<FeedPost> currentPosts = adapter.getPosts();
        if (currentPosts != null && position >= 0 && position < currentPosts.size()) {
            FeedPost post = currentPosts.get(position);
            if (post.getTimestamp() != null) {
                tvYearHeader.setText(sdfYear.format(post.getTimestamp().toDate()));
                tvDateHeader.setText(sdfDate.format(post.getTimestamp().toDate()));
            } else {
                tvYearHeader.setText("2026");
                tvDateHeader.setText("Hôm nay");
            }
            thumbnailAdapter.setSelectedPosition(position);
            rvBottomThumbnails.smoothScrollToPosition(position);
        }
    }

    private void shareCurrentPost() {
        List<FeedPost> currentPosts = adapter.getPosts();
        int currentPos = viewPagerDetail.getCurrentItem();
        if (currentPosts != null && currentPos >= 0 && currentPos < currentPosts.size()) {
            FeedPost post = currentPosts.get(currentPos);
            String url = post.isVideo() ? post.getVideoUrl() : post.getImageUrl();
            if (url != null && !url.isEmpty()) {
                Intent sendIntent = new Intent();
                sendIntent.setAction(Intent.ACTION_SEND);
                sendIntent.putExtra(Intent.EXTRA_TEXT, "Xem khoảnh khắc CAMERAREALTIME của mình nhé: " + url);
                sendIntent.setType("text/plain");
                startActivity(Intent.createChooser(sendIntent, "Chia sẻ khoảnh khắc"));
            }
        }
    }

    private void loadPostsFromFirestore(String targetPostId) {
        if (user == null) return;

        // Chỉ tải tất cả ảnh do CHÍNH BẢN THÂN người dùng chụp
        db.collection(Constants.COLLECTION_FEED)
                .whereEqualTo(Constants.FIELD_FEED_USER_ID, user.getUid())
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        List<FeedPost> postList = new ArrayList<>();
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            FeedPost post = doc.toObject(FeedPost.class);
                            if (post != null) {
                                post.setId(doc.getId());
                                postList.add(post);
                            }
                        }
                        // Sắp xếp tăng dần theo thời gian (cũ nhất đến mới nhất) bằng Java
                        java.util.Collections.sort(postList, (a, b) -> {
                            if (a.getTimestamp() == null || b.getTimestamp() == null) return 0;
                            return a.getTimestamp().compareTo(b.getTimestamp());
                        });

                        int selectedPos = 0;
                        if (targetPostId != null) {
                            for (int i = 0; i < postList.size(); i++) {
                                if (targetPostId.equals(postList.get(i).getId())) {
                                    selectedPos = i;
                                    break;
                                }
                            }
                        }

                        adapter.setPosts(postList);
                        thumbnailAdapter.setPosts(postList);

                        if (!postList.isEmpty()) {
                            viewPagerDetail.setCurrentItem(selectedPos, false);
                            updateHeaderAndThumbnail(selectedPos);
                        }
                    }
                });
    }
}
