package com.locketapp.locket_app.features.calls.webrtc;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.locketapp.locket_app.BuildConfig;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.json.JSONArray;
import org.json.JSONObject;
import org.webrtc.PeerConnection;

/** The APK holds only the public worker URL; server/FCM/TURN API keys stay on the worker. */
public final class CallBackendClient {
    private static final OkHttpClient HTTP = new OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS).readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS).build();
    private static final Handler HANDLER = new Handler(Looper.getMainLooper());
    private CallBackendClient() {}

    private static Task<JSONObject> post(String path, JSONObject body) {
        return post(path, body, FirebaseAuth.getInstance().getCurrentUser());
    }

    private static Task<JSONObject> post(String path, JSONObject body, FirebaseUser user) {
        if (user == null) return Tasks.forException(new IOException("Sign in required"));
        if (BuildConfig.CALL_SERVER_URL.isEmpty()) return Tasks.forException(new IOException("CALL_SERVER_URL is not configured"));
        return user.getIdToken(false).continueWithTask(task -> {
            if (!task.isSuccessful()) return Tasks.forException(task.getException());
            TaskCompletionSource<JSONObject> result = new TaskCompletionSource<>();
            Request request = new Request.Builder().url(BuildConfig.CALL_SERVER_URL + path)
                    .header("Authorization", "Bearer " + task.getResult().getToken())
                    .post(RequestBody.create(body.toString(), MediaType.get("application/json"))).build();
            HTTP.newCall(request).enqueue(new Callback() {
                @Override public void onFailure(Call call, IOException error) { result.setException(error); }
                @Override public void onResponse(Call call, Response response) {
                    try (Response closed = response) {
                        if (!response.isSuccessful()) {
                            result.setException(new BackendException(response.code()));
                        } else {
                            result.setResult(new JSONObject(response.body().string()));
                        }
                    } catch (Exception error) { result.trySetException(error); }
                }
            });
            return result.getTask();
        });
    }

    public static Task<List<PeerConnection.IceServer>> getIceServers(String chatId) {
        try {
            return post("/ice", new JSONObject().put("chatId", chatId)).continueWith(task -> {
                if (!task.isSuccessful()) throw task.getException();
                JSONArray entries = task.getResult().getJSONArray("iceServers");
                List<PeerConnection.IceServer> servers = new ArrayList<>();
                boolean hasTurn = false;
                for (int i = 0; i < entries.length(); i++) {
                    JSONObject entry = entries.getJSONObject(i);
                    JSONArray urls = entry.optJSONArray("urls");
                    if (urls == null) urls = new JSONArray().put(entry.getString("urls"));
                    List<String> addresses = new ArrayList<>();
                    for (int j = 0; j < urls.length(); j++) {
                        String address = urls.getString(j);
                        if (address.startsWith("turn:") || address.startsWith("turns:")) hasTurn = true;
                        addresses.add(address);
                    }
                    servers.add(PeerConnection.IceServer.builder(addresses)
                            .setUsername(entry.optString("username", ""))
                            .setPassword(entry.optString("credential", "")).createIceServer());
                }
                if (!hasTurn) throw new IOException("Server returned no TURN relay");
                return servers;
            });
        } catch (Exception error) { return Tasks.forException(error); }
    }

    public static void notifyCall(String chatId, String callId) { notifyCall(chatId, callId, 0); }

    public static Task<Void> deleteAccount() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return Tasks.forException(new IOException("Sign in required"));
        return user.getIdToken(true).continueWithTask(refreshed -> {
            if (!refreshed.isSuccessful()) return Tasks.forException(refreshed.getException());
            return deleteAccountPage(0, user);
        });
    }

    private static Task<Void> deleteAccountPage(int page, FirebaseUser deletingUser) {
        if (page >= 50) return Tasks.forException(new IOException("Account cleanup incomplete; retry deletion"));
        try {
            return post("/account/delete", new JSONObject().put("confirmation", "DELETE"), deletingUser).continueWithTask(task -> {
                if (!task.isSuccessful()) return Tasks.forException(task.getException());
                return task.getResult().optBoolean("done") ? Tasks.forResult(null) : deleteAccountPage(page + 1, deletingUser);
            });
        } catch (Exception error) { return Tasks.forException(error); }
    }

    private static void notifyCall(String chatId, String callId, int attempt) {
        try {
            post("/calls/notify", new JSONObject().put("chatId", chatId).put("callId", callId))
                .addOnSuccessListener(result -> {
                    if (result.optInt("devices", -1) == 0) Log.w("CallBackend", "Recipient has no registered call devices");
                })
                .addOnFailureListener(error -> {
                    Log.w("CallBackend", "Push request failed: " + error.getMessage());
                    boolean retry = error instanceof BackendException
                            ? ((BackendException) error).status >= 500 || ((BackendException) error).status == 429
                            : !(BuildConfig.CALL_SERVER_URL.isEmpty());
                    if (retry && attempt < 2) HANDLER.postDelayed(() -> notifyCall(chatId, callId, attempt + 1), 5500);
                });
        } catch (Exception error) { Log.e("CallBackend", "Invalid push request", error); }
    }

    private static class BackendException extends IOException {
        final int status;
        BackendException(int status) { super("Call server HTTP " + status); this.status = status; }
    }
}
