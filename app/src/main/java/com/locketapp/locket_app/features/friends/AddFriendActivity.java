package com.locketapp.locket_app.features.friends;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.locketapp.locket_app.core.services.FriendLinkService;
import com.locketapp.locket_app.core.services.RelationshipObserver;
import com.locketapp.locket_app.core.services.RelationshipPolicy;
import com.locketapp.locket_app.core.services.UserDirectory;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.databinding.ActivityAddFriendBinding;
import java.util.ArrayList;
import java.util.List;

public class AddFriendActivity extends AppCompatActivity {
    private ActivityAddFriendBinding binding;
    private String myUid;
    private UserModel own;
    private FriendRequestsAdapter requestsAdapter, searchAdapter;
    private RelationshipObserver observer;
    private final List<UserModel> directory = new ArrayList<>();
    private boolean directoryLoaded;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); binding = ActivityAddFriendBinding.inflate(getLayoutInflater()); setContentView(binding.getRoot());
        myUid = FirebaseAuth.getInstance().getUid(); if (myUid == null) { finish(); return; }
        setSupportActionBar(binding.toolbar); binding.toolbar.setNavigationOnClickListener(v -> finish());
        FriendRequestsAdapter.OnRequestActionListener actions = new FriendRequestsAdapter.OnRequestActionListener() {
            @Override public void onAccept(UserModel user) {
                boolean received = RelationshipPolicy.contains(user.getFriendRequestsSent(),myUid);
                if (received) perform(user.getUid(),FriendLinkService.getInstance().acceptFriendRequest(myUid,user.getUid()),"Đã chấp nhận lời mời.");
                else perform(user.getUid(),FriendLinkService.getInstance().sendFriendRequest(myUid,user.getUid()),"Đã gửi lời mời kết bạn.");
            }
            @Override public void onReject(UserModel user) { perform(user.getUid(),FriendLinkService.getInstance().rejectFriendRequest(myUid,user.getUid()),"Đã xóa lời mời."); }
            @Override public void onCancelSent(UserModel user) { perform(user.getUid(),FriendLinkService.getInstance().cancelSentRequest(myUid,user.getUid()),"Đã hủy lời mời."); }
        };
        requestsAdapter = new FriendRequestsAdapter(new ArrayList<>(),false,actions);
        searchAdapter = new FriendRequestsAdapter(new ArrayList<>(),false,actions); searchAdapter.setSearchMode(true);
        binding.rvFriendRequests.setLayoutManager(new LinearLayoutManager(this)); binding.rvFriendRequests.setAdapter(requestsAdapter);
        binding.rvSearchResults.setLayoutManager(new LinearLayoutManager(this)); binding.rvSearchResults.setAdapter(searchAdapter);
        observer = new RelationshipObserver(myUid,new RelationshipObserver.Listener() {
            @Override public void ownChanged(UserModel user) { own = user; searchAdapter.setViewer(user); binding.tvMyCode.setText(user.getFriendLinkCode() == null ? "Đang tạo mã…" : user.getFriendLinkCode()); }
            @Override public void receivedChanged(List<UserModel> users) {
                requestsAdapter.updateList(users); binding.tvEmptyRequests.setVisibility(users.isEmpty() ? View.VISIBLE : View.GONE);
                for (UserModel cached : directory) if (cached.getFriendRequestsSent() != null) cached.getFriendRequestsSent().remove(myUid);
                for (UserModel received : users) for (int i = 0; i < directory.size(); i++) if (directory.get(i).getUid().equals(received.getUid())) directory.set(i,received);
                filter();
            }
            @Override public void followersChanged(List<UserModel> users) {}
            @Override public void error(Exception error) { fail(error); }
        });
        FirebaseFirestore.getInstance().collection("users").document(myUid).get().addOnSuccessListener(doc -> {
            if (doc.getString("friendLinkCode") == null) FriendLinkService.getInstance().generateFriendCode().addOnSuccessListener(code ->
                doc.getReference().update("friendLinkCode",code)).addOnFailureListener(this::fail);
        });
        binding.etFriendCode.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void afterTextChanged(android.text.Editable s) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) { loadDirectory(); filter(); }
        });
        binding.btnAddFriend.setText("Tìm kiếm / gửi lời mời");
        binding.btnAddFriend.setOnClickListener(v -> {
            String input = binding.etFriendCode.getText().toString().trim();
            if (input.isEmpty()) { binding.etFriendCode.setError("Nhập tên hoặc mã kết bạn."); return; }
            loadDirectory(); filter();
            if (input.matches("[A-Za-z0-9]{8}")) {
                binding.btnAddFriend.setEnabled(false);
                FriendLinkService.getInstance().addFriendByCode(myUid,input).addOnCompleteListener(result -> {
                    if (isDestroyed()) return; binding.btnAddFriend.setEnabled(true);
                    if (result.isSuccessful()) Toast.makeText(this,result.getResult(),Toast.LENGTH_LONG).show(); else fail(result.getException());
                });
            }
        });
        binding.btnCopyCode.setOnClickListener(v -> {
            String code = own == null ? null : own.getFriendLinkCode(); if (code == null) return;
            ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Mã kết bạn",code));
            Toast.makeText(this,"Đã sao chép mã kết bạn.",Toast.LENGTH_SHORT).show();
        });
        binding.btnShareCode.setOnClickListener(v -> {
            String code = own == null ? null : own.getFriendLinkCode(); if (code == null) return;
            startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT,"Kết bạn với mình trên CMRREALTIME. Nhập mã: " + code + "\nlocket://add?code=" + code),"Chia sẻ mã kết bạn"));
        });
        if (state == null) handleLink(getIntent());
    }
    private void loadDirectory() {
        if (directoryLoaded) return; directoryLoaded = true;
        FirebaseFirestore.getInstance().collection("users").get().addOnCompleteListener(result -> {
            if (isDestroyed()) return;
            if (!result.isSuccessful()) { directoryLoaded = false; fail(result.getException()); return; }
            directory.clear();
            for (com.google.firebase.firestore.DocumentSnapshot doc : result.getResult()) {
                UserModel user = UserDirectory.from(doc); if (user != null && !myUid.equals(user.getUid())) directory.add(user);
            }
            filter();
        });
    }
    private void filter() {
        String query = binding.etFriendCode.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
        List<UserModel> result = new ArrayList<>();
        for (UserModel user : directory) if (String.valueOf(user.getDisplayName()).toLowerCase(java.util.Locale.ROOT).contains(query)
            || String.valueOf(user.getFriendLinkCode()).toLowerCase(java.util.Locale.ROOT).contains(query)) result.add(user);
        searchAdapter.updateList(result); binding.rvSearchResults.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
    }
    private void perform(String uid,Task<?> task,String message) {
        requestsAdapter.setBusy(uid,true); searchAdapter.setBusy(uid,true);
        task.addOnCompleteListener(result -> {
            if (isDestroyed()) return; requestsAdapter.setBusy(uid,false); searchAdapter.setBusy(uid,false);
            if (result.isSuccessful()) Toast.makeText(this,message,Toast.LENGTH_SHORT).show(); else fail(result.getException());
        });
    }
    private void fail(Exception error) {
        android.util.Log.w("AddFriend","Action failed",error);
        Toast.makeText(this,error instanceof IllegalArgumentException ? error.getMessage() : "Không thể tải hoặc cập nhật. Kiểm tra mạng và thử lại.",Toast.LENGTH_LONG).show();
    }
    private void handleLink(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        String code = intent.getData().getQueryParameter("code");
        if (code != null) { binding.etFriendCode.setText(code); }
    }
    @Override protected void onNewIntent(Intent intent) { super.onNewIntent(intent); setIntent(intent); handleLink(intent); }
    @Override protected void onDestroy() { if(observer != null) observer.close(); super.onDestroy(); }
}