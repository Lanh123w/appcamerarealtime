package com.locketapp.locket_app.core.services;

import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.util.AppExecutors;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class StoryService {
    private static StoryService sInstance;
    private final FirebaseFirestore db;

    private StoryService() {
        db = FirebaseFirestore.getInstance();
    }

    public static synchronized StoryService getInstance() {
        if (sInstance == null) {
            sInstance = new StoryService();
        }
        return sInstance;
    }

    public void uploadStory(String uid, String imageUrl, String caption, OnStoryUploadedListener listener) {
        uploadStory(uid,imageUrl,caption,false,listener);
    }
    public void uploadStory(String uid,String imageUrl,String caption,boolean isVideo,OnStoryUploadedListener listener) {
        uploadStory(uid, imageUrl, caption, isVideo, java.util.Collections.emptyList(), listener);
    }
    public void uploadStory(String uid,String imageUrl,String caption,boolean isVideo,java.util.List<String> taggedUids,OnStoryUploadedListener listener) {
        final java.util.List<String> tags = new java.util.ArrayList<>(taggedUids);
        AppExecutors.getInstance().diskIO().execute(() -> {
            Calendar cal = Calendar.getInstance();
            Date createdAt = cal.getTime();
            cal.add(Calendar.HOUR_OF_DAY, 24);
            Date expireAt = cal.getTime();

            Map<String, Object> storyData = new HashMap<>();
            storyData.put("mediaType",isVideo ? "video" : "image");
            storyData.put("taggedUids", tags);
            storyData.put(Constants.FIELD_STORY_USER_ID, uid);
            storyData.put(Constants.FIELD_STORY_IMAGE_URL, imageUrl);
            storyData.put(Constants.FIELD_STORY_CAPTION, caption);
            storyData.put(Constants.FIELD_STORY_CREATED_AT, new Timestamp(createdAt));
            storyData.put(Constants.FIELD_STORY_EXPIRE_AT, new Timestamp(expireAt));

            db.collection(Constants.COLLECTION_STORIES)
                .add(storyData)
                .addOnSuccessListener(documentReference -> {
                    if (listener != null) listener.onSuccess();
                })
                .addOnFailureListener(e -> {
                    if (listener != null) listener.onFailure(e);
                });
        });
    }

    public interface OnStoryUploadedListener {
        void onSuccess();
        void onFailure(Exception e);
    }
}
