package com.locketapp.locket_app.data.model;

import com.google.firebase.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class UserModel {
    private String uid;
    private String email;
    private String displayName;
    private String avatarUrl;
    private String coverUrl;
    private boolean isOnline;
    private boolean admin;
    private Timestamp lastActive;
    private List<String> friends = new ArrayList<>();
    private List<String> followers = new ArrayList<>();
    private List<String> following = new ArrayList<>();
    private boolean isGold;
    private boolean invisibleMode;
    private String noteText;
    private String bio;
    private String hometown;
    private String currentCity;
    private String education;
    private String work;
    private String fcmToken;
    private String friendLinkCode;
    private int cameraStreakCount;
    private Timestamp lastCameraPostDate;
    private String themeName;
    private String customThemeUrl;
    private Timestamp premiumStarted;
    private Timestamp premiumExpires;
    private int premiumPlanMonths;
    private java.util.Map<String, String> profilePrivacy = new java.util.HashMap<>();
    public java.util.Map<String, String> getProfilePrivacy() { return profilePrivacy; }
    public void setProfilePrivacy(java.util.Map<String, String> value) { profilePrivacy = value; }
    public String audienceFor(String field) {
        String fallback = "email".equals(field) ? "only_me" : "public";
        return profilePrivacy == null ? fallback : profilePrivacy.getOrDefault(field, fallback);
    }

    public UserModel() {}

    public String getUid() { return uid; }
    public void setUid(String uid) { this.uid = uid; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getDisplayName() { return displayName; }
    public void setDisplayName(String displayName) { this.displayName = displayName; }

    public String getAvatarUrl() { return avatarUrl; }
    public void setAvatarUrl(String avatarUrl) { this.avatarUrl = avatarUrl; }

    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }

    public boolean isOnline() { return isOnline; }
    public void setOnline(boolean online) { isOnline = online; }
    public boolean getIsOnline() { return isOnline; }
    public void setIsOnline(boolean online) { isOnline = online; }

    public boolean isAdmin() { return admin; }
    public void setAdmin(boolean admin) { this.admin = admin; }

    public Timestamp getLastActive() { return lastActive; }
    public void setLastActive(Timestamp lastActive) { this.lastActive = lastActive; }

    public List<String> getFriends() { return friends; }
    public void setFriends(List<String> friends) { this.friends = friends; }

    public List<String> getFollowers() { return followers; }
    public void setFollowers(List<String> followers) { this.followers = followers; }

    public List<String> getFollowing() { return following; }
    public void setFollowing(List<String> following) { this.following = following; }

    public boolean isGold() { return isGold; }
    public void setGold(boolean gold) { isGold = gold; }
    public boolean getIsGold() { return isGold; }
    public void setIsGold(boolean gold) { isGold = gold; }

    public boolean isInvisibleMode() { return invisibleMode; }
    public void setInvisibleMode(boolean invisibleMode) { this.invisibleMode = invisibleMode; }

    public String getNoteText() { return noteText; }
    public void setNoteText(String noteText) { this.noteText = noteText; }

    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }

    public String getHometown() { return hometown; }
    public void setHometown(String hometown) { this.hometown = hometown; }

    public String getCurrentCity() { return currentCity; }
    public void setCurrentCity(String currentCity) { this.currentCity = currentCity; }

    public String getEducation() { return education; }
    public void setEducation(String education) { this.education = education; }

    public String getWork() { return work; }
    public void setWork(String work) { this.work = work; }

    public String getFcmToken() { return fcmToken; }
    public void setFcmToken(String fcmToken) { this.fcmToken = fcmToken; }

    public String getFriendLinkCode() { return friendLinkCode; }
    public void setFriendLinkCode(String friendLinkCode) { this.friendLinkCode = friendLinkCode; }

    public int getCameraStreakCount() { return cameraStreakCount; }
    public void setCameraStreakCount(int cameraStreakCount) { this.cameraStreakCount = cameraStreakCount; }

    public Timestamp getLastCameraPostDate() { return lastCameraPostDate; }
    public void setLastCameraPostDate(Timestamp lastCameraPostDate) { this.lastCameraPostDate = lastCameraPostDate; }

    public String getThemeName() { return themeName; }
    public void setThemeName(String themeName) { this.themeName = themeName; }

    public String getCustomThemeUrl() { return customThemeUrl; }
    public void setCustomThemeUrl(String customThemeUrl) { this.customThemeUrl = customThemeUrl; }

    public Timestamp getPremiumStarted() { return premiumStarted; }
    public void setPremiumStarted(Timestamp premiumStarted) { this.premiumStarted = premiumStarted; }

    public Timestamp getPremiumExpires() { return premiumExpires; }
    public void setPremiumExpires(Timestamp premiumExpires) { this.premiumExpires = premiumExpires; }

    public int getPremiumPlanMonths() { return premiumPlanMonths; }
    public void setPremiumPlanMonths(int premiumPlanMonths) { this.premiumPlanMonths = premiumPlanMonths; }

    private List<String> friendRequestsSent = new ArrayList<>();
    private List<String> friendRequestsReceived = new ArrayList<>();
    private List<String> blockedUsers = new ArrayList<>();
    private List<String> rejectedRequests = new ArrayList<>();
    public List<String> getFriendRequestsReceived() { return friendRequestsReceived; }
    public void setFriendRequestsReceived(List<String> value) { friendRequestsReceived = value; }
    public List<String> getBlockedUsers() { return blockedUsers; }
    public void setBlockedUsers(List<String> value) { blockedUsers = value; }
    public List<String> getRejectedRequests() { return rejectedRequests; }
    public void setRejectedRequests(List<String> value) { rejectedRequests = value; }
    public List<String> getFriendRequestsSent() { return friendRequestsSent; }
    public void setFriendRequestsSent(List<String> friendRequestsSent) { this.friendRequestsSent = friendRequestsSent; }

    private List<String> noteViewers = new ArrayList<>();
    private Timestamp noteCreatedAt;
    private java.util.Map<String, String> noteReactions = new java.util.HashMap<>();
    private Timestamp noteExpiresAt;

    public List<String> getNoteViewers() { return noteViewers; }
    public void setNoteViewers(List<String> noteViewers) { this.noteViewers = noteViewers; }

    public Timestamp getNoteCreatedAt() { return noteCreatedAt; }
    public void setNoteCreatedAt(Timestamp noteCreatedAt) { this.noteCreatedAt = noteCreatedAt; }

    public java.util.Map<String, String> getNoteReactions() { return noteReactions; }
    public void setNoteReactions(java.util.Map<String, String> noteReactions) { this.noteReactions = noteReactions; }

    public Timestamp getNoteExpiresAt() { return noteExpiresAt; }
    public void setNoteExpiresAt(Timestamp noteExpiresAt) { this.noteExpiresAt = noteExpiresAt; }
}
