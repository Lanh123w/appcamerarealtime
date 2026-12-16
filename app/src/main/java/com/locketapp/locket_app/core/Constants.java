package com.locketapp.locket_app.core;

public final class Constants {
    private Constants() {}

    // Collections
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_FEED = "feed";
    public static final String COLLECTION_CHATS = "chats";
    public static final String COLLECTION_MESSAGES = "messages";
    public static final String COLLECTION_STREAKS = "streaks";
    public static final String COLLECTION_NOTES = "notes";
    public static final String COLLECTION_STORIES = "stories";
    public static final String COLLECTION_ACTIVITIES = "activities";
    public static final String COLLECTION_NOTIFICATIONS = "notifications";

    // User Fields
    public static final String FIELD_USER_UID = "uid";
    public static final String FIELD_USER_EMAIL = "email";
    public static final String FIELD_USER_DISPLAY_NAME = "displayName";
    public static final String FIELD_USER_AVATAR_URL = "avatarUrl";
    public static final String FIELD_USER_COVER_URL = "coverUrl";
    public static final String FIELD_USER_IS_ONLINE = "isOnline";
    public static final String FIELD_USER_LAST_ACTIVE = "lastActive";
    public static final String FIELD_USER_FRIENDS = "friends";
    public static final String FIELD_USER_FOLLOWERS = "followers";
    public static final String FIELD_USER_FOLLOWING = "following";
    public static final String FIELD_USER_IS_GOLD = "isGold";
    public static final String FIELD_USER_INVISIBLE_MODE = "invisibleMode";
    public static final String FIELD_USER_NOTE_TEXT = "noteText";
    public static final String FIELD_USER_BIO = "bio";
    public static final String FIELD_USER_HOMETOWN = "hometown";
    public static final String FIELD_USER_CURRENT_CITY = "currentCity";
    public static final String FIELD_USER_EDUCATION = "education";
    public static final String FIELD_USER_WORK = "work";
    public static final String FIELD_USER_FCM_TOKEN = "fcmToken";
    public static final String FIELD_USER_FRIEND_LINK_CODE = "friendLinkCode";
    public static final String FIELD_USER_CAMERA_STREAK_COUNT = "cameraStreakCount";
    public static final String FIELD_USER_LAST_CAMERA_POST_DATE = "lastCameraPostDate";
    public static final String FIELD_USER_THEME_NAME = "themeName";
    public static final String FIELD_USER_CUSTOM_THEME_URL = "customThemeUrl";
    public static final String FIELD_USER_PREMIUM_STARTED = "premiumStarted";
    public static final String FIELD_USER_PREMIUM_EXPIRES = "premiumExpires";
    public static final String FIELD_USER_PREMIUM_PLAN_MONTHS = "premiumPlanMonths";

    // Feed Fields
    public static final String FIELD_FEED_IMAGE_URL = "imageUrl";
    public static final String FIELD_FEED_VIDEO_URL = "videoUrl";
    public static final String FIELD_FEED_IS_VIDEO = "isVideo";
    public static final String FIELD_FEED_NOTE = "note";
    public static final String FIELD_FEED_USER_ID = "userId";
    public static final String FIELD_FEED_USER_DISPLAY_NAME = "userDisplayName";
    public static final String FIELD_FEED_TIMESTAMP = "timestamp";
    public static final String FIELD_FEED_RECEIVERS = "receivers";
    public static final String FIELD_FEED_HIDDEN_FOR_USERS = "hiddenForUsers";
    public static final String FIELD_FEED_REACTIONS = "reactions";
    public static final String FIELD_FEED_VIEWERS = "viewers";
    public static final String FIELD_FEED_COMMENTS = "comments";

