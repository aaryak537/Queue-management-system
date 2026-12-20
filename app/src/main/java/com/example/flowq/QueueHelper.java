package com.example.flowq;

import androidx.annotation.NonNull;

import com.google.android.gms.tasks.Task;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public final class QueueHelper {

    private QueueHelper() {
        // Utility class.
        }
    public static Task<Void> sendNotification(
            String uid,
            String title,
            String message,
            String type) {

        if (uid == null
                || uid.trim().isEmpty()
                || "walk-in".equalsIgnoreCase(uid)) {

            return null;
        }

        DatabaseReference notificationRef =
                FirebaseDatabase.getInstance()
                        .getReference("Notifications")
                        .child(uid)
                        .push();

        Map<String, Object> notification =
                new HashMap<>();

        notification.put(
                "notificationId",
                notificationRef.getKey()
        );

        notification.put("title", title);
        notification.put("message", message);
        notification.put("type", type);

        notification.put(
                "timestamp",
                System.currentTimeMillis()
        );

        notification.put("isRead", false);

        return notificationRef.setValue(notification);
    }

    // --------------------------------------------------
    // LOG ADMIN ACTIVITY
    // --------------------------------------------------

    public static Task<Void> logAdminAction(
            String adminUid,
            String title,
            String description) {

        if (adminUid == null || adminUid.trim().isEmpty()) {
            return null;
        }

        DatabaseReference logRef =
                FirebaseDatabase.getInstance()
                        .getReference("ActivityLogs")
                        .child(adminUid)
                        .push();

        Map<String, Object> log =
                new HashMap<>();

        log.put("logId", logRef.getKey());

        log.put("title", title);
        log.put("description", description);

        log.put(
                "timestamp",
                System.currentTimeMillis()
        );

        log.put("type", "Queue");

        return logRef.setValue(log);
    }

    // --------------------------------------------------
    // UPDATE QUEUE STATISTICS
    // ADMIN SIDE ONLY
    // --------------------------------------------------

    public static void updateQueueStatistics(
            final String queueId) {

        if (queueId == null || queueId.trim().isEmpty()) {
            return;
        }

        final DatabaseReference root =
                FirebaseDatabase.getInstance()
                        .getReference();

        root.child("Tokens")
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {

                            @Override
                            public void onDataChange(
                                    @NonNull DataSnapshot snapshot) {

                                int waiting = 0;
                                int serving = 0;
                                int completed = 0;
                                int cancelled = 0;
                                int skipped = 0;

                                String currentlyServing = "None";

                                long oldestWaitingTime =
                                        Long.MAX_VALUE;

                                for (DataSnapshot token :
                                        snapshot.getChildren()) {

                                    String tokenQueueId =
                                            getString(
                                                    token,
                                                    "queueId"
                                            );

                                    if (!queueId.equals(tokenQueueId)) {
                                        continue;
                                    }

                                    String status =
                                            getString(
                                                    token,
                                                    "status"
                                            );

                                    if (status == null) {
                                        continue;
                                    }

                                    if (isWaitingStatus(status)) {

                                        waiting++;

                                        Long createdAt =
                                                getLong(
                                                        token,
                                                        "createdAt"
                                                );

                                        if (createdAt == null) {
                                            createdAt = 0L;
                                        }

                                        if (createdAt < oldestWaitingTime) {
                                            oldestWaitingTime = createdAt;
                                        }

                                    } else if (
                                            status.equalsIgnoreCase("Serving")
                                    ) {

                                        serving++;

                                        String number =
                                                getString(
                                                        token,
                                                        "tokenNumber"
                                                );

                                        if (number != null) {
                                            currentlyServing = number;
                                        }

                                    } else if (
                                            status.equalsIgnoreCase("Served")
                                                    || status.equalsIgnoreCase(
                                                    "Completed"
                                            )
                                    ) {

                                        completed++;

                                    } else if (
                                            status.equalsIgnoreCase("Cancelled")
                                    ) {

                                        cancelled++;

                                    } else if (
                                            status.equalsIgnoreCase("Skipped")
                                    ) {

                                        skipped++;
                                    }
                                }

                                Map<String, Object> updates =
                                        new HashMap<>();

                                updates.put(
                                        "peopleWaiting",
                                        waiting
                                );

                                updates.put(
                                        "waitingCount",
                                        waiting
                                );

                                updates.put(
                                        "currentWaiting",
                                        waiting
                                );

                                updates.put(
                                        "servingCount",
                                        serving
                                );

                                updates.put(
                                        "currentlyServing",
                                        currentlyServing
                                );

                                updates.put(
                                        "completedCount",
                                        completed
                                );

                                updates.put(
                                        "cancelledCount",
                                        cancelled
                                );

                                updates.put(
                                        "skippedCount",
                                        skipped
                                );

                                // Basic estimate: five minutes per
                                // waiting customer.
                                updates.put(
                                        "estimatedWait",
                                        waiting * 5
                                );

                                updates.put(
                                        "estimatedWaitMinutes",
                                        waiting * 5
                                );

                                updates.put(
                                        "estimatedWaitTime",
                                        waiting * 5
                                );

                                updates.put(
                                        "updatedAt",
                                        System.currentTimeMillis()
                                );

                                root.child("Queues")
                                        .child(queueId)
                                        .updateChildren(updates);
                            }

                            @Override
                            public void onCancelled(
                                    @NonNull DatabaseError error) {

                                // The caller can continue operating.
                                // Firebase rules must allow an active
                                // Admin to read Tokens and update Queues.
                            }
                        }
                );
    }

    // --------------------------------------------------
    // TOKEN STATUS HELPERS
    // --------------------------------------------------

    public static boolean isWaitingStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    public static boolean isServingStatus(String status) {

        return status != null
                && status.equalsIgnoreCase("Serving");
    }

    public static boolean isCompletedStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Completed"));
    }

    public static boolean isCancelledStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Cancelled")
                || status.equalsIgnoreCase("Skipped"));
    }

    public static boolean isActiveTokenStatus(String status) {

        return isWaitingStatus(status)
                || isServingStatus(status);
    }

    public static boolean isTerminalStatus(String status) {

        return isCompletedStatus(status)
                || isCancelledStatus(status);
    }

    // --------------------------------------------------
    // SNAPSHOT HELPERS
    // --------------------------------------------------

    public static String getString(
            DataSnapshot snapshot,
            String key) {

        Object value = snapshot.child(key).getValue();

        if (value == null) {
            return null;
        }

        return String.valueOf(value);
    }

    public static Long getLong(
            DataSnapshot snapshot,
            String key) {

        Object value = snapshot.child(key).getValue();

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        if (value instanceof String) {

            try {
                return Long.parseLong((String) value);

            } catch (NumberFormatException ignored) {
                return null;
            }
        }

        return null;
    }
}