package com.locketapp.locket_app.data.model;

import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Message {
    private String id;
    private String senderId;
    private String senderDisplayName;
    private String text;
    private String type;
    private String imageUrl;
    private String audioUrl;
    private int durationSec;
    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String value) { audioUrl = value; }
    public int getDurationSec() { return durationSec; }
    public void setDurationSec(int value) { durationSec = value; }
    private String emoji;
    private Map<String, String> reactions = new HashMap<>();
    private List<String> seenBy = new ArrayList<>();
    private int streakCount;
    private Timestamp createdAt;

    private List<String> deletedBy = new ArrayList<>();

    public Message() {}

    public List<String> getDeletedBy() { return deletedBy; }
    public void setDeletedBy(List<String> deletedBy) { this.deletedBy = deletedBy; }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSenderId() { return senderId; }
    public void setSenderId(String senderId) { this.senderId = senderId; }

    public String getSenderDisplayName() { return senderDisplayName; }
    public void setSenderDisplayName(String senderDisplayName) { this.senderDisplayName = senderDisplayName; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public String getEmoji() { return emoji; }
    public void setEmoji(String emoji) { this.emoji = emoji; }

    public Map<String, String> getReactions() { return reactions; }
    public void setReactions(Map<String, String> reactions) { this.reactions = reactions; }

    public List<String> getSeenBy() { return seenBy; }
    public void setSeenBy(List<String> seenBy) { this.seenBy = seenBy; }

    public int getStreakCount() { return streakCount; }
    public void setStreakCount(int streakCount) { this.streakCount = streakCount; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
}
