package com.locketapp.locket_app.core.services;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DirectChatService {
    private DirectChatService() {}
    public static String pairId(String first, String second) {
        try {
            String pair = first.compareTo(second) < 0 ? first + "\u0000" + second : second + "\u0000" + first;
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(pair.getBytes(StandardCharsets.UTF_8));
            StringBuilder id = new StringBuilder("direct_");
            for (byte part : hash) id.append(String.format(java.util.Locale.ROOT, "%02x", part & 0xff));
            return id.toString();
        } catch (Exception error) { throw new IllegalStateException(error); }
    }
    public static Task<String> getOrCreate(String me, String other) {
        return getOrCreate(FirebaseFirestore.getInstance(),FirebaseAuth.getInstance(),me,other);
    }
    static Task<String> getOrCreate(FirebaseFirestore db,FirebaseAuth auth,String me,String other) {
        if (me == null || other == null || me.equals(other) || !me.equals(auth.getUid()))
            return Tasks.forException(new IllegalArgumentException("Không thể mở cuộc trò chuyện này."));
        return db.collection(Constants.COLLECTION_USERS).document(me).get().continueWithTask(own -> {
            if (!own.isSuccessful()) return Tasks.forException(own.getException());
            return db.collection(Constants.COLLECTION_USERS).document(other).get().continueWithTask(peer -> {
                if (!peer.isSuccessful()) return Tasks.forException(peer.getException());
                if (!peer.getResult().exists()) return Tasks.forException(new IllegalArgumentException("Tài khoản không còn tồn tại."));
                List<String> blocked = (List<String>) own.getResult().get("blockedUsers");
                List<String> peerBlocked = (List<String>) peer.getResult().get("blockedUsers");
                if (RelationshipPolicy.contains(blocked, other) || RelationshipPolicy.contains(peerBlocked, me))
                    return Tasks.forException(new IllegalArgumentException("Không thể nhắn tin hoặc gọi vì tài khoản đã bị chặn."));
                return db.collection(Constants.COLLECTION_CHATS).whereArrayContains(Constants.FIELD_CHAT_PARTICIPANTS, me).get()
                    .continueWithTask(chats -> {
                        if (!chats.isSuccessful()) return Tasks.forException(chats.getException());
                        String existing = null;
                        for (DocumentSnapshot chat : chats.getResult()) {
                            List<String> participants = (List<String>) chat.get(Constants.FIELD_CHAT_PARTICIPANTS);
                            if (participants != null && participants.size() == 2 && participants.contains(other) && !Boolean.TRUE.equals(chat.getBoolean("isGroup"))) {
                                if (existing == null || chat.getId().compareTo(existing) < 0) existing = chat.getId();
                            }
                        }
                        if (existing != null) return Tasks.forResult(existing);
                        String id = pairId(me, other);
                        return db.runTransaction(transaction -> {
                            com.google.firebase.firestore.DocumentReference ref = db.collection(Constants.COLLECTION_CHATS).document(id);
                            if (!transaction.get(ref).exists()) {
                                Map<String, Object> data = new HashMap<>();
                                data.put(Constants.FIELD_CHAT_PARTICIPANTS, Arrays.asList(me, other));
                                data.put(Constants.FIELD_CHAT_OTHER_USER_NAME, peer.getResult().getString(Constants.FIELD_USER_DISPLAY_NAME));
                                data.put(Constants.FIELD_CHAT_LAST_MESSAGE, "");
                                data.put(Constants.FIELD_CHAT_LAST_SENDER_ID, "");
                                data.put(Constants.FIELD_CHAT_CREATED_AT, FieldValue.serverTimestamp());
                                data.put(Constants.FIELD_CHAT_LAST_TIMESTAMP, FieldValue.serverTimestamp());
                                data.put("isGroup", false);
                                transaction.set(ref, data);
                            }
                            return id;
                        });
                    });
            });
        });
    }
}
