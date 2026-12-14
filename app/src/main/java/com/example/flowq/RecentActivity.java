package com.example.flowq;

public class RecentActivity {

    private String title;
    private String description;
    private String type;
    private long timestamp;

    public RecentActivity() {
        // Required for Firebase
    }

    public RecentActivity(String title, String description,
                          String type, long timestamp) {
        this.title = title;
        this.description = description;
        this.type = type;
        this.timestamp = timestamp;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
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
}