package com.locketapp.locket_app.features.profile;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.features.calls.services.CallDeviceRegistry;
import com.locketapp.locket_app.features.calls.webrtc.CallBackendClient;
import java.util.HashMap;
import java.util.Map;

final class ProfileSettingsController {
    private final AppCompatActivity activity;
    private final ProfileViewModel model;
    private final ActivityResultLauncher<Intent> googleReauth;
    private boolean pendingDelete, leaving, accountBusy;
    private android.app.ProgressDialog deletionProgress;
    void destroy() { if (deletionProgress != null && deletionProgress.isShowing()) deletionProgress.dismiss(); }

    ProfileSettingsController(AppCompatActivity activity, ProfileViewModel model, Bundle state) {
        this.activity = activity; this.model = model;
        pendingDelete = state != null && state.getBoolean("settings_pending_delete");
        googleReauth = activity.registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            if (!pendingDelete) return;
            pendingDelete = false;
            if (result.getResultCode() != android.app.Activity.RESULT_OK) { accountBusy = false; return; }
            try {
                com.google.android.gms.auth.api.signin.GoogleSignInAccount google = GoogleSignIn.getSignedInAccountFromIntent(result.getData()).getResult(ApiException.class);
                FirebaseUser user = user();
                if (user == null || google.getIdToken() == null) { accountBusy = false; return; }
                user.reauthenticate(GoogleAuthProvider.getCredential(google.getIdToken(), null))
                    .addOnSuccessListener(unused -> deleteConfirmedAccount())
                    .addOnFailureListener(error -> { accountBusy = false; fail(error); });
            } catch (Exception error) { accountBusy = false; fail(error); }
        });
    }

    void saveState(Bundle state) { state.putBoolean("settings_pending_delete", pendingDelete); }
    private FirebaseUser user() { return FirebaseAuth.getInstance().getCurrentUser(); }
    private void toast(String text) { if (!activity.isFinishing() && !activity.isDestroyed()) Toast.makeText(activity, text, Toast.LENGTH_LONG).show(); }
    private void fail(Exception error) {
        android.util.Log.w("ProfileSettings", "Settings action failed", error);
        String text = "Không thể hoàn tất. Kiểm tra kết nối và thử lại.";
        if (error instanceof com.google.firebase.auth.FirebaseAuthInvalidCredentialsException) text = "Thông tin xác thực chưa đúng. Vui lòng thử lại.";
        if (error instanceof com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException) text = "Vui lòng đăng nhập lại để thực hiện thao tác này.";
        if (error instanceof IllegalArgumentException) text = error.getMessage();
        toast(text);
    }
    private LinearLayout form() {
        LinearLayout layout = new LinearLayout(activity); layout.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (24 * activity.getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad / 2, pad, pad / 2); return layout;
    }
    private EditText input(LinearLayout layout, String hint, boolean password) {
        EditText input = new EditText(activity); input.setHint(hint); input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_TEXT | (password ? InputType.TYPE_TEXT_VARIATION_PASSWORD : InputType.TYPE_TEXT_FLAG_CAP_WORDS));
        layout.addView(input); return input;
    }
    private void await(AlertDialog dialog, Task<?> task, String success, Runnable after) {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText("Đóng");
        task.addOnCompleteListener(activity, result -> {
            if (activity.isFinishing()) return;
            if (!dialog.isShowing()) return;
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(true);
            dialog.setCancelable(true);
            if (result.isSuccessful()) { dialog.dismiss(); toast(success); if (after != null) after.run(); }
            else fail(result.getException());
        });
    }

    void rename() {
        LinearLayout layout = form(); EditText name = input(layout, "Tên hiển thị", false);
        UserModel current = model.getUser().getValue();
        name.setText(current == null ? "" : current.getDisplayName());
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Tên hiển thị").setView(layout)
            .setPositiveButton("Lưu", null).setNegativeButton("Hủy", null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            try { await(dialog, model.updateDisplayName(ProfileSettingsPolicy.validateName(name.getText().toString())), "Đã cập nhật tên hiển thị.", null); }
            catch (Exception error) { name.setError(error.getMessage()); }
        })); dialog.show();
    }

    private boolean hasProvider(String id) {
        FirebaseUser current = user(); if (current == null) return false;
        for (com.google.firebase.auth.UserInfo provider : current.getProviderData()) if (id.equals(provider.getProviderId())) return true;
        return false;
    }

    void password() {
        if (!hasProvider(EmailAuthProvider.PROVIDER_ID)) {
            new AlertDialog.Builder(activity).setTitle("Bảo mật tài khoản Google")
                .setMessage("Bạn đăng nhập bằng Google nên không có mật khẩu riêng trong ứng dụng. Bạn có thể đổi mật khẩu tại tài khoản Google.")
                .setPositiveButton("Mở tài khoản Google", (d, w) -> activity.startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://myaccount.google.com/security"))))
                .setNegativeButton("Đóng", null).show(); return;
        }
        LinearLayout layout = form();
        EditText old = input(layout, "Mật khẩu hiện tại", true), next = input(layout, "Mật khẩu mới", true), confirm = input(layout, "Nhập lại mật khẩu mới", true);
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Đổi mật khẩu").setView(layout)
            .setPositiveButton("Lưu thay đổi", null).setNegativeButton("Hủy", null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String error = ProfileSettingsPolicy.passwordError(old.getText().toString(), next.getText().toString(), confirm.getText().toString());
            if (error != null) { toast(error); return; }
            FirebaseUser current = user(); if (current == null || current.getEmail() == null) return;
            Task<Void> change = current.reauthenticate(EmailAuthProvider.getCredential(current.getEmail(), old.getText().toString()))
                .continueWithTask(result -> result.isSuccessful() ? current.updatePassword(next.getText().toString()) : Tasks.forException(result.getException()));
            await(dialog, change, "Đã đổi mật khẩu.", null);
        })); dialog.show();
    }

    void privacy() {
        String[] labels = {"Danh sách bạn bè", "Người theo dõi", "Nơi làm việc", "Học vấn", "Nơi ở hiện tại", "Quê quán", "Email"};
        String[] fields = {"friends", "followers", "work", "education", "currentCity", "hometown", "email"};
        new AlertDialog.Builder(activity).setTitle("Quyền riêng tư trang cá nhân")
            .setItems(labels, (d, which) -> audience(fields[which], labels[which])).setNegativeButton("Đóng", null).show();
    }
    private void audience(String field, String label) {
        UserModel current = model.getUser().getValue();
        int initial = ProfileSettingsPolicy.audienceIndex(current == null ? "public" : current.audienceFor(field));
        int[] selected = {initial};
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Ai có thể xem " + label.toLowerCase(java.util.Locale.ROOT) + "?")
            .setSingleChoiceItems(new String[]{"Công khai", "Bạn bè", "Chỉ mình tôi"}, initial, (d, which) -> selected[0] = which)
            .setPositiveButton("Lưu", null).setNegativeButton("Hủy", null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
            await(dialog, model.updateAudience(field, ProfileSettingsPolicy.AUDIENCES[selected[0]]), "Đã lưu quyền riêng tư.", null)));
        dialog.show();
    }

    void activeStatus() {
        UserModel current = model.getUser().getValue();
        boolean active = current == null || !current.isInvisibleMode();
        int[] selected = {active ? 0 : 1};
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Trạng thái hoạt động")
            .setSingleChoiceItems(new String[]{"Hiển thị khi bạn hoạt động", "Tắt trạng thái hoạt động"}, selected[0], (d, which) -> selected[0] = which)
            .setPositiveButton("Lưu", null).setNegativeButton("Hủy", null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Map<String, Object> updates = new HashMap<>();
            com.locketapp.locket_app.core.PresenceManager.getInstance(activity).invalidatePendingStatus();
            updates.put(Constants.FIELD_USER_INVISIBLE_MODE, selected[0] == 1);
            updates.put(Constants.FIELD_USER_IS_ONLINE, selected[0] == 0);
            updates.put(Constants.FIELD_USER_LAST_ACTIVE, FieldValue.serverTimestamp());
            await(dialog, model.saveProfile(updates), "Đã cập nhật trạng thái hoạt động.", null);
        })); dialog.show();
    }

    void logout() {
        new AlertDialog.Builder(activity).setTitle("Đăng xuất?").setMessage("Bạn sẽ cần đăng nhập lại để dùng tài khoản này.")
            .setPositiveButton("Đăng xuất", (d, w) -> {
                if (accountBusy) return; accountBusy = true;
                Task<?> device = CallDeviceRegistry.unregister(activity);
                com.locketapp.locket_app.core.PresenceManager.getInstance(activity).setOnline(false);
                Task<?> token = com.google.firebase.messaging.FirebaseMessaging.getInstance().deleteToken();
                Tasks.whenAllComplete(device, token).addOnCompleteListener(unused -> leaveAccount());
                new Handler(Looper.getMainLooper()).postDelayed(this::leaveAccount, 4000);
            }).setNegativeButton("Hủy", null).show();
    }
    private void leaveAccount() {
        if (leaving) return; leaving = true;
        FirebaseAuth.getInstance().signOut();
        GoogleSignIn.getClient(activity, GoogleSignInOptions.DEFAULT_SIGN_IN).signOut();
        activity.startActivity(new Intent(activity, com.locketapp.locket_app.features.auth.AuthActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        activity.finish();
    }

    void deleteAccount() {
        new AlertDialog.Builder(activity).setTitle("Xóa tài khoản vĩnh viễn?")
            .setMessage("Tài khoản, hồ sơ và nội dung cá nhân sẽ bị xóa. Tin nhắn đã gửi trong các cuộc trò chuyện có thể vẫn còn với người nhận. Bạn cần xác thực lại trước khi xóa.")
            .setPositiveButton("Tiếp tục", (d, w) -> reauthenticateForDeletion()).setNegativeButton("Hủy", null).show();
    }
    private void reauthenticateForDeletion() {
        if (accountBusy) return;
        if (hasProvider(GoogleAuthProvider.PROVIDER_ID)) {
            pendingDelete = true; accountBusy = true;
            GoogleSignInOptions options = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestEmail().requestIdToken(activity.getString(R.string.default_web_client_id)).build();
            googleReauth.launch(GoogleSignIn.getClient(activity, options).getSignInIntent());
        } else if (hasProvider(EmailAuthProvider.PROVIDER_ID)) {
            LinearLayout layout = form(); EditText password = input(layout, "Mật khẩu hiện tại", true);
            AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Xác nhận xóa tài khoản").setView(layout)
                .setPositiveButton("Xóa tài khoản", null).setNegativeButton("Hủy", null).create();
            dialog.setOnShowListener(unused -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                FirebaseUser current = user(); if (current == null || current.getEmail() == null) return;
                if (password.getText().length() == 0) { password.setError("Nhập mật khẩu hiện tại."); return; }
                await(dialog, current.reauthenticate(EmailAuthProvider.getCredential(current.getEmail(), password.getText().toString())), "Đã xác thực.", this::deleteConfirmedAccount);
            })); dialog.show();
        } else toast("Vui lòng đăng nhập lại trước khi xóa tài khoản.");
    }
    private void deleteConfirmedAccount() {
        if (activity.isDestroyed() || activity.isFinishing()) return;
        accountBusy = true;
        android.app.ProgressDialog progress = new android.app.ProgressDialog(activity);
        deletionProgress = progress;
        progress.setMessage("Đang xóa tài khoản…"); progress.setCancelable(false); progress.show();
        String deletingUid = FirebaseAuth.getInstance().getUid();
        CallBackendClient.deleteAccount().addOnCompleteListener(result -> {
            if (progress.isShowing()) progress.dismiss(); accountBusy = false;
            if (result.isSuccessful()) {
                toast("Đã xóa tài khoản.");
                String currentUid = FirebaseAuth.getInstance().getUid();
                if (currentUid == null || currentUid.equals(deletingUid)) leaveAccount();
            }
            else fail(result.getException());
        });
    }
}
