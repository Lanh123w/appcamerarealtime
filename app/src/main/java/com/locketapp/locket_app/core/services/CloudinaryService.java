package com.locketapp.locket_app.core.services;

import com.locketapp.locket_app.BuildConfig;
import com.locketapp.locket_app.core.Constants;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;

public class CloudinaryService {
    private static CloudinaryService sInstance;
    private final OkHttpClient client;

    private CloudinaryService() {
        client = new OkHttpClient();
    }

    public static synchronized CloudinaryService getInstance() {
        if (sInstance == null) {
            sInstance = new CloudinaryService();
        }
        return sInstance;
    }

    public void uploadFile(File file, String folder, boolean isVideo, Callback callback) {
        String cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME;
        if (cloudName == null || cloudName.trim().isEmpty()) {
            cloudName = "dx123456"; // Fallback cloud name if not set
        }
        String resourceType = isVideo ? "video" : "image";
        String url = String.format("https://api.cloudinary.com/v1_1/%s/%s/upload", cloudName, resourceType);

        MultipartBody.Builder builder = new MultipartBody.Builder().setType(MultipartBody.FORM)
                .addFormDataPart("file", file.getName(),
                        RequestBody.create(file, MediaType.parse(isVideo ? "video/*" : "image/*")))
                .addFormDataPart("upload_preset", Constants.UPLOAD_PRESET);

        if (folder != null && !folder.trim().isEmpty()) {
            builder.addFormDataPart("folder", folder);
        }

        Request request = new Request.Builder()
                .url(url)
                .post(builder.build())
                .build();

        client.newCall(request).enqueue(callback);
    }

    public void deleteFile(String publicId, String resourceType, Callback callback) {
        long timestamp = System.currentTimeMillis() / 1000L;
        Map<String, String> params = new HashMap<>();
        params.put("public_id", publicId);
        params.put("timestamp", String.valueOf(timestamp));

        String signature = generateSignature(params, BuildConfig.CLOUDINARY_API_SECRET);

        String url = String.format("https://api.cloudinary.com/v1_1/%s/%s/destroy",
                BuildConfig.CLOUDINARY_CLOUD_NAME, resourceType);

        MultipartBody.Builder builder = new MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("public_id", publicId)
                .addFormDataPart("timestamp", String.valueOf(timestamp))
                .addFormDataPart("api_key", BuildConfig.CLOUDINARY_API_KEY)
                .addFormDataPart("signature", signature);

        Request request = new Request.Builder()
                .url(url)
                .post(builder.build())
                .build();

        client.newCall(request).enqueue(callback);
    }

    private String generateSignature(Map<String, String> params, String apiSecret) {
        List<String> sortedKeys = new ArrayList<>(params.keySet());
        Collections.sort(sortedKeys);

        StringBuilder stringToSign = new StringBuilder();
        for (String key : sortedKeys) {
            String value = params.get(key);
            if (value != null && !value.isEmpty()) {
                if (stringToSign.length() > 0) stringToSign.append("&");
                stringToSign.append(key).append("=").append(value);
            }
        }
        stringToSign.append(apiSecret);

        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(stringToSign.toString().getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : digest) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            e.printStackTrace();
            return "";
        }
    }

    public String getThumbnailUrl(String originalUrl) {
        return transformUrl(originalUrl, "w_150,h_150,c_fill,g_auto,q_auto,f_auto");
    }

    public String getOptimizedUrl(String originalUrl, int width, int height) {
        String transformation = String.format("c_fill,w_%d,h_%d,q_auto,f_auto", width, height);
        return transformUrl(originalUrl, transformation);
    }

    private String transformUrl(String originalUrl, String transformation) {
        if (originalUrl == null || !originalUrl.contains("/upload/")) return originalUrl;
        return originalUrl.replace("/upload/", "/upload/" + transformation + "/");
    }

    public String extractPublicId(String url) {
        if (url == null || !url.contains("/upload/")) return null;
        try {
            String[] parts = url.split("/upload/");
            if (parts.length < 2) return null;

            String pathAfterUpload = parts[1];
            String[] pathSegments = pathAfterUpload.split("/");

            StringBuilder publicIdBuilder = new StringBuilder();
            for (String segment : pathSegments) {
                if (segment.startsWith("v") && segment.matches("v\\d+")) {
                    continue;
                }
                if (publicIdBuilder.length() > 0) publicIdBuilder.append("/");
                publicIdBuilder.append(segment);
            }

            String result = publicIdBuilder.toString();
            int lastDotIndex = result.lastIndexOf('.');
            if (lastDotIndex != -1) {
                result = result.substring(0, lastDotIndex);
            }
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
}
