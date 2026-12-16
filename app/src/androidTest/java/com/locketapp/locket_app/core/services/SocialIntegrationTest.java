package com.locketapp.locket_app.core.services;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

@RunWith(AndroidJUnit4.class)
public class SocialIntegrationTest {
    private static <T> T waitFor(Task<T> task) throws Exception { return Tasks.await(task,60,TimeUnit.SECONDS); }
    private static boolean has(DocumentSnapshot doc,String field,String uid) { List<?> values=(List<?>)doc.get(field); return values != null && values.contains(uid); }
    @Test public void strangersCanChatAndCallAndRelationshipsStayReciprocal() throws Exception {
        android.content.Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
        File credentials=new File(context.getFilesDir(),"social-test.json");
        if(!credentials.exists()) { org.junit.Assume.assumeTrue("Provision isolated test accounts before running",false); return; }
        JSONObject config=new JSONObject(new String(java.nio.file.Files.readAllBytes(credentials.toPath()),StandardCharsets.UTF_8));
        FirebaseOptions options=FirebaseOptions.fromResource(context);
        FirebaseApp a=FirebaseApp.initializeApp(context,options,"social-a-"+System.nanoTime());
        FirebaseApp b=FirebaseApp.initializeApp(context,options,"social-b-"+System.nanoTime());
        FirebaseAuth authA=FirebaseAuth.getInstance(a),authB=FirebaseAuth.getInstance(b);
        FirebaseFirestore dbA=FirebaseFirestore.getInstance(a),dbB=FirebaseFirestore.getInstance(b);
        try {
            waitFor(authA.signInWithCustomToken(config.getString("tokenA")));
            waitFor(authB.signInWithCustomToken(config.getString("tokenB")));
            String me=authA.getUid(),peer=authB.getUid();
            DocumentReference mine=dbA.collection("users").document(me),theirs=dbB.collection("users").document(peer);
            Map<String,Object> profile=new HashMap<>(); profile.put("displayName","Isolated social diagnostic");
            waitFor(mine.set(profile)); waitFor(theirs.set(profile));
            FriendLinkService sa=new FriendLinkService(dbA,authA),sb=new FriendLinkService(dbB,authB);
            List<String> chats=waitFor(Tasks.whenAllSuccess(DirectChatService.getOrCreate(dbA,authA,me,peer),DirectChatService.getOrCreate(dbB,authB,peer,me)));
            assertEquals("Concurrent opens must share one room",chats.get(0),chats.get(1));
            String chatId=chats.get(0);
            DocumentReference chat=dbA.collection("chats").document(chatId);
            Map<String,Object> msg=new HashMap<>(); msg.put("senderId",me); msg.put("text","diagnostic"); msg.put("type","text"); msg.put("createdAt",FieldValue.serverTimestamp());
            DocumentReference message=chat.collection("messages").document("test-message");
            WriteBatch send=dbA.batch(); send.set(message,msg); send.update(chat,"lastMessage","diagnostic","unreadBy",Arrays.asList(peer)); waitFor(send.commit());
            DocumentReference received=dbB.collection("chats").document(chatId).collection("messages").document("test-message");
            assertEquals("diagnostic",waitFor(received.get(Source.SERVER)).getString("text"));
            waitFor(received.update("seenBy",FieldValue.arrayUnion(peer)));
            assertTrue(has(waitFor(message.get(Source.SERVER)),"seenBy",peer));
            Map<String,Object> forged=new HashMap<>(msg); forged.put("senderId",peer);
            try { waitFor(chat.collection("messages").document("forged").set(forged)); fail("Cannot impersonate another sender"); } catch(java.util.concurrent.ExecutionException expected) { }
            for(boolean video: new boolean[]{false,true}) {
                String callId=video?"test-video":"test-audio";
                Map<String,Object> call=new HashMap<>(); call.put("callId",callId); call.put("chatId",chatId); call.put("callerUid",me); call.put("calleeUid",peer); call.put("callerName","Diagnostic"); call.put("isVideo",video); call.put("status","ringing"); call.put("createdAt",FieldValue.serverTimestamp());
                waitFor(chat.collection("calls").document(callId).set(call));
                DocumentReference incoming=dbB.collection("chats").document(chatId).collection("calls").document(callId);
                assertEquals(Boolean.valueOf(video),waitFor(incoming.get(Source.SERVER)).getBoolean("isVideo"));
                waitFor(incoming.update("status","accepted")); waitFor(incoming.update("status","ended"));
            }
            waitFor(sa.sendFriendRequest(me,peer));
            assertTrue(has(waitFor(mine.get(Source.SERVER)),"friendRequestsSent",peer));
            assertTrue(has(waitFor(theirs.get(Source.SERVER)),"friendRequestsReceived",me));
            assertTrue(has(waitFor(theirs.get(Source.SERVER)),"followers",me));
            waitFor(sa.cancelSentRequest(me,peer));
            assertFalse(has(waitFor(mine.get(Source.SERVER)),"friendRequestsSent",peer));
            assertFalse(has(waitFor(theirs.get(Source.SERVER)),"friendRequestsReceived",me));
            waitFor(sa.sendFriendRequest(me,peer)); waitFor(sb.rejectFriendRequest(peer,me));
            assertFalse(has(waitFor(mine.get(Source.SERVER)),"friendRequestsSent",peer));
            assertFalse(has(waitFor(theirs.get(Source.SERVER)),"friendRequestsReceived",me));
            waitFor(sa.sendFriendRequest(me,peer)); waitFor(sb.acceptFriendRequest(peer,me));
            assertTrue(has(waitFor(mine.get(Source.SERVER)),"friends",peer)); assertTrue(has(waitFor(theirs.get(Source.SERVER)),"friends",me));
            for(String field:new String[]{"friendRequestsSent","friendRequestsReceived"}) {
                assertFalse(has(waitFor(mine.get(Source.SERVER)),field,peer)); assertFalse(has(waitFor(theirs.get(Source.SERVER)),field,me));
            }
            waitFor(sa.unfriend(me,peer));
            assertFalse(has(waitFor(mine.get(Source.SERVER)),"friends",peer)); assertFalse(has(waitFor(theirs.get(Source.SERVER)),"friends",me));
            assertEquals(chatId,waitFor(DirectChatService.getOrCreate(dbA,authA,me,peer)));
            waitFor(sa.followUser(me,peer)); assertTrue(has(waitFor(theirs.get(Source.SERVER)),"followers",me));
            waitFor(sa.unfollowUser(me,peer)); assertFalse(has(waitFor(theirs.get(Source.SERVER)),"followers",me));
            try { waitFor(sb.acceptFriendRequest(peer,me)); fail("Cannot accept nonexistent invitation"); } catch(java.util.concurrent.ExecutionException expected) { }
            waitFor(theirs.update("blockedUsers",FieldValue.arrayUnion(me)));
            try { waitFor(DirectChatService.getOrCreate(dbA,authA,me,peer)); fail("Blocked chat must fail"); } catch(java.util.concurrent.ExecutionException expected) { }
            try { waitFor(chat.collection("messages").document("blocked-send").set(msg)); fail("Blocked send must fail at rules"); } catch(java.util.concurrent.ExecutionException expected) { }
        } finally {
            authA.signOut(); authB.signOut(); waitFor(dbA.terminate()); waitFor(dbB.terminate()); a.delete(); b.delete(); credentials.delete();
        }
    }
}