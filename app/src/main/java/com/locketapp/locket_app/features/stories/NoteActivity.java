package com.locketapp.locket_app.features.stories;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.locketapp.locket_app.databinding.ActivityNoteBinding;

public class NoteActivity extends AppCompatActivity {
    private ActivityNoteBinding binding;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityNoteBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        String noteContent = getIntent().getStringExtra("noteContent");
        String userName = getIntent().getStringExtra("userName");
        String avatarUrl = getIntent().getStringExtra("avatarUrl");

        if (noteContent != null) {
            binding.tvNoteContent.setText(noteContent);
        }
        if (userName != null) {
            binding.tvNoteUserName.setText(userName);
        }
        if (avatarUrl != null && !avatarUrl.isEmpty()) {
            Glide.with(this).load(avatarUrl).into(binding.ivNoteAvatar);
        }

        binding.btnClose.setOnClickListener(v -> finish());
        binding.btnViewActivity.setOnClickListener(v -> {
            Intent intent = new Intent(this, NoteActivityLogActivity.class);
            intent.putExtra("noteContent", noteContent);
            intent.putExtra("userName", userName);
            intent.putExtra("avatarUrl", avatarUrl);
            startActivity(intent);
        });

        // Bấm vào nút "Thay ghi chú" -> Đóng màn hình hiện tại và mở dialog tạo ghi chú mới
        binding.btnChangeNote.setOnClickListener(v -> {
            setResult(RESULT_OK);
            finish();
        });
    }
}
