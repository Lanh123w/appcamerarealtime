package com.locketapp.locket_app.data.model;

import com.google.firebase.Timestamp;
import java.util.List;
import java.util.Map;

public class ConversationModel {
    private String id;
    private String lastMessage;
    private String lastSenderId;
    private Timestamp lastTimestamp;
    private List<String> participants;
    private String otherUserName;
    private String currentTyping;
    private Timestamp createdAt;
    private String themeName;
    private String customThemeUrl;
    private boolean isMuted;
    private Map<String, Object> activeCall;
    private List<String> unreadBy;
    private List<String> pinnedBy;
    private Map<String, Long> mutedUntilMap;
    private Map<String, Integer> unreadCountMap;
    private String customNickname;
    private Map<String, String> nicknames;

    private boolean isGroup;
    private String groupName;
    private String groupAvatarUrl;
    private List<String> adminUids;
    private Map<String, String> memberRoles;

    public ConversationModel() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }
    public String getLastSenderId() { return lastSenderId; }
    public void setLastSenderId(String lastSenderId) { this.lastSenderId = lastSenderId; }
    public Timestamp getLastTimestamp() { return lastTimestamp; }
    public void setLastTimestamp(Timestamp lastTimestamp) { this.lastTimestamp = lastTimestamp; }
    public List<String> getParticipants() { return participants; }
    public void setParticipants(List<String> participants) { this.participants = participants; }
    public String getOtherUserName() { return otherUserName; }
    public void setOtherUserName(String otherUserName) { this.otherUserName = otherUserName; }
    
    public String getCurrentTyping() { return currentTyping; }
    public void setCurrentTyping(String currentTyping) { this.currentTyping = currentTyping; }
    public Timestamp getCreatedAt() { return createdAt; }
    public void setCreatedAt(Timestamp createdAt) { this.createdAt = createdAt; }
    public String getThemeName() { return themeName; }
    public void setThemeName(String themeName) { this.themeName = themeName; }
    public String getCustomThemeUrl() { return customThemeUrl; }
    public void setCustomThemeUrl(String customThemeUrl) { this.customThemeUrl = customThemeUrl; }
    public boolean isMuted() { return isMuted; }
    public void setMuted(boolean muted) { isMuted = muted; }
    public Map<String, Object> getActiveCall() { return activeCall; }
    public void setActiveCall(Map<String, Object> activeCall) { this.activeCall = activeCall; }

    public List<String> getUnreadBy() { return unreadBy; }
    public void setUnreadBy(List<String> unreadBy) { this.unreadBy = unreadBy; }
    public List<String> getPinnedBy() { return pinnedBy; }
    public void setPinnedBy(List<String> pinnedBy) { this.pinnedBy = pinnedBy; }
    public Map<String, Long> getMutedUntilMap() { return mutedUntilMap; }
    public void setMutedUntilMap(Map<String, Long> mutedUntilMap) { this.mutedUntilMap = mutedUntilMap; }

    public Map<String, Integer> getUnreadCountMap() { return unreadCountMap; }
    public void setUnreadCountMap(Map<String, Integer> unreadCountMap) { this.unreadCountMap = unreadCountMap; }

    public String getCustomNickname() { return customNickname; }
    public void setCustomNickname(String customNickname) { this.customNickname = customNickname; }

    public Map<String, String> getNicknames() { return nicknames; }
    public void setNicknames(Map<String, String> nicknames) { this.nicknames = nicknames; }

    public boolean isGroup() { return isGroup; }
    public void setGroup(boolean group) { isGroup = group; }
    public String getGroupName() { return groupName; }
    public void setGroupName(String groupName) { this.groupName = groupName; }
    public String getGroupAvatarUrl() { return groupAvatarUrl; }
    public void setGroupAvatarUrl(String groupAvatarUrl) { this.groupAvatarUrl = groupAvatarUrl; }
    public List<String> getAdminUids() { return adminUids; }
    public void setAdminUids(List<String> adminUids) { this.adminUids = adminUids; }
    public Map<String, String> getMemberRoles() { return memberRoles; }
    public void setMemberRoles(Map<String, String> memberRoles) { this.memberRoles = memberRoles; }
}
