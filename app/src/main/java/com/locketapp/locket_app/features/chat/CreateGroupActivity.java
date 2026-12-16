package com.locketapp.locket_app.features.chat;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.UserModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CreateGroupActivity extends AppCompatActivity {
    private EditText etGroupName;
    private TextView tvSelectedCount, btnCreateGroupAction;
    private RecyclerView rvFriendSelectionList;
    private SelectFriendAdapter adapter;

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final String myUid = FirebaseAuth.getInstance().getUid();
    private final List<UserModel> friendsList = new ArrayList<>();
    private final Set<String> selectedUids = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_group);

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        etGroupName = findViewById(R.id.etGroupName);
        tvSelectedCount = findViewById(R.id.tvSelectedCount);
        btnCreateGroupAction = findViewById(R.id.btnCreateGroupAction);
        rvFriendSelectionList = findViewById(R.id.rvFriendSelectionList);

        rvFriendSelectionList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SelectFriendAdapter();
        rvFriendSelectionList.setAdapter(adapter);

        btnCreateGroupAction.setOnClickListener(v -> createGroupChat());

        loadFriends();
    }

    private void loadFriends() {
        if (myUid == null) return;
        db.collection(Constants.COLLECTION_USERS).document(myUid).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        List<String> friendUids = (List<String>) snapshot.get(Constants.FIELD_USER_FRIENDS);
                        if (friendUids != null && !friendUids.isEmpty()) {
                            List<String> subList = friendUids.size() > 99 ? friendUids.subList(0, 99) : friendUids;
                            db.collection(Constants.COLLECTION_USERS)
                                    .whereIn(com.google.firebase.firestore.FieldPath.documentId(), subList)
                                    .get()
                                    .addOnSuccessListener(q -> {
                                        friendsList.clear();
                                        friendsList.addAll(q.toObjects(UserModel.class));
                                        adapter.notifyDataSetChanged();
                                    });
                        }
                    }
                });
    }

    private void createGroupChat() {
        String groupName = etGroupName.getText().toString().trim();
        if (groupName.isEmpty()) {
            Toast.makeText(this, "Vui lòng nhập tên nhóm chat", Toast.LENGTH_SHORT).show();
            return;
        }

        if (selectedUids.isEmpty()) {
            Toast.makeText(this, "Vui lòng chọn ít nhất 1 thành viên", Toast.LENGTH_SHORT).show();
            return;
        }

        if (selectedUids.size() > 99) {
            Toast.makeText(this, "Một nhóm tối đa 100 người (bao gồm quản trị viên)", Toast.LENGTH_SHORT).show();
            return;
        }

        List<String> participants = new ArrayList<>();
        participants.add(myUid);
        participants.addAll(selectedUids);

        List<String> adminUids = new ArrayList<>();
        adminUids.add(myUid);

        Map<String, String> memberRoles = new HashMap<>();
        memberRoles.put(myUid, "ADMIN");
        for (String uid : selectedUids) {
            memberRoles.put(uid, "MEMBER");
        }

        Map<String, Object> groupData = new HashMap<>();
        groupData.put("isGroup", true);
        groupData.put(Constants.FIELD_CHAT_OTHER_USER_NAME, groupName);
        groupData.put("groupName", groupName);
        groupData.put(Constants.FIELD_CHAT_PARTICIPANTS, participants);
        groupData.put("adminUids", adminUids);
        groupData.put("memberRoles", memberRoles);
        groupData.put(Constants.FIELD_CHAT_LAST_MESSAGE, "Nhóm chat đã được tạo");
        groupData.put(Constants.FIELD_CHAT_LAST_SENDER_ID, myUid);
        groupData.put(Constants.FIELD_CHAT_CREATED_AT, FieldValue.serverTimestamp());

        btnCreateGroupAction.setEnabled(false);
        db.collection(Constants.COLLECTION_CHATS).add(groupData)
                .addOnSuccessListener(doc -> {
                    Toast.makeText(this, "Đã tạo nhóm " + groupName + " thành công! 🎉", Toast.LENGTH_SHORT).show();
                    ChatDetailActivity.start(this, doc.getId(), "", groupName);
                    finish();
                })
                .addOnFailureListener(e -> {
                    btnCreateGroupAction.setEnabled(true);
                    Toast.makeText(this, "Lỗi tạo nhóm: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private class SelectFriendAdapter extends RecyclerView.Adapter<SelectFriendAdapter.ViewHolder> {
        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_select_friend, parent, false);
            return new ViewHolder(v);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            UserModel user = friendsList.get(position);
            String name = user.getDisplayName() != null ? user.getDisplayName() : "Bạn bè";
            holder.tvName.setText(name);

            if (user.getAvatarUrl() != null && !user.getAvatarUrl().isEmpty()) {
                Glide.with(CreateGroupActivity.this).load(user.getAvatarUrl()).into(holder.ivAvatar);
            }

            boolean isSelected = selectedUids.contains(user.getUid());
            holder.cbSelect.setChecked(isSelected);

            holder.itemView.setOnClickListener(v -> {
                if (isSelected) {
                    selectedUids.remove(user.getUid());
                } else {
                    if (selectedUids.size() >= 99) {
                        Toast.makeText(CreateGroupActivity.this, "Tối đa 100 người trong nhóm!", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    selectedUids.add(user.getUid());
                }
                tvSelectedCount.setText("Đã chọn " + selectedUids.size() + "/99 thành viên");
                notifyItemChanged(position);
            });
        }

        @Override public int getItemCount() { return friendsList.size(); }

        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView ivAvatar;
            TextView tvName;
            CheckBox cbSelect;

            ViewHolder(View v) {
                super(v);
                ivAvatar = v.findViewById(R.id.ivSelectAvatar);
                tvName = v.findViewById(R.id.tvSelectName);
                cbSelect = v.findViewById(R.id.cbSelectFriend);
            }
        }
    }
}
