package com.locketapp.locket_app.features.friends;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.databinding.ActivityFriendListBinding;
import java.util.ArrayList;
import java.util.List;

public class FriendListActivity extends AppCompatActivity {
    private ActivityFriendListBinding binding;
    private FriendListAdapter adapter;
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final String myUid = FirebaseAuth.getInstance().getUid();
    private String relationship = Constants.FIELD_USER_FRIENDS;
    private com.google.firebase.firestore.ListenerRegistration registration;
    private int generation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityFriendListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        if ("followers".equals(getIntent().getStringExtra("relationship"))) relationship = Constants.FIELD_USER_FOLLOWERS;

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayShowTitleEnabled(true);
            getSupportActionBar().setTitle(Constants.FIELD_USER_FOLLOWERS.equals(relationship) ? "Người theo dõi" : "Danh sách bạn bè");
        }
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        binding.rvFriends.setLayoutManager(new LinearLayoutManager(this));
        adapter = new FriendListAdapter(new ArrayList<>());
        binding.rvFriends.setAdapter(adapter);

        binding.etSearch.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { adapter.getFilter().filter(s); }
            @Override public void afterTextChanged(Editable s) {}
        });

        loadFriends();
    }

    private void loadFriends() {
        if (myUid == null) return;
        if (Constants.FIELD_USER_FOLLOWERS.equals(relationship)) {
            registration = db.collection(Constants.COLLECTION_USERS).whereArrayContains("following",myUid).addSnapshotListener((snapshot,error) -> {
                if (snapshot == null || isFinishing() || isDestroyed()) return;
                List<UserModel> users = new ArrayList<>();
                for (com.google.firebase.firestore.DocumentSnapshot doc : snapshot) {
                    UserModel user = com.locketapp.locket_app.core.services.UserDirectory.from(doc);
                    if (user != null) users.add(user);
                }
                adapter.updateList(users); adapter.getFilter().filter(binding.etSearch.getText());
            });
            return;
        }
        registration = db.collection(Constants.COLLECTION_USERS).document(myUid).addSnapshotListener((snapshot, error) -> {
            if (snapshot == null || !snapshot.exists()) return;
            int request = ++generation;
            List<String> friends = (List<String>) snapshot.get(relationship);
            if (friends != null && !friends.isEmpty()) {
                List<List<String>> partitions = new ArrayList<>();
                for (int i = 0; i < friends.size(); i += 10) {
                    partitions.add(friends.subList(i, Math.min(i + 10, friends.size())));
                }
                
                List<UserModel> allFriends = new ArrayList<>();
                final int totalPartitions = partitions.size();
                final int[] loadedCount = {0};
                
                for (List<String> part : partitions) {
                    db.collection(Constants.COLLECTION_USERS).whereIn(com.google.firebase.firestore.FieldPath.documentId(), part).get()
                            .addOnSuccessListener(q -> {
                                if (q != null) {
                                    for (com.google.firebase.firestore.DocumentSnapshot doc : q.getDocuments()) {
                                        UserModel user = doc.toObject(UserModel.class);
                                        if (user != null) { user.setUid(doc.getId()); allFriends.add(user); }
                                    }
                                }
                                loadedCount[0]++;
                                if (loadedCount[0] == totalPartitions) {
                                    if (request == generation && !isFinishing() && !isDestroyed()) {
                                        adapter.updateList(allFriends);
                                        adapter.getFilter().filter(binding.etSearch.getText());
                                    }
                                }
                            })
                            .addOnFailureListener(e -> {
                                loadedCount[0]++;
                                if (loadedCount[0] == totalPartitions) {
                                    if (request == generation && !isFinishing() && !isDestroyed()) {
                                        adapter.updateList(allFriends);
                                    }
                                }
                            });
                }
            } else {
                adapter.updateList(new ArrayList<>());
            }
        });
    }
    @Override protected void onDestroy() {
        if (registration != null) registration.remove();
        super.onDestroy();
    }
}
