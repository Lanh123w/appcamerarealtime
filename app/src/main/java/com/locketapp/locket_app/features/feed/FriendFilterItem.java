package com.locketapp.locket_app.features.feed;

public class FriendFilterItem {
    public static final int TYPE_ALL = 0;
    public static final int TYPE_ME = 1;
    public static final int TYPE_FRIEND = 2;

    private final int type;
    private final String id;
    private final String name;
    private final String avatarUrl;

    public FriendFilterItem(int type, String id, String name, String avatarUrl) {
        this.type = type;
        this.id = id;
        this.name = name;
        this.avatarUrl = avatarUrl;
    }

    public int getType() { return type; }
    public String getId() { return id; }
    public String getName() { return name; }
    public String getAvatarUrl() { return avatarUrl; }
}
