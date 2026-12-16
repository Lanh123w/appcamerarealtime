package com.locketapp.locket_app.data.model;

import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.io.Serializable;

public class FeedPost implements Serializable {
    private static final long serialVersionUID = 1L;
    private String id; // Document ID
    private String imageUrl;
    private String videoUrl;
    private boolean isVideo;
    private String note;
    private String userId;
    private String userDisplayName;
    private Timestamp timestamp;
    private List<String> receivers = new ArrayList<>();
    private List<String> hiddenForUsers = new ArrayList<>();
    private Map<String, String> reactions = new HashMap<>();
    private List<String> viewers = new ArrayList<>();
    private List<Object> comments = new ArrayList<>();

    public FeedPost() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getVideoUrl() { return videoUrl; }
    public void setVideoUrl(String videoUrl) { this.videoUrl = videoUrl; }

    public boolean getIsVideo() { return isVideo; }
    public void setIsVideo(boolean video) { isVideo = video; }
    public boolean isVideo() { return isVideo; }
    public void setVideo(boolean video) { isVideo = video; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getUserDisplayName() { return userDisplayName; }
    public void setUserDisplayName(String userDisplayName) { this.userDisplayName = userDisplayName; }

    public Timestamp getTimestamp() { return timestamp; }
    public void setTimestamp(Timestamp timestamp) { this.timestamp = timestamp; }

    public List<String> getReceivers() { return receivers; }
    public void setReceivers(List<String> receivers) { this.receivers = receivers; }

    public List<String> getHiddenForUsers() { return hiddenForUsers; }
    public void setHiddenForUsers(List<String> hiddenForUsers) { this.hiddenForUsers = hiddenForUsers; }

    public Map<String, String> getReactions() { return reactions; }
    public void setReactions(Map<String, String> reactions) { this.reactions = reactions; }

    public List<String> getViewers() { return viewers; }
    public void setViewers(List<String> viewers) { this.viewers = viewers; }

    public List<Object> getComments() { return comments; }
    public void setComments(List<Object> comments) { this.comments = comments; }
}
