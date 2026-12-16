package com.locketapp.locket_app.core.services;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.util.AppExecutors;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public class FriendLinkService {
    private static FriendLinkService sInstance;
    private final FirebaseFirestore db;
    private final com.google.firebase.auth.FirebaseAuth auth;

    private FriendLinkService() {
        this(FirebaseFirestore.getInstance(),com.google.firebase.auth.FirebaseAuth.getInstance());
    }

    FriendLinkService(FirebaseFirestore firestore,com.google.firebase.auth.FirebaseAuth firebaseAuth) { db = firestore; auth = firebaseAuth; }

    public static synchronized FriendLinkService getInstance() {
        if (sInstance == null) {
            sInstance = new FriendLinkService();
        }
        return sInstance;
    }

    public Task<String> generateFriendCode() {
        TaskCompletionSource<String> tcs = new TaskCompletionSource<>();
        checkAndGenerate(tcs, 0);
        return tcs.getTask();
    }

    private void checkAndGenerate(TaskCompletionSource<String> tcs, int attempt) {
        if (attempt >= 10) {
            String millis = String.valueOf(System.currentTimeMillis());
            String fallback = "C" + (millis.length() > 7 ? millis.substring(7) : millis);
            tcs.setResult(fallback);
            return;
        }
        String code = generateRandom8Char();
        db.collection(Constants.COLLECTION_USERS)
                .whereEqualTo(Constants.FIELD_USER_FRIEND_LINK_CODE, code)
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful() && task.getResult() != null && task.getResult().isEmpty()) {
                        tcs.setResult(code);
                    } else {
                        checkAndGenerate(tcs, attempt + 1);
                    }
                });
    }

    private String generateRandom8Char() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        Random rnd = new Random();
        StringBuilder sb = new StringBuilder(8);
        for (int i = 0; i < 8; i++) {
            sb.append(chars.charAt(rnd.nextInt(chars.length())));
        }
        return sb.toString();
    }

    private enum Action { SEND, ACCEPT, REJECT, CANCEL, FOLLOW, UNFOLLOW, UNFRIEND }
    private java.util.List<String> list(DocumentSnapshot doc, String field) {
        java.util.List<String> value = (java.util.List<String>) doc.get(field);
        return value == null ? java.util.Collections.emptyList() : value;
    }
    private Task<String> change(String me, String other, Action action) {
        if (me == null || other == null || me.equals(other) || !me.equals(auth.getUid()))
            return com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("Thao tác không hợp lệ."));
        DocumentReference mine = db.collection(Constants.COLLECTION_USERS).document(me);
        DocumentReference theirs = db.collection(Constants.COLLECTION_USERS).document(other);
        return db.runTransaction(transaction -> {
            DocumentSnapshot a = transaction.get(mine), b = transaction.get(theirs);
            if (!a.exists() || !b.exists()) throw new IllegalArgumentException("Tài khoản không còn tồn tại.");
            if (list(a,"blockedUsers").contains(other) || list(b,"blockedUsers").contains(me))
                throw new IllegalArgumentException("Không thể thực hiện vì tài khoản đã bị chặn.");
            Map<String,Object> x = new HashMap<>(), y = new HashMap<>();
            String result;
            switch (action) {
                case SEND:
                    if (list(a,"friends").contains(other) && list(b,"friends").contains(me)) return "Hai bạn đã là bạn bè.";
                    if (list(b,"friendRequestsSent").contains(me)) throw new IllegalArgumentException("Bạn đã nhận lời mời từ người này. Hãy chọn Chấp nhận.");
                    x.put("friendRequestsSent",FieldValue.arrayUnion(other)); y.put("friendRequestsReceived",FieldValue.arrayUnion(me));
                    x.put("following",FieldValue.arrayUnion(other)); y.put("followers",FieldValue.arrayUnion(me));
                    x.put("rejectedRequests",FieldValue.arrayRemove(other)); y.put("rejectedRequests",FieldValue.arrayRemove(me));
                    result = "Đã gửi lời mời kết bạn."; break;
                case ACCEPT:
                    if (!list(b,"friendRequestsSent").contains(me)
                        && !(list(a,"friends").contains(other) && list(b,"friends").contains(me)))
                        throw new IllegalArgumentException("Lời mời đã bị hủy hoặc không còn tồn tại.");
                    x.put("friends",FieldValue.arrayUnion(other)); y.put("friends",FieldValue.arrayUnion(me));
                    x.put("following",FieldValue.arrayUnion(other)); y.put("following",FieldValue.arrayUnion(me));
                    x.put("followers",FieldValue.arrayUnion(other)); y.put("followers",FieldValue.arrayUnion(me));
                    for (String field : new String[]{"friendRequestsSent","friendRequestsReceived","rejectedRequests"}) {
                        x.put(field,FieldValue.arrayRemove(other)); y.put(field,FieldValue.arrayRemove(me));
                    }
                    result = "Đã chấp nhận lời mời kết bạn."; break;
                case REJECT:
                    x.put("friendRequestsReceived",FieldValue.arrayRemove(other)); y.put("friendRequestsSent",FieldValue.arrayRemove(me));
                    x.put("rejectedRequests",FieldValue.arrayRemove(other)); result = "Đã xóa lời mời."; break;
                case CANCEL:
                    x.put("friendRequestsSent",FieldValue.arrayRemove(other)); y.put("friendRequestsReceived",FieldValue.arrayRemove(me));
                    result = "Đã hủy lời mời đã gửi."; break;
                case FOLLOW:
                    x.put("following",FieldValue.arrayUnion(other)); y.put("followers",FieldValue.arrayUnion(me));
                    result = "Đã theo dõi."; break;
                case UNFOLLOW:
                    x.put("following",FieldValue.arrayRemove(other)); y.put("followers",FieldValue.arrayRemove(me));
                    result = "Đã bỏ theo dõi."; break;
                default:
                    for (String field : new String[]{"friends","following","followers","friendRequestsSent","friendRequestsReceived"}) {
                        x.put(field,FieldValue.arrayRemove(other)); y.put(field,FieldValue.arrayRemove(me));
                    }
                    result = "Đã hủy kết bạn.";
            }
            transaction.update(mine,x); transaction.update(theirs,y);
            return result;
        });
    }
    public Task<String> sendFriendRequest(String me,String other) { return change(me,other,Action.SEND); }
    public Task<String> followUser(String me,String other) { return change(me,other,Action.FOLLOW); }
    public Task<String> unfollowUser(String me,String other) { return change(me,other,Action.UNFOLLOW); }
    public Task<Void> cancelSentRequest(String me,String other) { return change(me,other,Action.CANCEL).continueWith(t -> { if(!t.isSuccessful()) throw t.getException(); return null; }); }
    public Task<Void> acceptFriendRequest(String me,String other) { return change(me,other,Action.ACCEPT).continueWith(t -> { if(!t.isSuccessful()) throw t.getException(); return null; }); }
    public Task<Void> rejectFriendRequest(String me,String other) { return change(me,other,Action.REJECT).continueWith(t -> { if(!t.isSuccessful()) throw t.getException(); return null; }); }
    public Task<String> unfriend(String me,String other) { return change(me,other,Action.UNFRIEND); }
    public Task<String> addFriendByCode(String me,String code) {
        return db.collection(Constants.COLLECTION_USERS).whereEqualTo(Constants.FIELD_USER_FRIEND_LINK_CODE,code.trim().toUpperCase(java.util.Locale.ROOT)).get()
            .continueWithTask(t -> {
                if(!t.isSuccessful()) return com.google.android.gms.tasks.Tasks.forException(t.getException());
                if(t.getResult().isEmpty()) return com.google.android.gms.tasks.Tasks.forException(new IllegalArgumentException("Không tìm thấy mã kết bạn này."));
                return sendFriendRequest(me,t.getResult().getDocuments().get(0).getId());
            });
    }
    public void ensureDirectChat(String me,String other) {
        DirectChatService.getOrCreate(me,other).addOnFailureListener(error -> android.util.Log.w("DirectChat","Cannot prepare chat",error));
    }
}