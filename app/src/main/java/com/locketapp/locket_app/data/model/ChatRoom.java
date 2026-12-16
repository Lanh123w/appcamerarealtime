package com.locketapp.locket_app.data.model;

import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class ChatRoom {
    private String chatId;
    private List<String> participants = new ArrayList<>();
    private String otherUserName;
    private String lastMessage;
    private String lastSenderId;
    private Timestamp lastTimestamp;
    private Timestamp createdAt;
    private String currentTyping;
    private String themeName;
    private String customThemeUrl;
    private boolean isMuted;
    private Map<String, Object> activeCall;

    public ChatRoom() {}
    
    public String getThemeName() { return themeName; }
    public void setThemeName(String themeName) { this.themeName = themeName; }

    public String getCustomThemeUrl() { return customThemeUrl; }
    public void setCustomThemeUrl(String customThemeUrl) { this.customThemeUrl = customThemeUrl; }

    public String getChatId() { return chatId; }
    public void setChatId(String chatId) { this.chatId = chatId; }

    public List<String> getParticipants() { return participants; }
    public void setParticipants(List<String> participants) { this.participants = participants; }

    public String getOtherUserName() { return otherUserName; }
    public void setOtherUserName(String otherUserName) { this.otherUserName = otherUserName; }

    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }

    public String getLastSenderId() { return lastSenderId; }
    public void setLastSenderId(String lastSenderId) { this.lastSenderId = lastSenderId; }

    public Timestamp getLastTimestamp() { return lastTimestamp; }
    public void setLastTimestamp(Timestamp lastTimestamp) { this.lastTimestamp = lastTimestamp; }

    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }

    public String getCurrentTyping() { return currentTyping; }
    public void setCurrentTyping(String currentTyping) { this.currentTyping = currentTyping; }

    public boolean isMuted() { return isMuted; }
    public void setMuted(boolean muted) { isMuted = muted; }

    public Map<String, Object> getActiveCall() { return activeCall; }
    public void setActiveCall(Map<String, Object> activeCall) { this.activeCall = activeCall; }
}
