package com.locketapp.locket_app.features.profile;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.UserModel;

public class ProfileViewModel extends ViewModel {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final MutableLiveData<UserModel> user = new MutableLiveData<>();
    private final String uid = FirebaseAuth.getInstance().getUid();
    private com.google.firebase.firestore.ListenerRegistration userListener;

    public ProfileViewModel() {
        if (uid != null) {
            userListener = db.collection(Constants.COLLECTION_USERS).document(uid)
                    .addSnapshotListener((value, error) -> {
                        if (value != null && value.exists()) {
                            UserModel model = value.toObject(UserModel.class);
                            if (model != null) model.setUid(value.getId());
                            user.setValue(model);
                        }
                    });
        }
    }

    public LiveData<UserModel> getUser() { return user; }

    public com.google.android.gms.tasks.Task<Void> updateDisplayName(String name) {
        try {
            String normalized = ProfileSettingsPolicy.validateName(name);
            java.util.Map<String, Object> fields = new java.util.HashMap<>();
            fields.put(Constants.FIELD_USER_DISPLAY_NAME, normalized);
            return saveProfile(fields);
        } catch (Exception error) { return com.google.android.gms.tasks.Tasks.forException(error); }
    }

    public com.google.android.gms.tasks.Task<Void> saveProfile(java.util.Map<String, Object> fields) {
        com.google.firebase.auth.FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        if (current == null || !current.getUid().equals(uid)) return com.google.android.gms.tasks.Tasks.forException(new IllegalStateException("Vui lòng đăng nhập lại."));
        java.util.Map<String, Object> event = new java.util.HashMap<>();
        event.put(Constants.FIELD_ACT_USER_ID, uid);
        String action = "Cập nhật thông tin trang cá nhân";
        for (String field : fields.keySet()) {
            if (field.startsWith("profilePrivacy.")) action = "Thay đổi quyền riêng tư trang cá nhân";
            if (Constants.FIELD_USER_INVISIBLE_MODE.equals(field)) action = "Thay đổi trạng thái hoạt động";
            if (Constants.FIELD_USER_THEME_NAME.equals(field)) action = "Đổi giao diện trang cá nhân";
        }
        event.put(Constants.FIELD_ACT_ACTION, action);
        event.put(Constants.FIELD_ACT_TIMESTAMP, com.google.firebase.firestore.FieldValue.serverTimestamp());
        com.google.firebase.firestore.WriteBatch batch = db.batch();
        batch.update(db.collection(Constants.COLLECTION_USERS).document(uid), fields);
        batch.set(db.collection(Constants.COLLECTION_ACTIVITIES).document(), event);
        return batch.commit().continueWithTask(saved -> {
            if (!saved.isSuccessful()) return com.google.android.gms.tasks.Tasks.forException(saved.getException());
            com.google.firebase.auth.UserProfileChangeRequest.Builder auth = new com.google.firebase.auth.UserProfileChangeRequest.Builder();
            boolean sync = false;
            if (fields.containsKey(Constants.FIELD_USER_DISPLAY_NAME)) {
                auth.setDisplayName((String) fields.get(Constants.FIELD_USER_DISPLAY_NAME)); sync = true;
            }
            if (fields.containsKey(Constants.FIELD_USER_AVATAR_URL)) {
                auth.setPhotoUri(android.net.Uri.parse((String) fields.get(Constants.FIELD_USER_AVATAR_URL))); sync = true;
            }
            return sync ? current.updateProfile(auth.build()) : com.google.android.gms.tasks.Tasks.forResult(null);
        });
    }

    public com.google.android.gms.tasks.Task<Void> updateAudience(String field, String audience) {
        java.util.Map<String, Object> update = new java.util.HashMap<>();
        update.put("profilePrivacy." + field, audience);
        return saveProfile(update);
    }

    @Override protected void onCleared() {
        if (userListener != null) userListener.remove();
    }

}
