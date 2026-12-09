package com.example.flowq;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CloudinaryUploader {

    private static final String CLOUD_NAME = "fhwmkn6v";
    private static final String UPLOAD_PRESET = "flowq_upload";
    private static final ExecutorService EXECUTOR =
            Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER =
            new Handler(Looper.getMainLooper());

    private CloudinaryUploader() {
    }

    public interface UploadCallback {
        void onSuccess(String secureUrl);
        void onFailure(String message);
    }

    public static void uploadImage(
            Context context,
            Uri imageUri,
            UploadCallback callback) {

        Context appContext = context.getApplicationContext();

        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                HttpURLConnection connection = null;
                String resultUrl = null;
                String errorMessage = null;

                try {
                    String boundary = "FlowQBoundary" + UUID.randomUUID();
                    URL url = new URL(
                            "https://api.cloudinary.com/v1_1/"
                                    + CLOUD_NAME + "/image/upload"
                    );

                    connection = (HttpURLConnection) url.openConnection();
                    connection.setRequestMethod("POST");
                    connection.setConnectTimeout(20000);
                    connection.setReadTimeout(30000);
                    connection.setDoInput(true);
                    connection.setDoOutput(true);
                    connection.setUseCaches(false);
                    connection.setRequestProperty(
                            "Content-Type",
                            "multipart/form-data; boundary=" + boundary
                    );

                    ContentResolver resolver = appContext.getContentResolver();
                    InputStream imageInput = resolver.openInputStream(imageUri);

                    if (imageInput == null) {
                        throw new Exception("Unable to read the selected image.");
                    }

                    try (InputStream input = imageInput;
                         DataOutputStream output =
                                 new DataOutputStream(connection.getOutputStream())) {

                        writeTextField(output, boundary, "upload_preset", UPLOAD_PRESET);

                        String mimeType = resolver.getType(imageUri);
                        if (mimeType == null || !mimeType.startsWith("image/")) {
                            mimeType = "image/jpeg";
                        }

                        String fileName = "flowq_profile_" + System.currentTimeMillis()
                                + getFileExtension(mimeType);

                        output.writeBytes("--" + boundary + "\r\n");
                        output.writeBytes(
                                "Content-Disposition: form-data; name=\"file\"; filename=\""
                                        + fileName + "\"\r\n"
                        );
                        output.writeBytes("Content-Type: " + mimeType + "\r\n\r\n");

                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = input.read(buffer)) != -1) {
                            output.write(buffer, 0, bytesRead);
                        }

                        output.writeBytes("\r\n--" + boundary + "--\r\n");
                        output.flush();
                    }

                    int responseCode = connection.getResponseCode();
                    InputStream responseStream = responseCode >= 200
                            && responseCode < 300
                            ? connection.getInputStream()
                            : connection.getErrorStream();

                    StringBuilder response = new StringBuilder();
                    if (responseStream != null) {
                        try (BufferedReader reader = new BufferedReader(
                                new InputStreamReader(
                                        responseStream,
                                        StandardCharsets.UTF_8))) {
                            String line;
                            while ((line = reader.readLine()) != null) {
                                response.append(line);
                            }
                        }
                    }

                    JSONObject json = new JSONObject(response.toString());

                    if (responseCode >= 200 && responseCode < 300) {
                        resultUrl = json.optString("secure_url", "");
                        if (resultUrl.isEmpty()) {
                            throw new Exception("Cloudinary did not return an image URL.");
                        }
                    } else {
                        JSONObject error = json.optJSONObject("error");
                        errorMessage = error != null
                                ? error.optString("message", "Image upload failed.")
                                : "Image upload failed. Please try again.";
                    }

                } catch (Exception e) {
                    errorMessage = e.getMessage();
                    if (errorMessage == null || errorMessage.trim().isEmpty()) {
                        errorMessage = "Unable to upload image. Please try again.";
                    }
                } finally {
                    if (connection != null) {
                        connection.disconnect();
                    }
                }

                final String uploadedUrl = resultUrl;
                final String finalError = errorMessage;

                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        if (uploadedUrl != null) {
                            callback.onSuccess(uploadedUrl);
                        } else {
                            callback.onFailure(finalError);
                        }
                    }
                });
            }
        });
    }

    private static void writeTextField(
            DataOutputStream output,
            String boundary,
            String fieldName,
            String value) throws Exception {

        output.writeBytes("--" + boundary + "\r\n");
        output.writeBytes(
                "Content-Disposition: form-data; name=\"" + fieldName + "\"\r\n\r\n"
        );
        output.write(value.getBytes(StandardCharsets.UTF_8));
        output.writeBytes("\r\n");
    }

    private static String getFileExtension(String mimeType) {
        if ("image/png".equalsIgnoreCase(mimeType)) {
            return ".png";
        }
        if ("image/webp".equalsIgnoreCase(mimeType)) {
            return ".webp";
        }
        return ".jpg";
    }
}
