package com.locketapp.locket_app.features.auth;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.FriendLinkService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class AuthRepository {
    private final FirebaseAuth auth;
    private final FirebaseFirestore db;

    public AuthRepository() {
        auth = FirebaseAuth.getInstance();
        db = FirebaseFirestore.getInstance();
    }

    public Task<AuthResult> signIn(String email, String password) {
        return auth.signInWithEmailAndPassword(email, password);
    }

    public Task<Void> signUp(String email, String password, String displayName) {
        TaskCompletionSource<Void> tcs = new TaskCompletionSource<>();
        auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener(authResult -> {
                    String uid = authResult.getUser().getUid();
                    createUserProfile(uid, email, displayName, tcs);
                })
                .addOnFailureListener(tcs::setException);
        return tcs.getTask();
    }

    public Task<Void> resetPassword(String email) {
        return auth.sendPasswordResetEmail(email);
    }

    public void createUserProfile(String uid, String email, String displayName, TaskCompletionSource<Void> tcs) {
        createUserProfileWithAvatar(uid, email, displayName, "", tcs);
    }

    public void createUserProfileWithAvatar(String uid, String email, String displayName, String avatarUrl, TaskCompletionSource<Void> tcs) {
        db.collection(Constants.COLLECTION_USERS).document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        tcs.setResult(null);
                    } else {
                        FriendLinkService.getInstance().generateFriendCode().addOnSuccessListener(code -> {
                            String name = displayName;
                            if (name == null || name.trim().isEmpty()) {
                                if (email != null && email.contains("@")) {
                                    name = email.split("@")[0];
                                } else {
                                    name = "CMRREALTIME User";
                                }
                            }

                            String finalAvatar = (avatarUrl != null && !avatarUrl.isEmpty()) ? avatarUrl : "";

                            Map<String, Object> user = new HashMap<>();
                            user.put(Constants.FIELD_USER_UID, uid);
                            user.put(Constants.FIELD_USER_EMAIL, email);
                            user.put(Constants.FIELD_USER_DISPLAY_NAME, name);
                            user.put(Constants.FIELD_USER_AVATAR_URL, finalAvatar);
                            user.put(Constants.FIELD_USER_IS_ONLINE, false);
                            user.put(Constants.FIELD_USER_LAST_ACTIVE, FieldValue.serverTimestamp());
                            user.put(Constants.FIELD_USER_FRIENDS, new ArrayList<String>());
                            user.put(Constants.FIELD_USER_IS_GOLD, false);
                            user.put(Constants.FIELD_USER_INVISIBLE_MODE, false);
                            user.put(Constants.FIELD_USER_NOTE_TEXT, "");
                            user.put(Constants.FIELD_USER_FCM_TOKEN, "");
                            user.put(Constants.FIELD_USER_FRIEND_LINK_CODE, code);
                            user.put(Constants.FIELD_USER_CAMERA_STREAK_COUNT, 0);
                            user.put(Constants.FIELD_USER_THEME_NAME, "Default");
                            user.put(Constants.FIELD_USER_CUSTOM_THEME_URL, "");
                            user.put(Constants.FIELD_USER_PREMIUM_PLAN_MONTHS, 0);

                            db.collection(Constants.COLLECTION_USERS).document(uid).set(user)
                                    .addOnSuccessListener(aVoid -> tcs.setResult(null))
                                    .addOnFailureListener(tcs::setException);
                        }).addOnFailureListener(tcs::setException);
                    }
                })
                .addOnFailureListener(tcs::setException);
    }
}
