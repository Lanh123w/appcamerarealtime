package com.locketapp.locket_app.features.feed;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.StreakService;
import com.locketapp.locket_app.data.model.FeedPost;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.databinding.FragmentMemoriesBinding;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MemoriesFragment extends Fragment {
    private FragmentMemoriesBinding binding;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentMemoriesBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        loadHeaderAvatar();
        loadMemories();
    }

    private void loadHeaderAvatar() {
        if (user == null) return;
        db.collection(Constants.COLLECTION_USERS).document(user.getUid()).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot != null && snapshot.exists()) {
                        UserModel u = snapshot.toObject(UserModel.class);
                        if (u != null && u.getAvatarUrl() != null && !u.getAvatarUrl().isEmpty() && binding != null) {
                            Glide.with(requireContext()).load(u.getAvatarUrl()).into(binding.ivHeaderAvatar);
                        }
                    }
                });
    }

    private void loadMemories() {
        if (user == null) return;

        // Tải ảnh chính bản thân người dùng đã chụp để đưa lên Lịch Kỷ Niệm
        db.collection(Constants.COLLECTION_FEED)
                .whereEqualTo(Constants.FIELD_FEED_USER_ID, user.getUid())
                .addSnapshotListener((querySnapshot, error) -> {
                    List<FeedPost> myPosts = new ArrayList<>();
                    if (querySnapshot != null) {
                        for (com.google.firebase.firestore.DocumentSnapshot doc : querySnapshot.getDocuments()) {
                            FeedPost post = doc.toObject(FeedPost.class);
                            if (post != null) {
                                post.setId(doc.getId());
                                myPosts.add(post);
                            }
                        }
                        java.util.Collections.sort(myPosts, (a, b) -> {
                            if (a.getTimestamp() == null || b.getTimestamp() == null) return 0;
                            return b.getTimestamp().compareTo(a.getTimestamp());
                        });
                    }
                    if (binding != null) {
                        binding.tvPhotosStat.setText("💛 " + myPosts.size() + " Khoảnh khắc");
                    }
                    // Luôn luôn dựng sẵn khung lịch 6 tháng bất kể có ảnh hay chưa
                    processAndDisplayMemories(myPosts);
                });

        db.collection(Constants.COLLECTION_USERS).document(user.getUid()).get()
                .addOnSuccessListener(userDoc -> {
                    long cameraStreak = 0;
                    if (userDoc.exists() && userDoc.contains(Constants.FIELD_USER_CAMERA_STREAK_COUNT)) {
                        Long val = userDoc.getLong(Constants.FIELD_USER_CAMERA_STREAK_COUNT);
                        com.google.firebase.Timestamp lastPost = userDoc.getTimestamp(Constants.FIELD_USER_LAST_CAMERA_POST_DATE);
                        cameraStreak = StreakService.getActiveCameraStreakCount(val != null ? val : 0, lastPost);
                    }
                    final long personalStreak = cameraStreak;

                    db.collection(Constants.COLLECTION_STREAKS)
                            .whereArrayContains(Constants.FIELD_STREAK_UIDS, user.getUid())
                            .get()
                            .addOnSuccessListener(snap -> {
                                long chatStreakTotal = 0;
                                for (com.google.firebase.firestore.DocumentSnapshot doc : snap.getDocuments()) {
                                    if (Boolean.TRUE.equals(doc.getBoolean(Constants.FIELD_STREAK_IS_ACTIVE))) {
                                        Long count = doc.getLong(Constants.FIELD_STREAK_COUNT);
                                        if (count != null) chatStreakTotal += count;
                                    }
                                }
                                long totalStreak = personalStreak + chatStreakTotal;
                                if (binding != null) {
                                    binding.tvStreakStat.setText("🔥 " + totalStreak + "d chuỗi");
                                }
                            })
                            .addOnFailureListener(e -> {
                                if (binding != null) {
                                    binding.tvStreakStat.setText("🔥 " + personalStreak + "d chuỗi");
                                }
                            });
                });
    }

    private void processAndDisplayMemories(List<FeedPost> allPosts) {
        Map<String, FeedPost> dateMap = new HashMap<>();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

        for (FeedPost post : allPosts) {
            if (post.getTimestamp() != null) {
                String key = sdf.format(post.getTimestamp().toDate());
                dateMap.put(key, post); // Ghi đè liên tục để giữ lại bức ảnh chụp ĐẦU TIÊN (sớm nhất) trong ngày
            }
        }

        Calendar todayCal = Calendar.getInstance();
        String todayKey = sdf.format(todayCal.getTime());

        List<MonthCardAdapter.MonthCardItem> monthCards = new ArrayList<>();

        for (int m = 0; m < 6; m++) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.MONTH, -m);
            cal.set(Calendar.DAY_OF_MONTH, 1);

            int monthIndex = cal.get(Calendar.MONTH) + 1;
            int year = cal.get(Calendar.YEAR);
            String monthTitle = "tháng " + monthIndex + " " + year;

            int firstDayOfWeek = cal.get(Calendar.DAY_OF_WEEK) - 1;
            int maxDaysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

            List<CalendarDayAdapter.CalendarDayItem> dayItems = new ArrayList<>();

            for (int i = 0; i < firstDayOfWeek; i++) {
                dayItems.add(new CalendarDayAdapter.CalendarDayItem("", null, false, true));
            }

            for (int day = 1; day <= maxDaysInMonth; day++) {
                cal.set(Calendar.DAY_OF_MONTH, day);
                String dayKey = sdf.format(cal.getTime());

                boolean isToday = dayKey.equals(todayKey);
                FeedPost postForDay = dateMap.get(dayKey);

                dayItems.add(new CalendarDayAdapter.CalendarDayItem(dayKey, postForDay, isToday, false));
            }

            monthCards.add(new MonthCardAdapter.MonthCardItem(monthTitle, dayItems));
        }

        if (binding != null) {
            MonthCardAdapter adapter = new MonthCardAdapter(monthCards, post -> {
                if (post != null) {
                    Intent intent = new Intent(requireContext(), MemoryDetailActivity.class);
                    // Không truyền nguyên đối tượng phức tạp qua Intent (tránh TransactionTooLargeException)
                    // Thay vào đó truyền ID bài đăng cụ thể để PhotoViewerActivity tự load an toàn
                    if (post.getId() != null) {
                        intent.putExtra("targetPostId", post.getId());
                    }
                    startActivity(intent);
                } else {
                    if (getActivity() instanceof com.locketapp.locket_app.MainActivity) {
                        ((com.locketapp.locket_app.MainActivity) getActivity()).findViewById(R.id.dockHome).performClick();
                    }
                }
            });
            binding.rvMonthCards.setAdapter(adapter);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
