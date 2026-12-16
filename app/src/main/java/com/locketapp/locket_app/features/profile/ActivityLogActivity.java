package com.locketapp.locket_app.features.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.locketapp.locket_app.core.Constants;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.List;

public class ActivityLogActivity extends AppCompatActivity {
    private ListenerRegistration registration;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(0xFF18191A);
        root.setPadding(20, 36, 20, 20); root.setFitsSystemWindows(true);
        TextView header = new TextView(this); header.setText("‹  Nhật ký hoạt động"); header.setTextColor(0xFFFFFFFF); header.setTextSize(22); header.setPadding(12, 16, 12, 24);
        header.setOnClickListener(v -> finish()); root.addView(header);
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        LinearLayout items = new LinearLayout(this); items.setOrientation(LinearLayout.VERTICAL); scroll.addView(items);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1)); setContentView(root);
        String uid = FirebaseAuth.getInstance().getUid(); if (uid == null) { finish(); return; }
        registration = FirebaseFirestore.getInstance().collection(Constants.COLLECTION_ACTIVITIES).whereEqualTo(Constants.FIELD_ACT_USER_ID, uid)
            .addSnapshotListener((snapshot, error) -> {
                items.removeAllViews();
                if (error != null) { row(items, "Không thể tải nhật ký. Vui lòng thử lại."); return; }
                if (snapshot == null || snapshot.isEmpty()) { row(items, "Chưa có hoạt động được ghi lại."); return; }
                List<DocumentSnapshot> documents = new ArrayList<>(snapshot.getDocuments());
                documents.sort((a, b) -> {
                    com.google.firebase.Timestamp x = a.getTimestamp(Constants.FIELD_ACT_TIMESTAMP), y = b.getTimestamp(Constants.FIELD_ACT_TIMESTAMP);
                    return x == null ? (y == null ? 0 : 1) : y == null ? -1 : y.compareTo(x);
                });
                for (DocumentSnapshot doc : documents) {
                    String action = doc.getString(Constants.FIELD_ACT_ACTION);
                    com.google.firebase.Timestamp timestamp = doc.getTimestamp(Constants.FIELD_ACT_TIMESTAMP);
                    row(items, (action == null ? "Hoạt động tài khoản" : action) + (timestamp == null ? "" : "\n" + DateFormat.getDateTimeInstance().format(timestamp.toDate())));
                }
            });
    }
    private void row(LinearLayout parent, String text) {
        TextView row = new TextView(this); row.setText(text); row.setTextColor(0xFFE4E6EB); row.setTextSize(16); row.setPadding(16, 20, 16, 20); parent.addView(row);
    }
    @Override protected void onDestroy() { if (registration != null) registration.remove(); super.onDestroy(); }
}
