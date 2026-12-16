package com.locketapp.locket_app.features.profile;

import org.junit.Test;
import static org.junit.Assert.*;

public class ProfileSettingsPolicyTest {
    @Test public void namesAreNormalizedAndCannotBeBlank() {
        assertEquals("Nguyễn Văn An", ProfileSettingsPolicy.validateName("  Nguyễn   Văn An  "));
        assertThrows(IllegalArgumentException.class, () -> ProfileSettingsPolicy.validateName("  "));
        assertThrows(IllegalArgumentException.class, () -> ProfileSettingsPolicy.validateName(new String(new char[81]).replace('\0', 'a')));
    }
    @Test public void audienceDoesNotExposePrivateFieldsToFriendsOrStrangers() {
        assertTrue(ProfileSettingsPolicy.canView("only_me", true, false));
        assertFalse(ProfileSettingsPolicy.canView("only_me", false, true));
        assertFalse(ProfileSettingsPolicy.canView("friends", false, false));
        assertTrue(ProfileSettingsPolicy.canView("friends", false, true));
        assertTrue(ProfileSettingsPolicy.canView("public", false, false));
        assertFalse(ProfileSettingsPolicy.canView("unknown", false, true));
    }
    @Test public void passwordsMustBeDifferentConfirmedAndKeepWhitespace() {
        assertNotNull(ProfileSettingsPolicy.passwordError("", "abcdef", "abcdef"));
        assertNotNull(ProfileSettingsPolicy.passwordError("abcdef", "abcdef", "abcdef"));
        assertNotNull(ProfileSettingsPolicy.passwordError("oldpass", "newpass", "different"));
        assertNull(ProfileSettingsPolicy.passwordError("oldpass", " pass ", " pass "));
    }
}
