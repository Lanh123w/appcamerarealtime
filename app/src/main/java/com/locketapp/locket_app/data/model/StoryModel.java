package com.locketapp.locket_app.data.model;

import com.google.firebase.Timestamp;

public class StoryModel implements java.io.Serializable {
    private static final long serialVersionUID = 1L;
    private String id;
    private String userId;
    private String imageUrl;
    private String mediaType;
    public String getMediaType() { return mediaType; }
    public void setMediaType(String value) { mediaType=value; }
    private String caption;
    private Timestamp createdAt;
    private Timestamp expireAt;
    private java.util.List<String> viewers = new java.util.ArrayList<>();

    public StoryModel() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getCaption() { return caption; }
    public void setCaption(String caption) { this.caption = caption; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public Timestamp getExpireAt() { return expireAt; }
    public void setExpireAt(Timestamp expireAt) { this.expireAt = expireAt; }

    public java.util.List<String> getViewers() { return viewers; }
    public void setViewers(java.util.List<String> viewers) { this.viewers = viewers; }
}
