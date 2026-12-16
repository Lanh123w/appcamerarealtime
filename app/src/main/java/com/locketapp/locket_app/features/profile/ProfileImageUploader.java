package com.locketapp.locket_app.features.profile;

import android.content.Context;
import android.net.Uri;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.TaskCompletionSource;
import com.google.android.gms.tasks.Tasks;
import com.locketapp.locket_app.core.services.CloudinaryService;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Response;
import org.json.JSONObject;

final class ProfileImageUploader {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private ProfileImageUploader() {}
    static Task<String> upload(Context context, Uri uri, String folder) {
        Context app = context.getApplicationContext();
        return Tasks.call(IO, () -> {
            String mime = app.getContentResolver().getType(uri);
            if (mime == null || !mime.startsWith("image/")) throw new IOException("Vui lòng chọn tệp ảnh.");
            File file = File.createTempFile("profile_", ".img", app.getCacheDir());
            try (InputStream input = app.getContentResolver().openInputStream(uri);
                 FileOutputStream output = new FileOutputStream(file)) {
                if (input == null) throw new IOException("Không thể đọc ảnh.");
                byte[] buffer = new byte[8192];
                int length; long total = 0;
                while ((length = input.read(buffer)) != -1) {
                    total += length;
                    if (total > 15 * 1024 * 1024) throw new IOException("Ảnh phải nhỏ hơn 15 MB.");
                    output.write(buffer, 0, length);
                }
                if (total == 0) throw new IOException("Tệp ảnh trống.");
            } catch (Exception error) { file.delete(); throw error; }
            return file;
        }).continueWithTask(copied -> {
            if (!copied.isSuccessful()) return Tasks.forException(copied.getException());
            File file = copied.getResult();
            TaskCompletionSource<String> result = new TaskCompletionSource<>();
            CloudinaryService.getInstance().uploadFile(file, folder, false, new Callback() {
                @Override public void onFailure(Call call, IOException error) {
                    file.delete(); result.setException(error);
                }
                @Override public void onResponse(Call call, Response response) {
                    try (Response closed = response) {
                        if (!response.isSuccessful() || response.body() == null) throw new IOException("Không thể tải ảnh lên. Vui lòng thử lại.");
                        String url = new JSONObject(response.body().string()).getString("secure_url");
                        if (!url.startsWith("https://")) throw new IOException("Địa chỉ ảnh không hợp lệ.");
                        result.setResult(url);
                    } catch (Exception error) { result.trySetException(error); }
                    finally { file.delete(); }
                }
            });
            return result.getTask();
        });
    }
}
