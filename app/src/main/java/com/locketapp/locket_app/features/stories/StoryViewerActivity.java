package com.locketapp.locket_app.features.stories;

import android.os.Bundle;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.bumptech.glide.Glide;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.locketapp.locket_app.R;
import com.locketapp.locket_app.core.Constants;
import com.locketapp.locket_app.data.model.StoryModel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Random;

public class StoryViewerActivity extends AppCompatActivity {
    private StoryMedia media;
    private final List<String> allEmojis = Arrays.asList("🔥", "😂", "😢", "😮", "😍", "👏", "👍", "❤️");
    private ImageView ivStoryImage;
    private ShapeableImageView ivUserAvatar;
    private TextView tvUserName;
    private EditText etReply;
    private GestureDetector gestureDetector;

    private List<StoryModel> storyList = new ArrayList<>();
    private int currentIndex = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_story_viewer);

        ivStoryImage = findViewById(R.id.ivStoryImage);
        ivUserAvatar = findViewById(R.id.ivUserAvatar);
        tvUserName = findViewById(R.id.tvUserName);
        etReply = findViewById(R.id.etReply);

        String singleUrl = getIntent().getStringExtra("imageUrl");
        String singleName = getIntent().getStringExtra("userName");
        String singleUserId = getIntent().getStringExtra("userId");

        if (singleUrl != null && !singleUrl.isEmpty()) {
            if(media == null) media=new StoryMedia(this,ivStoryImage); media.show(singleUrl,getIntent().getBooleanExtra("isVideo",false));
        }
        if (singleName != null) {
            tvUserName.setText(singleName);
        }

        setupGestureDetector();
        setupTouchEvents();

        findViewById(R.id.btnClose).setOnClickListener(v -> finish());
        setupRandomReactions();

        findViewById(R.id.btnLike).setOnClickListener(v -> {
            String replyText = etReply.getText().toString().trim();
            String msg = replyText.isEmpty() ? "❤️" : replyText;
            Toast.makeText(this, "Đã gửi phản hồi: " + msg, Toast.LENGTH_SHORT).show();
            finish();
        });

        loadAllActiveStories(singleUserId, singleUrl, singleName);
    }

    private void setupGestureDetector() {
        gestureDetector = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            private static final int SWIPE_THRESHOLD = 100;
            private static final int SWIPE_VELOCITY_THRESHOLD = 100;

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffY = e2.getY() - e1.getY();
                float diffX = e2.getX() - e1.getX();

                if (Math.abs(diffX) > Math.abs(diffY)) {
                    if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                        if (diffX < 0) {
                            showNextStory();
                        } else {
                            showPreviousStory();
                        }
                        return true;
                    }
                } else if (Math.abs(diffY) > SWIPE_THRESHOLD && Math.abs(velocityY) > SWIPE_VELOCITY_THRESHOLD) {
                    if (diffY > 0) {
                        finish();
                        return true;
                    }
                }
                return false;
            }

            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                float width = getResources().getDisplayMetrics().widthPixels;
                if (e.getX() > width * 0.7f) {
                    showNextStory();
                } else if (e.getX() < width * 0.3f) {
                    showPreviousStory();
                }
                return true;
            }
        });
    }

    private void setupTouchEvents() {
        View root = findViewById(android.R.id.content);
        if (root != null) {
            root.setOnTouchListener((v, event) -> {
                gestureDetector.onTouchEvent(event);
                return true;
            });
        }
    }

    private void loadAllActiveStories(String targetUserId, String singleUrl, String singleName) {
        FirebaseFirestore.getInstance().collection(Constants.COLLECTION_STORIES)
                .orderBy(Constants.FIELD_STORY_CREATED_AT, Query.Direction.DESCENDING)
                .get()
                .addOnSuccessListener(querySnapshot -> {
                    storyList.clear();
                    Date now = new Date();
                    int selectedPos = 0;
                    int idx = 0;

                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        StoryModel story = doc.toObject(StoryModel.class);
                        if (story != null) {
                            story.setId(doc.getId());
                            boolean isExpired = story.getExpireAt() != null && story.getExpireAt().toDate().before(now);
                            if (!isExpired) {
                                storyList.add(story);
                                if (targetUserId != null && story.getUserId() != null && story.getUserId().equals(targetUserId)) {
                                    selectedPos = idx;
                                }
                                idx++;
                            }
                        }
                    }

                    if (!storyList.isEmpty()) {
                        currentIndex = selectedPos;
                        displayStoryAtCurrentIndex();
                    } else if (singleUrl != null) {
                        if(media == null) media=new StoryMedia(this,ivStoryImage); media.show(singleUrl,getIntent().getBooleanExtra("isVideo",false));
                        if (singleName != null) tvUserName.setText(singleName);
                    }
                })
                .addOnFailureListener(e -> {
                    if (singleUrl != null) {
                        if(media == null) media=new StoryMedia(this,ivStoryImage); media.show(singleUrl,getIntent().getBooleanExtra("isVideo",false));
                        if (singleName != null) tvUserName.setText(singleName);
                    }
                });
    }

    private void showNextStory() {
        if (!storyList.isEmpty()) {
            if (currentIndex < storyList.size() - 1) {
                currentIndex++;
                displayStoryAtCurrentIndex();
                Toast.makeText(this, "Tin tiếp theo (" + (currentIndex + 1) + "/" + storyList.size() + ")", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Đã xem hết tin", Toast.LENGTH_SHORT).show();
                finish();
            }
        }
    }

    private void showPreviousStory() {
        if (!storyList.isEmpty()) {
            if (currentIndex > 0) {
                currentIndex--;
                displayStoryAtCurrentIndex();
                Toast.makeText(this, "Tin trước đó (" + (currentIndex + 1) + "/" + storyList.size() + ")", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, "Đây là tin đầu tiên", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void displayStoryAtCurrentIndex() {
        if (currentIndex < 0 || currentIndex >= storyList.size()) return;
        StoryModel story = storyList.get(currentIndex);

        if (story.getImageUrl() != null && !story.getImageUrl().isEmpty()) {
            if(media == null) media=new StoryMedia(this,ivStoryImage); media.show(story.getImageUrl(),"video".equals(story.getMediaType()));
        }

        String myUid = FirebaseAuth.getInstance().getUid();
        if (myUid != null && story.getId() != null) {
            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_STORIES)
                    .document(story.getId())
                    .update("viewers", FieldValue.arrayUnion(myUid));
        }

        if (story.getUserId() != null) {
            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                    .document(story.getUserId())
                    .get()
                    .addOnSuccessListener(doc -> {
                        if (doc.exists()) {
                            String name = doc.getString(Constants.FIELD_USER_DISPLAY_NAME);
                            String avt = doc.getString(Constants.FIELD_USER_AVATAR_URL);
                            if (name != null) tvUserName.setText(name);
                            if (avt != null && !avt.isEmpty()) {
                                Glide.with(this).load(avt).into(ivUserAvatar);
                            }
                        }
                    });
        }
    }

    private void setupRandomReactions() {
        Collections.shuffle(allEmojis, new Random());
        ((TextView) findViewById(R.id.btnReaction1)).setText(allEmojis.get(0));
        ((TextView) findViewById(R.id.btnReaction2)).setText(allEmojis.get(1));
        ((TextView) findViewById(R.id.btnReaction3)).setText(allEmojis.get(2));

        View.OnClickListener reactionListener = v -> {
            TextView tv = (TextView) v;
            String reaction = tv.getText().toString();
            sendDirectMessage(reaction, true);
        };

        findViewById(R.id.btnReaction1).setOnClickListener(reactionListener);
        findViewById(R.id.btnReaction2).setOnClickListener(reactionListener);
        findViewById(R.id.btnReaction3).setOnClickListener(reactionListener);

        findViewById(R.id.btnLike).setOnClickListener(v -> {
            String replyText = etReply.getText().toString().trim();
            if (!replyText.isEmpty()) {
                sendDirectMessage(replyText, false);
            } else {
                Toast.makeText(this, "Vui lòng nhập tin nhắn", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void sendDirectMessage(String message, boolean isReaction) {
        if (currentIndex < 0 || currentIndex >= storyList.size()) return;
        StoryModel story = storyList.get(currentIndex);
        String targetUserId = story.getUserId();
        String myUid = FirebaseAuth.getInstance().getUid();

        if (targetUserId == null || myUid == null) return;

        // Lưu người xem kèm cảm xúc (nếu là reaction)
        if (isReaction && story.getId() != null) {
            FirebaseFirestore.getInstance().collection(Constants.COLLECTION_STORIES)
                    .document(story.getId())
                    .update("reactions." + myUid, message);
        }

        // Gửi tin nhắn trực tiếp vào đoạn chat với bạn bè
        com.locketapp.locket_app.features.calls.utils.CallManager.getInstance().getOrCreateChatId(myUid, targetUserId, chatId -> {
            if (chatId != null) {
                java.util.Map<String, Object> msg = new java.util.HashMap<>();
                msg.put(Constants.FIELD_MSG_SENDER_ID, myUid);
                msg.put(Constants.FIELD_MSG_TEXT, isReaction ? "Đã thả cảm xúc " + message + " vào tin của bạn." : message);
                msg.put(Constants.FIELD_MSG_CREATED_AT, FieldValue.serverTimestamp());
                msg.put("type", "story_reply");

                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS).document(chatId)
                        .collection(Constants.COLLECTION_MESSAGES).add(msg)
                        .addOnSuccessListener(aVoid -> {
                            android.widget.Toast.makeText(this, "Đã gửi " + (isReaction ? "cảm xúc" : "tin nhắn") + "!", android.widget.Toast.LENGTH_SHORT).show();
                            finish();
                        });

                FirebaseFirestore.getInstance().collection(Constants.COLLECTION_CHATS).document(chatId)
                        .update(Constants.FIELD_CHAT_LAST_MESSAGE, isReaction ? "Thả cảm xúc " + message : message,
                                Constants.FIELD_CHAT_LAST_TIMESTAMP, FieldValue.serverTimestamp());
            }
        });
    }
}
