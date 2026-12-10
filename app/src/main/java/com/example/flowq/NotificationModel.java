package com.example.flowq;

public class NotificationModel {

    private String notificationId;
    private String title;
    private String message;
    private String type;
    private long timestamp;
    private boolean isRead;

    // Required empty constructor for Firebase
    public NotificationModel() {
    }

    public NotificationModel(String notificationId,
                             String title,
                             String message,
                             String type,
                             long timestamp,
                             boolean isRead) {

        this.notificationId = notificationId;
        this.title = title;
        this.message = message;
        this.type = type;
        this.timestamp = timestamp;
        this.isRead = isRead;
    }

    public String getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(String notificationId) {
        this.notificationId = notificationId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public boolean isRead() {
        return isRead;
    }

    public void setRead(boolean read) {
        isRead = read;
    }
}
