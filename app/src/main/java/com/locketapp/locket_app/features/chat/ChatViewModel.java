package com.locketapp.locket_app.features.chat;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.EncryptionService;
import com.locketapp.locket_app.core.services.StreakService;
import com.locketapp.locket_app.data.model.Message;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ChatViewModel extends ViewModel {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final MutableLiveData<List<Message>> messages = new MutableLiveData<>();
    private final MutableLiveData<String> typingUser = new MutableLiveData<>();
    private final MutableLiveData<Long> streakCount = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isStreakActive = new MutableLiveData<>();
    private final MutableLiveData<com.locketapp.locket_app.data.model.ChatRoom> chatData = new MutableLiveData<>();
    
    private ListenerRegistration messageListener;
    private ListenerRegistration chatListener;
    private ListenerRegistration streakListener;
    
    private boolean foreground;
    private com.google.firebase.Timestamp clearedBefore;
    private final java.util.Set<String> pendingSeen = new java.util.HashSet<>();
    private final java.util.Map<String, Message> older = new java.util.LinkedHashMap<>();
    private List<Message> recent = new ArrayList<>();
    private DocumentSnapshot historyCursor;
    private boolean loadingOlder, historyEnded;
    private final MutableLiveData<String> errors = new MutableLiveData<>();
    public LiveData<String> getErrors() { return errors; }
    public void setActive(boolean value) {
        boolean entering = value && !foreground;
        foreground = value;
        if(value) {
            markAsSeen();
            if(entering && currentChatId != null && myUid != null) db.collection(Constants.COLLECTION_CHATS).document(currentChatId)
                .update("unreadBy",FieldValue.arrayRemove(myUid),"unreadCountMap." + myUid,0);
        } else setTyping(false);
    }
    private String currentChatId;
    private String myUid;
    private String friendId;

    public ChatViewModel() {
        myUid = FirebaseAuth.getInstance().getUid();
    }

    public void init(String chatId, String friendId) {
        if (chatId == null || friendId == null || myUid == null) return;
        if (chatId.equals(currentChatId) && messageListener != null) return;
        if (messageListener != null) messageListener.remove();
        if (chatListener != null) chatListener.remove();
        if (streakListener != null) streakListener.remove();
        older.clear(); pendingSeen.clear(); recent.clear(); historyCursor = null; historyEnded = false;
        this.currentChatId = chatId;
        this.friendId = friendId;
        startListening();
        markAsSeen();
    }

    private void startListening() {
        if (currentChatId == null) return;

        messageListener = db.collection(Constants.COLLECTION_CHATS)
                .document(currentChatId)
                .collection(Constants.COLLECTION_MESSAGES)
                .orderBy(Constants.FIELD_MSG_CREATED_AT, Query.Direction.DESCENDING)
                .limit(100)
                .addSnapshotListener((value, error) -> {
                    if (error != null) { errors.setValue("Không thể tải tin nhắn. Kiểm tra kết nối."); return; }
                    if (value != null) {
                        if (historyCursor == null && !value.isEmpty()) historyCursor = value.getDocuments().get(value.size() - 1);
                        List<Message> list = new ArrayList<>();
                        for (DocumentSnapshot doc : value.getDocuments()) {
                            Message msg = doc.toObject(Message.class);
                            if (msg != null) {
                                // Logic: Chỉ lấy tin không nằm trong danh sách đã xóa bởi chính mình
                                if (msg.getDeletedBy() != null && msg.getDeletedBy().contains(myUid)) {
                                    continue;
                                }
                                msg.setId(doc.getId());
                                if (!"SYSTEM".equals(msg.getSenderId()) && !"audio".equals(msg.getType())) {
                                    msg.setText(EncryptionService.getInstance().decrypt(msg.getText()));
                                }
                                list.add(msg);
                            }
                        }
                        recent = list; publishMessages();
                        markAsSeen();
                    }
                });

        chatListener = db.collection(Constants.COLLECTION_CHATS)
                .document(currentChatId)
                .addSnapshotListener((value, error) -> {
                    if (value != null && value.exists()) {
                        com.google.firebase.Timestamp cutoff = value.getTimestamp("clearedAtMap." + myUid);
                        if(!java.util.Objects.equals(clearedBefore,cutoff)) { clearedBefore = cutoff; publishMessages(); markAsSeen(); }
                        typingUser.setValue(value.getString(Constants.FIELD_CHAT_CURRENT_TYPING));
                        chatData.setValue(value.toObject(com.locketapp.locket_app.data.model.ChatRoom.class));
                        List<String> unread = (List<String>) value.get("unreadBy");
                        if (foreground && unread != null && unread.contains(myUid)) value.getReference()
                            .update("unreadBy", FieldValue.arrayRemove(myUid), "unreadCountMap." + myUid, 0);
                    }
                });

        String streakId = myUid.compareTo(friendId) < 0 ? myUid + "_" + friendId : friendId + "_" + myUid;
        streakListener = db.collection(Constants.COLLECTION_STREAKS)
                .document(streakId)
                .addSnapshotListener((value, error) -> {
                    if (value != null && value.exists()) {
                        streakCount.setValue(value.getLong(Constants.FIELD_STREAK_COUNT));
                        isStreakActive.setValue(value.getBoolean(Constants.FIELD_STREAK_IS_ACTIVE));
                    }
                });
    }

    public com.google.android.gms.tasks.Task<Void> sendMessage(String text) {
        if (text == null || text.trim().isEmpty() || currentChatId == null || myUid == null)
            return com.google.android.gms.tasks.Tasks.forException(new IllegalStateException("Cuộc trò chuyện chưa sẵn sàng."));
        Map<String,Object> msg = new HashMap<>();
        String encrypted = EncryptionService.getInstance().encrypt(text);
        msg.put(Constants.FIELD_MSG_TEXT,encrypted); msg.put(Constants.FIELD_MSG_TYPE,"text");
        return commitMessage(msg,encrypted);
    }
    public com.google.android.gms.tasks.Task<Void> sendAudioMessage(String audioUrl,int durationSec) {
        Map<String,Object> msg = new HashMap<>();
        String label = "Tin nhắn thoại (" + String.format(Locale.getDefault(),"%d:%02d",durationSec / 60,durationSec % 60) + ")";
        msg.put(Constants.FIELD_MSG_TEXT,label); msg.put(Constants.FIELD_MSG_TYPE,"audio");
        msg.put("audioUrl",audioUrl); msg.put("durationSec",durationSec);
        return commitMessage(msg,"Tin nhắn thoại");
    }
    private com.google.android.gms.tasks.Task<Void> commitMessage(Map<String,Object> msg,String preview) {
        if (currentChatId == null || myUid == null || friendId == null)
            return com.google.android.gms.tasks.Tasks.forException(new IllegalStateException("Cuộc trò chuyện chưa sẵn sàng."));
        msg.put(Constants.FIELD_MSG_SENDER_ID,myUid);
        msg.put(Constants.FIELD_MSG_CREATED_AT,FieldValue.serverTimestamp());
        msg.put(Constants.FIELD_MSG_SEEN_BY,java.util.Collections.singletonList(myUid));
        com.google.firebase.firestore.DocumentReference chat = db.collection(Constants.COLLECTION_CHATS).document(currentChatId);
        com.google.firebase.firestore.WriteBatch batch = db.batch();
        batch.set(chat.collection(Constants.COLLECTION_MESSAGES).document(),msg);
        Map<String,Object> update = new HashMap<>();
        update.put(Constants.FIELD_CHAT_LAST_MESSAGE,preview); update.put(Constants.FIELD_CHAT_LAST_SENDER_ID,myUid);
        update.put(Constants.FIELD_CHAT_LAST_TIMESTAMP,FieldValue.serverTimestamp());
        update.put("unreadBy",FieldValue.arrayUnion(friendId)); update.put("unreadCountMap." + friendId,FieldValue.increment(1));
        update.put("hiddenBy",FieldValue.arrayRemove(myUid,friendId));
        batch.update(chat,update);
        return batch.commit().addOnSuccessListener(unused -> StreakService.getInstance().updateChatStreak(myUid,friendId,currentChatId));
    }
    private void publishMessages() {
        java.util.Map<String,Message> combined = new java.util.LinkedHashMap<>();
        for(Message msg : recent) combined.put(msg.getId(),msg);
        for(Message msg : older.values()) if(!combined.containsKey(msg.getId())) combined.put(msg.getId(),msg);
        List<Message> result = new ArrayList<>();
        for(Message msg : combined.values()) if(clearedBefore == null || msg.getCreatedAt() == null || msg.getCreatedAt().compareTo(clearedBefore) > 0) result.add(msg);
        result.sort((a,b) -> a.getCreatedAt() == null ? (b.getCreatedAt() == null ? 0 : -1)
            : b.getCreatedAt() == null ? 1 : b.getCreatedAt().compareTo(a.getCreatedAt()));
        messages.setValue(result);
    }
    public void loadOlderMessages() {
        if (loadingOlder || historyEnded || historyCursor == null || currentChatId == null) return;
        loadingOlder = true;
        db.collection(Constants.COLLECTION_CHATS).document(currentChatId).collection(Constants.COLLECTION_MESSAGES)
            .orderBy(Constants.FIELD_MSG_CREATED_AT,Query.Direction.DESCENDING).startAfter(historyCursor).limit(100).get()
            .addOnCompleteListener(result -> {
                loadingOlder = false;
                if(!result.isSuccessful()) { errors.setValue("Không thể tải tin nhắn cũ."); return; }
                historyEnded = result.getResult().size() < 100;
                for(DocumentSnapshot doc : result.getResult()) {
                    Message msg = doc.toObject(Message.class);
                    if(msg == null || (msg.getDeletedBy() != null && msg.getDeletedBy().contains(myUid))) continue;
                    msg.setId(doc.getId());
                    if(!"SYSTEM".equals(msg.getSenderId()) && !"audio".equals(msg.getType())) msg.setText(EncryptionService.getInstance().decrypt(msg.getText()));
                    older.put(doc.getId(),msg);
                }
                if(!result.getResult().isEmpty()) historyCursor = result.getResult().getDocuments().get(result.getResult().size() - 1);
                publishMessages(); markAsSeen();
            });
    }
    private final android.os.Handler typingHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean typingSent;
    private final Runnable typingTimeout = () -> setTyping(false);
    public void setTyping(boolean isTyping) {
        if (currentChatId == null || myUid == null) return;
        typingHandler.removeCallbacks(typingTimeout);
        if(isTyping) typingHandler.postDelayed(typingTimeout,4000);
        if(typingSent == isTyping) return;
        typingSent = isTyping;
        com.google.firebase.firestore.DocumentReference chat = db.collection(Constants.COLLECTION_CHATS).document(currentChatId);
        if(isTyping) chat.update(Constants.FIELD_CHAT_CURRENT_TYPING,myUid);
        else db.runTransaction(transaction -> {
            DocumentSnapshot doc = transaction.get(chat);
            if(myUid.equals(doc.getString(Constants.FIELD_CHAT_CURRENT_TYPING))) transaction.update(chat,Constants.FIELD_CHAT_CURRENT_TYPING,null);
            return null;
        });
    }

    private void markAsSeen() {
        if (!foreground || currentChatId == null || myUid == null || messages.getValue() == null) return;
        com.google.firebase.firestore.WriteBatch batch = db.batch();
        List<String> ids = new ArrayList<>();
        for (Message msg : messages.getValue()) {
            if (ids.size() >= 400) break;
            if (myUid.equals(msg.getSenderId()) || pendingSeen.contains(msg.getId()) ||
                (msg.getSeenBy() != null && msg.getSeenBy().contains(myUid))) continue;
            pendingSeen.add(msg.getId()); ids.add(msg.getId());
            batch.update(db.collection(Constants.COLLECTION_CHATS).document(currentChatId).collection(Constants.COLLECTION_MESSAGES)
                .document(msg.getId()), Constants.FIELD_MSG_SEEN_BY, FieldValue.arrayUnion(myUid));
        }
        if(!ids.isEmpty()) batch.commit().addOnCompleteListener(result -> {
            pendingSeen.removeAll(ids);
            if(result.isSuccessful() && messages.getValue() != null) for(Message msg : messages.getValue()) if(ids.contains(msg.getId())) {
                if(msg.getSeenBy() == null) msg.setSeenBy(new ArrayList<>());
                if(!msg.getSeenBy().contains(myUid)) msg.getSeenBy().add(myUid);
            }
        });
    }
    public void deleteMessageForAll(String messageId) {
        db.collection(Constants.COLLECTION_CHATS).document(currentChatId)
                .collection(Constants.COLLECTION_MESSAGES).document(messageId).delete();
    }

    public void hideMessageForMe(String messageId) {
        db.collection(Constants.COLLECTION_CHATS).document(currentChatId)
                .collection(Constants.COLLECTION_MESSAGES).document(messageId)
                .update(Constants.FIELD_MSG_DELETED_BY, FieldValue.arrayUnion(myUid))
                .addOnSuccessListener(aVoid -> {
                    List<Message> currentList = messages.getValue();
                    if (currentList != null) {
                        List<Message> updatedList = new ArrayList<>(currentList);
                        for (int i = 0; i < updatedList.size(); i++) {
                            if (updatedList.get(i).getId().equals(messageId)) {
                                updatedList.remove(i);
                                break;
                            }
                        }
                        messages.setValue(updatedList);
                    }
                });
    }

    public void updateChatTheme(String themeName) {
        if (currentChatId == null) return;
        Map<String, Object> update = new HashMap<>();
        update.put(Constants.FIELD_CHAT_THEME_NAME, themeName);
        db.collection(Constants.COLLECTION_CHATS).document(currentChatId).update(update);
    }

    public void updateCustomChatTheme(String imageUrl) {
        if (currentChatId == null) return;
        Map<String, Object> update = new HashMap<>();
        update.put(Constants.FIELD_CHAT_THEME_NAME, "Custom");
        update.put(Constants.FIELD_CHAT_CUSTOM_THEME_URL, imageUrl);
        db.collection(Constants.COLLECTION_CHATS).document(currentChatId).update(update);
    }

    public void relightStreak() {
        StreakService.getInstance().relightChatStreak(myUid, friendId, currentChatId);
    }

    public LiveData<List<Message>> getMessages() { return messages; }
    public LiveData<String> getTypingUser() { return typingUser; }
    public LiveData<com.locketapp.locket_app.data.model.ChatRoom> getChatData() { return chatData; }
    public LiveData<Long> getStreakCount() { return streakCount; }
    public LiveData<Boolean> getIsStreakActive() { return isStreakActive; }

    @Override
    protected void onCleared() {
        setTyping(false); typingHandler.removeCallbacksAndMessages(null);
        super.onCleared();
        if (messageListener != null) messageListener.remove();
        if (chatListener != null) chatListener.remove();
        if (streakListener != null) streakListener.remove();
    }
}