    // Chat Fields
    public static final String FIELD_CHAT_PARTICIPANTS = "participants";
    public static final String FIELD_CHAT_OTHER_USER_NAME = "otherUserName";
    public static final String FIELD_CHAT_LAST_MESSAGE = "lastMessage";
    public static final String FIELD_CHAT_LAST_SENDER_ID = "lastSenderId";
    public static final String FIELD_CHAT_LAST_TIMESTAMP = "lastTimestamp";
    public static final String FIELD_CHAT_CREATED_AT = "createdAt";
    public static final String FIELD_CHAT_CURRENT_TYPING = "currentTyping";
    public static final String FIELD_CHAT_THEME_NAME = "themeName";
    public static final String FIELD_CHAT_CUSTOM_THEME_URL = "customThemeUrl";
    public static final String FIELD_CHAT_IS_MUTED = "isMuted";
    public static final String FIELD_CHAT_DISAPPEARING_TIME = "disappearingTime";

    // Message Fields
    public static final String FIELD_MSG_SENDER_ID = "senderId";
    public static final String FIELD_MSG_SENDER_DISPLAY_NAME = "senderDisplayName";
    public static final String FIELD_MSG_TEXT = "text";
    public static final String FIELD_MSG_TYPE = "type";
    public static final String FIELD_MSG_IMAGE_URL = "imageUrl";
    public static final String FIELD_MSG_EMOJI = "emoji";
    public static final String FIELD_MSG_REACTIONS = "reactions";
    public static final String FIELD_MSG_SEEN_BY = "seenBy";
    public static final String FIELD_MSG_STREAK_COUNT = "streakCount";
    public static final String FIELD_MSG_CREATED_AT = "createdAt";
    public static final String FIELD_MSG_DELETED_BY = "deletedBy";

    // Streak Fields
    public static final String FIELD_STREAK_COUNT = "count";
    public static final String FIELD_STREAK_UIDS = "uids";
    public static final String FIELD_STREAK_IS_ACTIVE = "isActive";
    public static final String FIELD_STREAK_INTERACTED_TODAY = "interactedToday";
    public static final String FIELD_STREAK_LAST_INTERACTION = "lastInteraction";
    public static final String FIELD_STREAK_LAST_INTERACTION_DATE = "lastInteractionDate";
    public static final String FIELD_STREAK_RELIGHT_COUNT_MONTH = "relightCountMonth";
    public static final String FIELD_STREAK_LAST_RELIGHT_MONTH = "lastRelightMonth";

    // Note Fields
    public static final String FIELD_NOTE_USER_ID = "userId";
    public static final String FIELD_NOTE_CONTENT = "content";
    public static final String FIELD_NOTE_USER_NAME = "userName";
    public static final String FIELD_NOTE_USER_AVATAR = "userAvatar";
    public static final String FIELD_NOTE_CREATED_AT = "createdAt";
    public static final String FIELD_NOTE_EXPIRES_AT = "expiresAt";

    // Story Fields
    public static final String FIELD_STORY_USER_ID = "userId";
    public static final String FIELD_STORY_IMAGE_URL = "imageUrl";
    public static final String FIELD_STORY_CAPTION = "caption";
    public static final String FIELD_STORY_CREATED_AT = "createdAt";
    public static final String FIELD_STORY_EXPIRE_AT = "expireAt";

    // Activity Fields
    public static final String FIELD_ACT_USER_ID = "userId";
    public static final String FIELD_ACT_USER_EMAIL = "userEmail";
    public static final String FIELD_ACT_USER_DISPLAY_NAME = "userDisplayName";
    public static final String FIELD_ACT_ACTION = "action";
    public static final String FIELD_ACT_DETAILS = "details";
    public static final String FIELD_ACT_TIMESTAMP = "timestamp";

    // Constant Values
    public static final String CHAT_INITIAL_LAST_MESSAGE = "Chưa có câu trả lời nào!";
    public static final String UPLOAD_PRESET = "locket_unsigned_preset";
    public static final String FIXED_ENCRYPTION_KEY = "my32lengthsupersecretnooneknows1";
}
