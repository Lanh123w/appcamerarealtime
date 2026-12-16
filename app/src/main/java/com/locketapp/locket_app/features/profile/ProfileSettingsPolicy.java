package com.locketapp.locket_app.features.profile;

public final class ProfileSettingsPolicy {
    public static final String[] AUDIENCES = {"public", "friends", "only_me"};
    private ProfileSettingsPolicy() {}
    public static String validateName(String value) {
        String name = value == null ? "" : value.trim().replaceAll("\\s+", " ");
        if (name.isEmpty() || name.codePointCount(0, name.length()) > 80) {
            throw new IllegalArgumentException("Tên hiển thị phải có từ 1 đến 80 ký tự.");
        }
        return name;
    }
    public static int audienceIndex(String value) {
        for (int i = 0; i < AUDIENCES.length; i++) if (AUDIENCES[i].equals(value)) return i;
        return 0;
    }
    public static boolean canView(String audience, boolean owner, boolean friend) {
        if (owner) return true;
        if ("only_me".equals(audience)) return false;
        if ("friends".equals(audience)) return friend;
        return "public".equals(audience);
    }
    public static String passwordError(String oldPassword, String password, String confirmation) {
        if (oldPassword.isEmpty()) return "Nhập mật khẩu hiện tại.";
        if (password.length() < 6) return "Mật khẩu mới phải có ít nhất 6 ký tự.";
        if (password.equals(oldPassword)) return "Mật khẩu mới phải khác mật khẩu hiện tại.";
        if (!password.equals(confirmation)) return "Mật khẩu xác nhận không khớp.";
        return null;
    }
}
