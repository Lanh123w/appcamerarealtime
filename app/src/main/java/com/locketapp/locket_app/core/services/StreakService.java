package com.locketapp.locket_app.core.services;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.util.AppExecutors;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class StreakService {
    private static StreakService sInstance;
    private final FirebaseFirestore db;
    private final SimpleDateFormat dateFormat = new SimpleDateFormat("yyyy-MM-dd", Locale.US);

    private StreakService() {
        db = FirebaseFirestore.getInstance();
    }

    public static synchronized StreakService getInstance() {
        if (sInstance == null) {
            sInstance = new StreakService();
        }
        return sInstance;
    }

    public void updatePersonalCameraStreak(String uid) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            DocumentReference userRef = db.collection(Constants.COLLECTION_USERS).document(uid);
            userRef.get().addOnSuccessListener(documentSnapshot -> {
                if (!documentSnapshot.exists()) return;

                long count = documentSnapshot.getLong(Constants.FIELD_USER_CAMERA_STREAK_COUNT) != null ?
                        documentSnapshot.getLong(Constants.FIELD_USER_CAMERA_STREAK_COUNT) : 0;
                Timestamp lastPostTimestamp = documentSnapshot.getTimestamp(Constants.FIELD_USER_LAST_CAMERA_POST_DATE);

                long newCount = 1;
                if (lastPostTimestamp != null) {
                    long diffDays = getDaysDifference(lastPostTimestamp.toDate(), new Date());
                    if (diffDays == 1) {
                        newCount = count + 1;
                    } else if (diffDays == 0) {
                        newCount = count > 0 ? count : 1;
                    } else {
                        // Bỏ lỡ quá 1 ngày thì reset lại từ 1
                        newCount = 1;
                    }
                }

                userRef.update(
                        Constants.FIELD_USER_CAMERA_STREAK_COUNT, newCount,
                        Constants.FIELD_USER_LAST_CAMERA_POST_DATE, FieldValue.serverTimestamp()
                );
            });
        });
    }

    public static long getActiveCameraStreakCount(long count, Timestamp lastPostTimestamp) {
        if (lastPostTimestamp == null || count <= 0) return 0;
        Calendar cal1 = Calendar.getInstance();
        cal1.setTime(lastPostTimestamp.toDate());
        cal1.set(Calendar.HOUR_OF_DAY, 0);
        cal1.set(Calendar.MINUTE, 0);
        cal1.set(Calendar.SECOND, 0);
        cal1.set(Calendar.MILLISECOND, 0);

        Calendar cal2 = Calendar.getInstance();
        cal2.setTime(new Date());
        cal2.set(Calendar.HOUR_OF_DAY, 0);
        cal2.set(Calendar.MINUTE, 0);
        cal2.set(Calendar.SECOND, 0);
        cal2.set(Calendar.MILLISECOND, 0);

        long diffDays = (cal2.getTimeInMillis() - cal1.getTimeInMillis()) / (24 * 60 * 60 * 1000);
        
        // Nếu khoảng cách ngày chụp cuối cùng đến hôm nay vượt quá 1 ngày (tức là đã bỏ lỡ 1 ngày) thì chuỗi = 0
        if (diffDays > 1) {
            return 0;
        }
        return count;
    }

    // Calendar days are shared by both participants, regardless of device timezone.
    private static String vietnamDate(String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
        format.setTimeZone(java.util.TimeZone.getTimeZone("Asia/Ho_Chi_Minh"));
        return format.format(new Date());
    }

    public void updateChatStreak(String myUid, String friendId, String chatId) {
        if (myUid == null || friendId == null || chatId == null || myUid.equals(friendId)) return;
        String streakId = myUid.compareTo(friendId) < 0 ? myUid + "_" + friendId : friendId + "_" + myUid;
        DocumentReference ref = db.collection(Constants.COLLECTION_STREAKS).document(streakId);
        String today = vietnamDate("yyyy-MM-dd");
        db.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot doc = transaction.get(ref);
            Long storedCount = doc.getLong(Constants.FIELD_STREAK_COUNT);
            StreakPolicy.Result result = StreakPolicy.onMessage(storedCount == null ? 0 : storedCount,
                    Boolean.TRUE.equals(doc.getBoolean(Constants.FIELD_STREAK_IS_ACTIVE)),
                    doc.getString(Constants.FIELD_STREAK_LAST_INTERACTION_DATE), today,
                    (List<String>) doc.get(Constants.FIELD_STREAK_INTERACTED_TODAY), myUid, friendId);
            Map<String, Object> data = new HashMap<>();
            data.put(Constants.FIELD_STREAK_COUNT, result.count);
            data.put(Constants.FIELD_STREAK_IS_ACTIVE, result.active);
            data.put(Constants.FIELD_STREAK_UIDS, Arrays.asList(myUid, friendId));
            data.put(Constants.FIELD_STREAK_INTERACTED_TODAY, result.participants);
            data.put(Constants.FIELD_STREAK_LAST_INTERACTION, FieldValue.serverTimestamp());
            data.put(Constants.FIELD_STREAK_LAST_INTERACTION_DATE, today);
            transaction.set(ref, data, com.google.firebase.firestore.SetOptions.merge());
            if (result.expired) {
                Map<String, Object> message = new HashMap<>();
                message.put(Constants.FIELD_MSG_SENDER_ID, "SYSTEM");
                message.put("createdBy", myUid);
                message.put(Constants.FIELD_MSG_TEXT, "Chuỗi đã tắt. Nhấn để thắp lại 🔥");
                message.put(Constants.FIELD_MSG_TYPE, "streak_off");
                message.put(Constants.FIELD_MSG_CREATED_AT, FieldValue.serverTimestamp());
                transaction.set(db.collection(Constants.COLLECTION_CHATS).document(chatId)
                        .collection(Constants.COLLECTION_MESSAGES).document(), message);
            }
            return null;
        }).addOnFailureListener(e -> android.util.Log.e("StreakService", "Could not update streak", e));
    }

    public interface OnRelightCallback {
        void onSuccess(long relightsLeft);
        void onError(String message);
    }

    public void relightChatStreak(String myUid, String friendId, String chatId) {
        relightChatStreak(myUid, friendId, chatId, null);
    }

    public void relightChatStreak(String myUid, String friendId, String chatId, OnRelightCallback callback) {
        if (myUid == null || friendId == null || chatId == null) {
            if (callback != null) callback.onError("Cuộc trò chuyện chưa sẵn sàng.");
            return;
        }
        String streakId = myUid.compareTo(friendId) < 0 ? myUid + "_" + friendId : friendId + "_" + myUid;
        DocumentReference ref = db.collection(Constants.COLLECTION_STREAKS).document(streakId);
        String month = vietnamDate("yyyy-MM");
        db.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot doc = transaction.get(ref);
            Long count = doc.getLong(Constants.FIELD_STREAK_COUNT);
            Long saved = doc.getLong(Constants.FIELD_STREAK_RELIGHT_COUNT_MONTH);
            long left = StreakPolicy.remainingAfterRelight(doc.exists(), count == null ? 0 : count,
                    Boolean.TRUE.equals(doc.getBoolean(Constants.FIELD_STREAK_IS_ACTIVE)),
                    doc.getString(Constants.FIELD_STREAK_LAST_RELIGHT_MONTH), saved == null ? 0 : saved, month);
            Map<String, Object> updates = new HashMap<>();
            updates.put(Constants.FIELD_STREAK_IS_ACTIVE, true);
            String today = vietnamDate("yyyy-MM-dd");
            if (!today.equals(doc.getString(Constants.FIELD_STREAK_LAST_INTERACTION_DATE))) {
                updates.put(Constants.FIELD_STREAK_LAST_INTERACTION_DATE, today);
                updates.put(Constants.FIELD_STREAK_INTERACTED_TODAY, new ArrayList<String>());
            }
            updates.put(Constants.FIELD_STREAK_RELIGHT_COUNT_MONTH, 5 - left);
            updates.put(Constants.FIELD_STREAK_LAST_RELIGHT_MONTH, month);
            transaction.update(ref, updates);
            return left;
        }).addOnSuccessListener(left -> {
            sendSystemMessage(chatId, "🔥 Chuỗi đã được thắp lại! Còn " + left + "/5 lần trong tháng.", "streak_relit");
            if (callback != null) callback.onSuccess(left);
        }).addOnFailureListener(e -> {
            if (callback != null) callback.onError(e.getMessage() != null ? e.getMessage() : "Không thể thắp lại chuỗi.");
        });
    }

    private void checkMilestones(String chatId, int count) {
        List<Integer> milestones = Arrays.asList(3, 10, 30, 60, 100, 200, 365, 400);
        if (milestones.contains(count)) {
            sendSystemMessage(chatId, "🔥 Cột mốc tuyệt vời! Đã đạt chuỗi " + count + " ngày nhắn tin liên tục!", "milestone");
        }
    }

    public static String getStreakFireEmoji(long count) {
        return "🔥 " + count;
    }

    public static String getStreakColorHex(long count) {
        if (count >= 400) return "#FF1744";
        if (count >= 365) return "#FF3D00";
        if (count >= 200) return "#FF6D00";
        if (count >= 100) return "#FF9100";
        if (count >= 60)  return "#FFA000";
        if (count >= 30)  return "#FFC107";
        if (count >= 10)  return "#FFCA28";
        if (count >= 3)   return "#FFE082";
        return "#FFFFFF";
    }

    private void sendSystemMessage(String chatId, String text, String type) {
        Map<String, Object> msg = new HashMap<>();
        msg.put(Constants.FIELD_MSG_SENDER_ID, "SYSTEM");
        msg.put("createdBy", com.google.firebase.auth.FirebaseAuth.getInstance().getUid());
        msg.put(Constants.FIELD_MSG_TEXT, text);
        msg.put(Constants.FIELD_MSG_TYPE, type);
        msg.put(Constants.FIELD_MSG_CREATED_AT, FieldValue.serverTimestamp());
        db.collection(Constants.COLLECTION_CHATS).document(chatId)
                .collection(Constants.COLLECTION_MESSAGES).add(msg);
    }

    private long getDaysDifferenceFromDateString(String dateStr1, String dateStr2) {
        if (dateStr1 == null || dateStr2 == null) return 1;
        try {
            Date d1 = dateFormat.parse(dateStr1);
            Date d2 = dateFormat.parse(dateStr2);
            if (d1 != null && d2 != null) {
                return getDaysDifference(d1, d2);
            }
        } catch (Exception ignored) {}
        return 1;
    }

    private long getDaysDifference(Date date1, Date date2) {
        Calendar cal1 = Calendar.getInstance();
        cal1.setTime(date1);
        cal1.set(Calendar.HOUR_OF_DAY, 0);
        cal1.set(Calendar.MINUTE, 0);
        cal1.set(Calendar.SECOND, 0);
        cal1.set(Calendar.MILLISECOND, 0);

        Calendar cal2 = Calendar.getInstance();
        cal2.setTime(date2);
        cal2.set(Calendar.HOUR_OF_DAY, 0);
        cal2.set(Calendar.MINUTE, 0);
        cal2.set(Calendar.SECOND, 0);
        cal2.set(Calendar.MILLISECOND, 0);

        return (cal2.getTimeInMillis() - cal1.getTimeInMillis()) / (24 * 60 * 60 * 1000);
    }
}
