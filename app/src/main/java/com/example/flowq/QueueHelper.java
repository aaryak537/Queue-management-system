package com.example.flowq;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public final class QueueHelper {

    private QueueHelper() {
    }

    public static void sendNotification(
            String uid,
            String title,
            String message,
            String type) {

        if (uid == null || uid.trim().isEmpty()
                || "walk-in".equalsIgnoreCase(uid)) {
            return;
        }

        DatabaseReference notificationRef =
                FirebaseDatabase.getInstance()
                        .getReference("Notifications")
                        .child(uid)
                        .push();

        Map<String, Object> notification = new HashMap<>();

        notification.put("notificationId", notificationRef.getKey());
        notification.put("title", title);
        notification.put("message", message);
        notification.put("type", type);
        notification.put("timestamp", System.currentTimeMillis());
        notification.put("isRead", false);

        notificationRef.setValue(notification);
    }

    public static void logAdminAction(
            String adminUid,
            String title,
            String description) {

        if (adminUid == null || adminUid.trim().isEmpty()) {
            return;
        }

        DatabaseReference logRef =
                FirebaseDatabase.getInstance()
                        .getReference("ActivityLogs")
                        .child(adminUid)
                        .push();

        Map<String, Object> log = new HashMap<>();

        log.put("logId", logRef.getKey());
        log.put("title", title);
        log.put("description", description);
        log.put("timestamp", System.currentTimeMillis());
        log.put("type", "Queue");

        logRef.setValue(log);
    }

    public static void updateQueueStatistics(final String queueId) {

        if (queueId == null || queueId.trim().isEmpty()) {
            return;
        }

        final DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        root.child("Tokens").addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(DataSnapshot snapshot) {

                        int waiting = 0;
                        int serving = 0;
                        int completed = 0;
                        int cancelled = 0;

                        for (DataSnapshot token : snapshot.getChildren()) {

                            String tokenQueueId =
                                    token.child("queueId")
                                            .getValue(String.class);

                            if (!queueId.equals(tokenQueueId)) {
                                continue;
                            }

                            String status =
                                    token.child("status")
                                            .getValue(String.class);

                            if (status == null) {
                                continue;
                            }

                            if (isWaitingStatus(status)) {
                                waiting++;
                            } else if (status.equalsIgnoreCase("Serving")) {
                                serving++;
                            } else if (status.equalsIgnoreCase("Served")
                                    || status.equalsIgnoreCase("Completed")) {
                                completed++;
                            } else if (status.equalsIgnoreCase("Cancelled")) {
                                cancelled++;
                            }
                        }

                        Map<String, Object> updates = new HashMap<>();

                        updates.put("peopleWaiting", waiting);
                        updates.put("waitingCount", waiting);
                        updates.put("currentWaiting", waiting);
                        updates.put("currentlyServing", serving);

                        updates.put("completedCount", completed);
                        updates.put("cancelledCount", cancelled);

                        updates.put("estimatedWait", waiting * 5);
                        updates.put("estimatedWaitTime", waiting * 5);

                        updates.put("updatedAt", System.currentTimeMillis());

                        root.child("Queues")
                                .child(queueId)
                                .updateChildren(updates);
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {
                        // Firebase permission or connection error.
                    }
                }
        );
    }

    public static boolean isWaitingStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }
}