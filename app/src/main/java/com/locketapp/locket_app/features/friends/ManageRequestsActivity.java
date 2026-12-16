package com.locketapp.locket_app.features.friends;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.locketapp.locket_app.core.services.FriendLinkService;
import com.locketapp.locket_app.core.services.RelationshipObserver;
import com.locketapp.locket_app.core.services.UserDirectory;
import com.locketapp.locket_app.data.model.UserModel;
import com.locketapp.locket_app.databinding.ActivityManageRequestsBinding;
import java.util.ArrayList;
import java.util.List;

public class ManageRequestsActivity extends AppCompatActivity {
    private ActivityManageRequestsBinding binding;
    private FriendRequestsAdapter receivedAdapter, sentAdapter;
    private FriendListAdapter followersAdapter;
    private RelationshipObserver observer;
    private String myUid;
    private int tab, sentGeneration, receivedCount, sentCount, followersCount;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        binding = ActivityManageRequestsBinding.inflate(getLayoutInflater()); setContentView(binding.getRoot());
        myUid = FirebaseAuth.getInstance().getUid(); if (myUid == null) { finish(); return; }
        setSupportActionBar(binding.toolbar); binding.toolbar.setNavigationOnClickListener(v -> finish());
        tab = state == null ? 0 : state.getInt("requests_tab");
        FriendRequestsAdapter.OnRequestActionListener actions = new FriendRequestsAdapter.OnRequestActionListener() {
            @Override public void onAccept(UserModel user) { perform(user.getUid(), FriendLinkService.getInstance().acceptFriendRequest(myUid,user.getUid()), "Đã chấp nhận lời mời."); }
            @Override public void onReject(UserModel user) { perform(user.getUid(), FriendLinkService.getInstance().rejectFriendRequest(myUid,user.getUid()), "Đã xóa lời mời."); }
            @Override public void onCancelSent(UserModel user) { perform(user.getUid(), FriendLinkService.getInstance().cancelSentRequest(myUid,user.getUid()), "Đã hủy lời mời đã gửi."); }
        };
        receivedAdapter = new FriendRequestsAdapter(new ArrayList<>(), false, actions);
        sentAdapter = new FriendRequestsAdapter(new ArrayList<>(), true, actions);
        followersAdapter = new FriendListAdapter(new ArrayList<>());
        binding.rvReceived.setLayoutManager(new LinearLayoutManager(this)); binding.rvReceived.setAdapter(receivedAdapter);
        binding.rvSent.setLayoutManager(new LinearLayoutManager(this)); binding.rvSent.setAdapter(sentAdapter);
        binding.rvFollowers.setLayoutManager(new LinearLayoutManager(this)); binding.rvFollowers.setAdapter(followersAdapter);
        binding.btnTabReceived.setOnClickListener(v -> { tab = 0; render(); });
        binding.btnTabSent.setOnClickListener(v -> { tab = 1; render(); });
        binding.btnTabFollowers.setOnClickListener(v -> { tab = 2; render(); });
        render();
        observer = new RelationshipObserver(myUid, new RelationshipObserver.Listener() {
            @Override public void ownChanged(UserModel own) {
                int request = ++sentGeneration;
                List<String> ids = new ArrayList<>();
                if (own.getFriendRequestsSent() != null) for (String uid : own.getFriendRequestsSent())
                    if (!uid.equals(myUid) && (own.getFriends() == null || !own.getFriends().contains(uid))) ids.add(uid);
                UserDirectory.load(ids).addOnCompleteListener(result -> {
                    if (isDestroyed() || request != sentGeneration) return;
                    if (result.isSuccessful()) { sentAdapter.updateList(result.getResult()); sentCount = result.getResult().size(); render(); }
                    else error(result.getException());
                });
            }
            @Override public void receivedChanged(List<UserModel> users) { receivedAdapter.updateList(users); receivedCount = users.size(); render(); }
            @Override public void followersChanged(List<UserModel> users) { followersAdapter.updateList(users); followersCount = users.size(); render(); }
            @Override public void error(Exception error) { showError(error); }
        });
    }
    private void render() {
        binding.rvReceived.setVisibility(tab == 0 ? View.VISIBLE : View.GONE);
        binding.rvSent.setVisibility(tab == 1 ? View.VISIBLE : View.GONE);
        binding.rvFollowers.setVisibility(tab == 2 ? View.VISIBLE : View.GONE);
        binding.btnTabReceived.setText("Lời mời (" + receivedCount + ")"); binding.btnTabSent.setText("Đã gửi (" + sentCount + ")");
        binding.btnTabFollowers.setText("Theo dõi (" + followersCount + ")");
        android.widget.Button[] buttons = {binding.btnTabReceived,binding.btnTabSent,binding.btnTabFollowers};
        for (int i = 0; i < buttons.length; i++) buttons[i].setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.parseColor(i == tab ? "#2D88FF" : "#3A3B3C")));
        int count = tab == 0 ? receivedCount : tab == 1 ? sentCount : followersCount;
        binding.tvRequestsState.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
        binding.tvRequestsState.setText(tab == 0 ? "Không có lời mời kết bạn." : tab == 1 ? "Bạn chưa gửi lời mời nào." : "Chưa có người theo dõi.");
    }
    private void perform(String uid, Task<?> task, String message) {
        receivedAdapter.setBusy(uid,true); sentAdapter.setBusy(uid,true);
        task.addOnCompleteListener(result -> {
            if (isDestroyed()) return;
            receivedAdapter.setBusy(uid,false); sentAdapter.setBusy(uid,false);
            if (result.isSuccessful()) Toast.makeText(this,message,Toast.LENGTH_SHORT).show(); else showError(result.getException());
        });
    }
    private void showError(Exception error) {
        android.util.Log.w("FriendRequests","Request failed",error);
        Toast.makeText(this,error instanceof IllegalArgumentException ? error.getMessage() : "Không thể cập nhật. Kiểm tra mạng và thử lại.",Toast.LENGTH_LONG).show();
    }
    @Override protected void onSaveInstanceState(Bundle state) { super.onSaveInstanceState(state); state.putInt("requests_tab",tab); }
    @Override protected void onDestroy() { if (observer != null) observer.close(); super.onDestroy(); }
}