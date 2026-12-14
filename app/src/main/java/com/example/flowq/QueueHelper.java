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
                || "walk-in".equals(uid)) {
            return;
        }

        DatabaseReference ref = FirebaseDatabase.getInstance()
                .getReference("Notifications")
                .child(uid)
                .push();

        Map<String, Object> data = new HashMap<>();
        data.put("notificationId", ref.getKey());
        data.put("title", title);
        data.put("message", message);
        data.put("type", type);
        data.put("timestamp", System.currentTimeMillis());
        data.put("isRead", false);

        ref.setValue(data);
    }

    public static void logAdminAction(
            String adminUid,
            String title,
            String description) {

        if (adminUid == null || adminUid.trim().isEmpty()) {
            return;
        }

        DatabaseReference ref = FirebaseDatabase.getInstance()
                .getReference("ActivityLogs")
                .child(adminUid)
                .push();

        Map<String, Object> data = new HashMap<>();
        data.put("title", title);
        data.put("description", description);
        data.put("timestamp", System.currentTimeMillis());
        data.put("type", "Queue");

        ref.setValue(data);
    }

    public static void updateQueueStatistics(final String queueId) {

        if (queueId == null || queueId.trim().isEmpty()) {
            return;
        }

        final DatabaseReference root = FirebaseDatabase.getInstance()
                .getReference();

        root.child("Tokens").addListenerForSingleValueEvent(
                new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snapshot) {

                        int waiting = 0;
                        int serving = 0;

                        for (DataSnapshot token : snapshot.getChildren()) {

                            String tokenQueueId = token.child("queueId")
                                    .getValue(String.class);

                            if (!queueId.equals(tokenQueueId)) {
                                continue;
                            }

                            String status = token.child("status")
                                    .getValue(String.class);

                            if (status == null) {
                                continue;
                            }

                            if (status.equalsIgnoreCase("Waiting")
                                    || status.equalsIgnoreCase("Next")
                                    || status.equalsIgnoreCase("Pending")) {
                                waiting++;
                            } else if (status.equalsIgnoreCase("Serving")) {
                                serving++;
                            }
                        }

                        Map<String, Object> updates = new HashMap<>();
                        updates.put("peopleWaiting", waiting);
                        updates.put("waitingCount", waiting);
                        updates.put("currentWaiting", waiting);
                        updates.put("currentlyServing", serving);
                        updates.put("estimatedWait", waiting * 5);
                        updates.put("estimatedWaitTime", waiting * 5);
                        updates.put("updatedAt", System.currentTimeMillis());

                        root.child("Queues")
                                .child(queueId)
                                .updateChildren(updates);
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {
                    }
                }
        );
    }
}