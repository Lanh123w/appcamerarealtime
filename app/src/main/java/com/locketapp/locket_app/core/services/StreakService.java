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

    public void updateChatStreak(String myUid, String friendId, String chatId) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            String streakId = myUid.compareTo(friendId) < 0 ? myUid + "_" + friendId : friendId + "_" + myUid;
            DocumentReference streakRef = db.collection(Constants.COLLECTION_STREAKS).document(streakId);
            String today = dateFormat.format(new Date());

            streakRef.get().addOnSuccessListener(doc -> {
                if (!doc.exists()) {
                    Map<String, Object> data = new HashMap<>();
                    data.put(Constants.FIELD_STREAK_COUNT, 0);
                    data.put(Constants.FIELD_STREAK_IS_ACTIVE, true);
                    data.put(Constants.FIELD_STREAK_UIDS, Arrays.asList(myUid, friendId));
                    data.put(Constants.FIELD_STREAK_INTERACTED_TODAY, Arrays.asList(myUid));
                    data.put(Constants.FIELD_STREAK_LAST_INTERACTION, FieldValue.serverTimestamp());
                    data.put(Constants.FIELD_STREAK_LAST_INTERACTION_DATE, today);
                    streakRef.set(data);
                } else {
                    long count = doc.getLong(Constants.FIELD_STREAK_COUNT) != null ? doc.getLong(Constants.FIELD_STREAK_COUNT) : 0;
                    boolean isActive = Boolean.TRUE.equals(doc.getBoolean(Constants.FIELD_STREAK_IS_ACTIVE));
                    List<String> interactedToday = (List<String>) doc.get(Constants.FIELD_STREAK_INTERACTED_TODAY);
                    if (interactedToday == null) interactedToday = new ArrayList<>();
                    else interactedToday = new ArrayList<>(interactedToday);
                    
                    String lastDate = doc.getString(Constants.FIELD_STREAK_LAST_INTERACTION_DATE);

                    Map<String, Object> updates = new HashMap<>();

                    if (!today.equals(lastDate)) {
                        long diffDays = getDaysDifferenceFromDateString(lastDate, today);
                        if (diffDays == 1) {
                            // Bước sang ngày kế tiếp (VD: hôm qua nhắn, hôm nay nhắn)
                            if (interactedToday.size() < 2) {
                                // Ngày hôm qua không đủ 2 người nhắn tin -> Chuỗi tắt và reset về 0
                                count = 0;
                                isActive = false;
                                sendSystemMessage(chatId, "Chuỗi nhắn tin đã tắt 🔥. Bấm vào đây để thắp lại!", "streak_off");
                            }
                            interactedToday = new ArrayList<>(Arrays.asList(myUid));
                        } else if (diffDays > 1) {
                            // Đã bỏ lỡ từ 2 ngày trở lên -> Reset chuỗi về 0
                            count = 0;
                            isActive = false;
                            sendSystemMessage(chatId, "Chuỗi nhắn tin đã tắt 🔥. Bấm vào đây để thắp lại!", "streak_off");
                            interactedToday = new ArrayList<>(Arrays.asList(myUid));
                        } else {
                            interactedToday = new ArrayList<>(Arrays.asList(myUid));
                        }
                    } else {
                        // Nhắn trong cùng ngày
                        if (!interactedToday.contains(myUid)) {
                            interactedToday.add(myUid);
                        }
                        if (interactedToday.size() == 2) {
                            if (!isActive || count == 0) {
                                count = 1;
                                isActive = true;
                            } else {
                                // Chỉ tăng +1 chuỗi khi cả 2 đã nhắn tin trong ngày hôm nay lần đầu
                                count++;
                            }
                            checkMilestones(chatId, (int) count);
                        }
                    }

                    updates.put(Constants.FIELD_STREAK_COUNT, count);
                    updates.put(Constants.FIELD_STREAK_IS_ACTIVE, isActive && count > 0);
                    updates.put(Constants.FIELD_STREAK_INTERACTED_TODAY, interactedToday);
                    updates.put(Constants.FIELD_STREAK_LAST_INTERACTION, FieldValue.serverTimestamp());
                    updates.put(Constants.FIELD_STREAK_LAST_INTERACTION_DATE, today);
                    streakRef.update(updates);
                }
            });
        });
    }

    public interface OnRelightCallback {
        void onSuccess(long relightsLeft);
        void onError(String message);
    }

    public void relightChatStreak(String myUid, String friendId, String chatId) {
        relightChatStreak(myUid, friendId, chatId, null);
    }

    public void relightChatStreak(String myUid, String friendId, String chatId, OnRelightCallback callback) {
        AppExecutors.getInstance().diskIO().execute(() -> {
            String streakId = myUid.compareTo(friendId) < 0 ? myUid + "_" + friendId : friendId + "_" + myUid;
            DocumentReference streakRef = db.collection(Constants.COLLECTION_STREAKS).document(streakId);
            String today = dateFormat.format(new Date());
            String currentMonth = new SimpleDateFormat("yyyy-MM", Locale.US).format(new Date());

            streakRef.get().addOnSuccessListener(doc -> {
                if (doc.exists()) {
                    long count = doc.getLong(Constants.FIELD_STREAK_COUNT) != null ? doc.getLong(Constants.FIELD_STREAK_COUNT) : 0;
                    String lastRelightMonth = doc.getString(Constants.FIELD_STREAK_LAST_RELIGHT_MONTH);
                    long relightCount = doc.getLong(Constants.FIELD_STREAK_RELIGHT_COUNT_MONTH) != null ? doc.getLong(Constants.FIELD_STREAK_RELIGHT_COUNT_MONTH) : 0;

                    if (!currentMonth.equals(lastRelightMonth)) {
                        relightCount = 0; // Reset số lần thắp lại khi sang tháng mới
                    }

                    if (relightCount >= 5) {
                        if (callback != null) callback.onError("Bạn đã hết 5 lần thắp lại chuỗi trong tháng này!");
                        return;
                    }

                    relightCount++;
                    long newCount = count > 0 ? count : 1;

                    Map<String, Object> updates = new HashMap<>();
                    updates.put(Constants.FIELD_STREAK_IS_ACTIVE, true);
                    updates.put(Constants.FIELD_STREAK_COUNT, newCount);
                    updates.put(Constants.FIELD_STREAK_INTERACTED_TODAY, Arrays.asList(myUid));
                    updates.put(Constants.FIELD_STREAK_LAST_INTERACTION, FieldValue.serverTimestamp());
                    updates.put(Constants.FIELD_STREAK_LAST_INTERACTION_DATE, today);
                    updates.put(Constants.FIELD_STREAK_RELIGHT_COUNT_MONTH, relightCount);
                    updates.put(Constants.FIELD_STREAK_LAST_RELIGHT_MONTH, currentMonth);

                    long finalRelightsLeft = 5 - relightCount;
                    streakRef.update(updates).addOnSuccessListener(aVoid -> {
                        sendSystemMessage(chatId, "🔥 Chuỗi đã được thắp lại thành công! (Còn " + finalRelightsLeft + "/5 lần trong tháng này)", "streak_relit");
                        if (callback != null) callback.onSuccess(finalRelightsLeft);
                    }).addOnFailureListener(e -> {
                        if (callback != null) callback.onError("Lỗi khi thắp lại chuỗi: " + e.getMessage());
                    });
                } else {
                    if (callback != null) callback.onError("Không tìm thấy dữ liệu chuỗi.");
                }
            });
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
