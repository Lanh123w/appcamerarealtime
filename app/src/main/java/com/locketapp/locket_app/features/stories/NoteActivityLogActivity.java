package com.locketapp.locket_app.features.stories;

import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.NoteService;

public class NoteActivityLogActivity extends AppCompatActivity {
    private TextView tvLogNoteText, tvTopUserName, tvLogUserName;
    private ImageView ivTopUserAvatar, ivLogUserAvatar, btnCloseLog;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_activity_log);

        tvLogNoteText = findViewById(R.id.tvLogNoteText);
        tvTopUserName = findViewById(R.id.tvTopUserName);
        tvLogUserName = findViewById(R.id.tvLogUserName);
        ivTopUserAvatar = findViewById(R.id.ivTopUserAvatar);
        ivLogUserAvatar = findViewById(R.id.ivLogUserAvatar);
        btnCloseLog = findViewById(R.id.btnCloseLog);

        String noteContent = getIntent().getStringExtra("noteContent");
        String userName = getIntent().getStringExtra("userName");

        if (noteContent != null) {
            tvLogNoteText.setText(noteContent);
        }
        
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            String name = userName != null ? userName : (user.getDisplayName() != null ? user.getDisplayName() : "Bạn");
            tvTopUserName.setText(name);
            tvLogUserName.setText(name);

            if (user.getPhotoUrl() != null) {
                Glide.with(this).load(user.getPhotoUrl()).into(ivTopUserAvatar);
                Glide.with(this).load(user.getPhotoUrl()).into(ivLogUserAvatar);
            }

            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(user.getUid()).get()
                    .addOnSuccessListener(doc -> {
                        if (doc.exists()) {
                            String avatar = doc.getString(Constants.FIELD_USER_AVATAR_URL);
                            if (avatar != null && !avatar.isEmpty()) {
                                Glide.with(this).load(avatar).into(ivTopUserAvatar);
                                Glide.with(this).load(avatar).into(ivLogUserAvatar);
                            }
                        }
                    });
        }

        if(user == null) { finish(); return; }
        noteRegistration=FirebaseFirestore.getInstance().collection("users").document(user.getUid()).addSnapshotListener((doc,error) -> {
            if(doc != null) {
                String text=doc.getString("noteText");
                if(!NoteService.isActive(text,doc.getTimestamp("noteExpiresAt"))) { finish(); return; }
                tvLogNoteText.setText(text);
            }
        });
        findViewById(R.id.btnDeleteNoteLog).setOnClickListener(v -> new androidx.appcompat.app.AlertDialog.Builder(this).setTitle("Xóa ghi chú?")
            .setNegativeButton("Hủy",null).setPositiveButton("Xóa",(d,w) -> NoteService.getInstance().deleteNote(user.getUid()).addOnFailureListener(error -> Toast.makeText(this,"Không xóa được ghi chú.",Toast.LENGTH_LONG).show())).show());
        btnCloseLog.setOnClickListener(v -> finish());

        findViewById(R.id.btnChangeNoteLog).setOnClickListener(v -> showCreateNoteDialog());
        
        findViewById(R.id.btnViewActivityLog).setOnClickListener(v -> {
            if (user != null) {
                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(user.getUid())
                        .get()
                        .addOnSuccessListener(doc -> {
                            if (doc.exists()) {
                                java.util.List<String> viewers = (java.util.List<String>) doc.get("noteViewers");
                                if (viewers != null && !viewers.isEmpty()) {
                                    Toast.makeText(this, "Có " + viewers.size() + " người đã xem ghi chú của bạn!", Toast.LENGTH_LONG).show();
                                } else {
                                    Toast.makeText(this, "Chưa có ai xem ghi chú của bạn.", Toast.LENGTH_SHORT).show();
                                }
                            } else {
                                Toast.makeText(this, "Chưa có ai xem ghi chú của bạn.", Toast.LENGTH_SHORT).show();
                            }
                        })
                        .addOnFailureListener(e -> Toast.makeText(this, "Chưa có ai xem ghi chú.", Toast.LENGTH_SHORT).show());
            }
        });
    }

    private void showCreateNoteDialog() { NoteEditor.show(this,tvLogNoteText.getText().toString(),null); }
    private com.google.firebase.firestore.ListenerRegistration noteRegistration;
    @Override protected void onDestroy() { if(noteRegistration != null) noteRegistration.remove(); super.onDestroy(); }
}
