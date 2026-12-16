package com.locketapp.locket_app.features.chat;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.core.services.NoteService;
import com.locketapp.locket_app.data.model.ConversationModel;
import com.locketapp.locket_app.databinding.FragmentChatListBinding;
import com.locketapp.locket_app.features.stories.CreateStoryActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

public class ChatListFragment extends Fragment {
    private FragmentChatListBinding binding;
    private ConversationAdapter adapter;
    private StoryTrayAdapter storyAdapter;

    private final java.util.List<com.google.firebase.firestore.ListenerRegistration> registrations = new ArrayList<>();
    private com.google.firebase.firestore.ListenerRegistration storiesRegistration;
    private List<ConversationModel> allConversations = new ArrayList<>();
    private List<com.locketapp.locket_app.data.model.UserModel> allFriends = new ArrayList<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentChatListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupRecyclerView();
        setupNoteButton();
        setupSearch();
        checkEmptyState();
        loadFriendsForSearch();
    }

    private void checkEmptyState() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        if (user != null) {
            registrations.add(FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                    .document(user.getUid())
                    .addSnapshotListener((doc, e) -> {
                        if (binding != null && doc != null && doc.exists()) {
                            String avatarUrl = doc.getString(Constants.FIELD_USER_AVATAR_URL);
                            if (avatarUrl != null && !avatarUrl.isEmpty() && binding.ivChatHeaderAvatar != null) {
                                Glide.with(this).load(avatarUrl).circleCrop().placeholder(com.locketapp.locket_app.R.drawable.default_avatar).error(com.locketapp.locket_app.R.drawable.default_avatar).into(binding.ivChatHeaderAvatar);
                            }
                        }
                    }));
        }
        
        registrations.add(FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS)
                .whereArrayContains(Constants.FIELD_CHAT_PARTICIPANTS, user.getUid())
                .addSnapshotListener((value, error) -> {
                    if (value != null) {
                        allConversations.clear();
                        for (QueryDocumentSnapshot doc : value) {
                            java.util.List<String> hidden = (java.util.List<String>) doc.get("hiddenBy");
                            if(hidden != null && hidden.contains(user.getUid())) continue;
                            ConversationModel model = doc.toObject(ConversationModel.class);
                            model.setId(doc.getId());
                            allConversations.add(model);
                        }

                        // Sắp xếp chuẩn: Tin ghim nằm đầu tiên -> Tiếp theo đến thời gian mới nhất
                        java.util.Collections.sort(allConversations, (a, b) -> {
                            boolean aPinned = user != null && a.getPinnedBy() != null && a.getPinnedBy().contains(user.getUid());
                            boolean bPinned = user != null && b.getPinnedBy() != null && b.getPinnedBy().contains(user.getUid());
                            if (aPinned != bPinned) {
                                return aPinned ? -1 : 1;
                            }
                            if (a.getLastTimestamp() == null || b.getLastTimestamp() == null) return 0;
                            return b.getLastTimestamp().compareTo(a.getLastTimestamp());
                        });

                        renderSearch();
                    }
                }));
    }
    private boolean directoryLoading, directoryLoaded;
    private void loadFriendsForSearch() {
        if (directoryLoading || directoryLoaded || FirebaseAuth.getInstance().getUid() == null) return;
        directoryLoading = true;
        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).get().addOnCompleteListener(result -> {
            directoryLoading = false;
            if (binding == null) return;
            if (!result.isSuccessful()) return;
            directoryLoaded = true; allFriends.clear();
            String me = FirebaseAuth.getInstance().getUid();
            for (com.google.firebase.firestore.DocumentSnapshot doc : result.getResult()) {
                com.locketapp.locket_app.data.model.UserModel user = com.locketapp.locket_app.core.services.UserDirectory.from(doc);
                if (user != null && !doc.getId().equals(me)) allFriends.add(user);
            }
            renderSearch();
        });
    }
    private void renderSearch() {
        if (binding == null) return;
        String query = binding.etSearchChat.getText().toString().trim().toLowerCase(java.util.Locale.ROOT);
        if (query.isEmpty()) { adapter.updateList(allConversations); return; }
        String me = FirebaseAuth.getInstance().getUid();
        List<ConversationModel> result = new ArrayList<>();
        java.util.Set<String> included = new java.util.HashSet<>();
        for (ConversationModel chat : allConversations) {
            if (String.valueOf(chat.getOtherUserName()).toLowerCase(java.util.Locale.ROOT).contains(query)) {
                result.add(chat);
                if (chat.getParticipants() != null && chat.getParticipants().size() == 2) for (String uid : chat.getParticipants()) if (!uid.equals(me)) included.add(uid);
            }
        }
        for (com.locketapp.locket_app.data.model.UserModel user : allFriends) {
            if (included.contains(user.getUid()) || !String.valueOf(user.getDisplayName()).toLowerCase(java.util.Locale.ROOT).contains(query)) continue;
            ConversationModel existing = null;
            for (ConversationModel chat : allConversations) if (chat.getParticipants() != null && chat.getParticipants().size() == 2 && chat.getParticipants().contains(user.getUid())) { existing = chat; break; }
            if (existing == null) {
                existing = new ConversationModel();
                existing.setOtherUserName(user.getDisplayName());
                existing.setParticipants(java.util.Arrays.asList(me,user.getUid()));
            }
            result.add(existing); included.add(user.getUid());
        }
        adapter.updateList(result);
    }
    private void setupSearch() {
        binding.etSearchChat.setHint("Tìm người hoặc đoạn chat…");
        binding.etSearchChat.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after) {}
            @Override public void afterTextChanged(android.text.Editable s) {}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count) { loadFriendsForSearch(); renderSearch(); }
        });
    }

    private void setupRecyclerView() {
        binding.rvConversationList.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new ConversationAdapter(new ArrayList<>());
        binding.rvConversationList.setAdapter(adapter);

        binding.rvStoryTray.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        storyAdapter = new StoryTrayAdapter(new ArrayList<>(), new StoryTrayAdapter.OnStoryActionListener() {
            @Override
            public void onCreateStoryClick() {
                showCreateStoryDialog();
            }

            @Override
            public void onCreateNoteClick() {
                showCreateNoteDialog();
            }
        });
        binding.rvStoryTray.setAdapter(storyAdapter);
        loadStories();
    }

    private void loadStories() {
        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        if (currentUser == null) return;

        registrations.add(FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS).document(currentUser.getUid())
                .addSnapshotListener((userDoc, e) -> {
                    if (userDoc != null && userDoc.exists()) {
                        List<String> friends = (List<String>) userDoc.get(Constants.FIELD_USER_FRIENDS);
                        if (friends == null) friends = new ArrayList<>();
                        List<String> trayUids = new ArrayList<>(friends);
                        if (!trayUids.contains(currentUser.getUid())) {
                            trayUids.add(0, currentUser.getUid());
                        }

                        final List<String> friendList = trayUids;

                        if (storiesRegistration != null) storiesRegistration.remove();
                        storiesRegistration = FirebaseFirestore.getInstance().collection("stories")
                                .addSnapshotListener((value, error) -> {
                                    java.util.Map<String, com.locketapp.locket_app.data.model.StoryModel> storyMap = new java.util.HashMap<>();
                                    if (value != null) {
                                        java.util.Date now = new java.util.Date();
                                        for (com.google.firebase.firestore.DocumentSnapshot doc : value.getDocuments()) {
                                            com.locketapp.locket_app.data.model.StoryModel story = doc.toObject(com.locketapp.locket_app.data.model.StoryModel.class);
                                            if (story != null && story.getUserId() != null) {
                                                boolean isExpired = story.getExpireAt() != null && story.getExpireAt().toDate().before(now);
                                                if (!isExpired) {
                                                    story.setId(doc.getId());
                                                    com.locketapp.locket_app.data.model.StoryModel previous=storyMap.get(story.getUserId());
                                                    if(previous == null || previous.getCreatedAt() == null || (story.getCreatedAt() != null && story.getCreatedAt().compareTo(previous.getCreatedAt()) > 0)) storyMap.put(story.getUserId(), story);
                                                }
                                            }
                                        }
                                    }

                                    List<com.locketapp.locket_app.data.model.StoryModel> displayList = new ArrayList<>();
                                    for (String friendUid : friendList) {
                                        if (storyMap.containsKey(friendUid)) {
                                            displayList.add(storyMap.get(friendUid));
                                        } else {
                                            com.locketapp.locket_app.data.model.StoryModel dummyStory = new com.locketapp.locket_app.data.model.StoryModel();
                                            dummyStory.setUserId(friendUid);
                                            displayList.add(dummyStory);
                                        }
                                    }
                                    if (binding != null) storyAdapter.updateList(displayList);
                                });
                    }
                }));
    }

    private void setupNoteButton() {
        if (binding.ivChatHeaderAvatar != null) {
            binding.ivChatHeaderAvatar.setOnClickListener(v -> {
                startActivity(new Intent(requireContext(), com.locketapp.locket_app.features.profile.ProfileActivity.class));
            });
        }
    }

    private void showCreateStoryDialog() { startActivity(new Intent(requireContext(),CreateStoryActivity.class)); }
    @Override public void onResume() { super.onResume(); if(storyAdapter != null) storyAdapter.notifyDataSetChanged(); }
    private boolean openingNote;
    private void showCreateNoteDialog() {
        String uid=FirebaseAuth.getInstance().getUid(); if(uid == null || openingNote) return;
        openingNote=true;
        FirebaseFirestore.getInstance().collection("users").document(uid).get().addOnCompleteListener(result -> {
            openingNote=false; if(binding == null || !isAdded()) return;
            if(!result.isSuccessful()) { Toast.makeText(requireContext(),"Không tải được ghi chú. Hãy thử lại.",Toast.LENGTH_SHORT).show(); return; }
            com.google.firebase.firestore.DocumentSnapshot doc=result.getResult();
            String note=doc.getString("noteText");
            if(NoteService.isActive(note,doc.getTimestamp("noteExpiresAt"))) {
                Intent intent=new Intent(requireContext(),com.locketapp.locket_app.features.stories.NoteActivityLogActivity.class);
                intent.putExtra("noteContent",note); startActivity(intent);
            } else com.locketapp.locket_app.features.stories.NoteEditor.show((androidx.appcompat.app.AppCompatActivity)requireActivity(),"",null);
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        for (com.google.firebase.firestore.ListenerRegistration registration : registrations) registration.remove();
        registrations.clear();
        if (storiesRegistration != null) storiesRegistration.remove();
        if(storyAdapter != null) storyAdapter.release();
        binding = null;
    }
}
