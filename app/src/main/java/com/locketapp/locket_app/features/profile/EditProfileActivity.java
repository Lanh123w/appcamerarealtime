package com.locketapp.locket_app.features.profile;

import android.os.Bundle;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import com.bumptech.glide.Glide;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.databinding.ActivityEditProfileBinding;
import java.util.HashMap;
import java.util.Map;

public class EditProfileActivity extends AppCompatActivity {
    private ActivityEditProfileBinding binding;
    private ProfileViewModel viewModel;
    private boolean initialized, uploading, saving;
    private String original;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityEditProfileBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        viewModel = new ViewModelProvider(this).get(ProfileViewModel.class);
        initialized = state != null && state.getBoolean("profile_initialized");
        original = state == null ? null : state.getString("profile_original");
        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayShowTitleEnabled(false);
        binding.toolbar.setNavigationOnClickListener(v -> confirmLeave());
        getOnBackPressedDispatcher().addCallback(this, new androidx.activity.OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { confirmLeave(); }
        });
        android.widget.ArrayAdapter<String> options = new android.widget.ArrayAdapter<>(this,
                android.R.layout.simple_spinner_dropdown_item, new String[]{"Công khai", "Bạn bè", "Chỉ mình tôi"});
        binding.spinnerWorkPrivacy.setAdapter(options);
        binding.spinnerEduPrivacy.setAdapter(options);
        binding.spinnerCityPrivacy.setAdapter(options);
        binding.spinnerHometownPrivacy.setAdapter(options);
        binding.btnSaveProfile.setEnabled(false);
        viewModel.getUser().observe(this, user -> {
            if (user == null) return;
            if (!initialized) {
                initialized = true;
                binding.etDisplayName.setText(user.getDisplayName());
                binding.etBio.setText(user.getBio());
                binding.etWork.setText(user.getWork());
                binding.etEducation.setText(user.getEducation());
                binding.etCurrentCity.setText(user.getCurrentCity());
                binding.etHometown.setText(user.getHometown());
                binding.spinnerWorkPrivacy.setSelection(ProfileSettingsPolicy.audienceIndex(user.audienceFor("work")));
                binding.spinnerEduPrivacy.setSelection(ProfileSettingsPolicy.audienceIndex(user.audienceFor("education")));
                binding.spinnerCityPrivacy.setSelection(ProfileSettingsPolicy.audienceIndex(user.audienceFor("currentCity")));
                binding.spinnerHometownPrivacy.setSelection(ProfileSettingsPolicy.audienceIndex(user.audienceFor("hometown")));
                original = signature();
            }
            binding.btnSaveProfile.setEnabled(!uploading && !saving);
            Glide.with(this).load(user.getAvatarUrl()).placeholder(com.locketapp.locket_app.R.drawable.default_avatar).into(binding.ivEditAvatar);
            Glide.with(this).load(user.getCoverUrl()).into(binding.ivEditCover);
        });
        binding.btnSaveProfile.setOnClickListener(v -> save());
        binding.btnEditAvatar.setOnClickListener(v -> { if (!uploading) avatarPicker.launch("image/*"); });
        binding.btnEditCover.setOnClickListener(v -> { if (!uploading) coverPicker.launch("image/*"); });
        binding.btnEditBio.setOnClickListener(v -> { binding.etBio.requestFocus(); ((android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(binding.etBio, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT); });
    }

    private final androidx.activity.result.ActivityResultLauncher<String> avatarPicker = registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> { if (uri != null) upload(uri, true); });
    private final androidx.activity.result.ActivityResultLauncher<String> coverPicker = registerForActivityResult(
        new androidx.activity.result.contract.ActivityResultContracts.GetContent(), uri -> { if (uri != null) upload(uri, false); });

    private void upload(android.net.Uri uri, boolean avatar) {
        if (uploading) return;
        uploading = true; binding.btnSaveProfile.setEnabled(false);
        Toast.makeText(this, "Đang tải ảnh lên…", Toast.LENGTH_SHORT).show();
        ProfileImageUploader.upload(this, uri, avatar ? "avatars" : "covers").continueWithTask(task -> {
            if (!task.isSuccessful()) return com.google.android.gms.tasks.Tasks.forException(task.getException());
            Map<String, Object> fields = new HashMap<>();
            fields.put(avatar ? Constants.FIELD_USER_AVATAR_URL : Constants.FIELD_USER_COVER_URL, task.getResult());
            return viewModel.saveProfile(fields);
        }).addOnCompleteListener(this, result -> {
            uploading = false; binding.btnSaveProfile.setEnabled(!saving && initialized);
            Toast.makeText(this, result.isSuccessful() ? "Đã cập nhật ảnh." : "Không thể lưu ảnh. Vui lòng thử lại.", Toast.LENGTH_LONG).show();
        });
    }

    private void save() {
        if (uploading || saving || !initialized) return;
        String name;
        try { name = ProfileSettingsPolicy.validateName(binding.etDisplayName.getText().toString()); }
        catch (IllegalArgumentException error) { binding.etDisplayName.setError(error.getMessage()); return; }
        if (binding.etBio.length() > 500) { binding.etBio.setError("Tiểu sử tối đa 500 ký tự."); return; }
        Map<String, Object> fields = new HashMap<>();
        fields.put(Constants.FIELD_USER_DISPLAY_NAME, name);
        fields.put(Constants.FIELD_USER_BIO, binding.etBio.getText().toString().trim());
        fields.put(Constants.FIELD_USER_WORK, binding.etWork.getText().toString().trim());
        fields.put(Constants.FIELD_USER_EDUCATION, binding.etEducation.getText().toString().trim());
        fields.put(Constants.FIELD_USER_CURRENT_CITY, binding.etCurrentCity.getText().toString().trim());
        fields.put(Constants.FIELD_USER_HOMETOWN, binding.etHometown.getText().toString().trim());
        fields.put("profilePrivacy.work", ProfileSettingsPolicy.AUDIENCES[binding.spinnerWorkPrivacy.getSelectedItemPosition()]);
        fields.put("profilePrivacy.education", ProfileSettingsPolicy.AUDIENCES[binding.spinnerEduPrivacy.getSelectedItemPosition()]);
        fields.put("profilePrivacy.currentCity", ProfileSettingsPolicy.AUDIENCES[binding.spinnerCityPrivacy.getSelectedItemPosition()]);
        fields.put("profilePrivacy.hometown", ProfileSettingsPolicy.AUDIENCES[binding.spinnerHometownPrivacy.getSelectedItemPosition()]);
        saving = true; binding.btnSaveProfile.setEnabled(false);
        viewModel.saveProfile(fields).addOnCompleteListener(this, result -> {
            saving = false; binding.btnSaveProfile.setEnabled(true);
            if (result.isSuccessful()) { Toast.makeText(this, "Đã lưu thay đổi.", Toast.LENGTH_SHORT).show(); finish(); }
            else Toast.makeText(this, "Không thể lưu. Nội dung đang nhập vẫn được giữ lại.", Toast.LENGTH_LONG).show();
        });
    }
    private String signature() {
        return binding.etDisplayName.getText() + "\n" + binding.etBio.getText() + "\n" + binding.etWork.getText() + "\n"
            + binding.etEducation.getText() + "\n" + binding.etCurrentCity.getText() + "\n" + binding.etHometown.getText() + "\n"
            + binding.spinnerWorkPrivacy.getSelectedItemPosition() + binding.spinnerEduPrivacy.getSelectedItemPosition()
            + binding.spinnerCityPrivacy.getSelectedItemPosition() + binding.spinnerHometownPrivacy.getSelectedItemPosition();
    }
    private void confirmLeave() {
        if (saving || uploading) {
            new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Đang lưu thay đổi")
                .setMessage("Bạn có thể đóng màn hình. Thao tác đã gửi vẫn tiếp tục khi có kết nối.")
                .setPositiveButton("Đóng màn hình", (d, w) -> finish()).setNegativeButton("Tiếp tục chờ", null).show();
            return;
        }
        if (original == null || original.equals(signature())) { finish(); return; }
        new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Bỏ thay đổi?")
            .setMessage("Các thông tin chưa lưu sẽ bị mất.").setPositiveButton("Bỏ thay đổi", (d, w) -> finish())
            .setNegativeButton("Tiếp tục chỉnh sửa", null).show();
    }
    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state); state.putBoolean("profile_initialized", initialized); state.putString("profile_original", original);
    }
}
