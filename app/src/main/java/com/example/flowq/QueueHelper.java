package com.example.flowq;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public final class QueueHelper {

    private static final String STATUS_WAITING = "Waiting";
    private static final String STATUS_SERVING = "Serving";
    private static final String STATUS_SERVED = "Served";
    private static final String STATUS_CANCELLED = "Cancelled";
    private static final String STATUS_SKIPPED = "Skipped";

    private QueueHelper() {
        // Utility class
    }

    // --------------------------------------------------
    // SEND CUSTOMER NOTIFICATION
    // --------------------------------------------------

    public static void sendNotification(
            String uid,
            String title,
            String message,
            String type) {

        if (isEmpty(uid) || "walk-in".equalsIgnoreCase(uid)) {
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

    // --------------------------------------------------
    // CUSTOMER TOKEN: SERVING
    // --------------------------------------------------

    public static void syncServingToken(
            String uid,
            String tokenId,
            String tokenNumber,
            DatabaseReference.CompletionListener listener) {

        if (isEmpty(uid) || isEmpty(tokenId)) {
            notifyError(listener, "Customer ID or token ID is missing.");
            return;
        }

        updateCustomerToken(
                uid,
                tokenId,
                STATUS_SERVING,
                "servedAt",
                "It's your turn!",
                "Please proceed to the service counter. Token "
                        + safeText(tokenNumber)
                        + " is now being served.",
                listener
        );
    }

    // --------------------------------------------------
    // CUSTOMER TOKEN: COMPLETED
    // --------------------------------------------------

    public static void syncCompletedToken(
            String uid,
            String tokenId,
            String tokenNumber,
            DatabaseReference.CompletionListener listener) {

        if (isEmpty(uid) || isEmpty(tokenId)) {
            notifyError(listener, "Customer ID or token ID is missing.");
            return;
        }

        updateCustomerToken(
                uid,
                tokenId,
                STATUS_SERVED,
                "completedAt",
                "Service completed",
                "Your service for token "
                        + safeText(tokenNumber)
                        + " has been completed.",
                listener
        );
    }

    // --------------------------------------------------
    // CUSTOMER TOKEN: CANCELLED OR SKIPPED
    // --------------------------------------------------

    public static void syncFinalTokenStatus(
            String uid,
            String tokenId,
            String tokenNumber,
            String status,
            DatabaseReference.CompletionListener listener) {

        if (isEmpty(uid) || isEmpty(tokenId)) {
            notifyError(listener, "Customer ID or token ID is missing.");
            return;
        }

        if (!STATUS_CANCELLED.equalsIgnoreCase(status)
                && !STATUS_SKIPPED.equalsIgnoreCase(status)) {

            notifyError(listener, "Unsupported final token status.");
            return;
        }

        String finalStatus = STATUS_CANCELLED.equalsIgnoreCase(status)
                ? STATUS_CANCELLED : STATUS_SKIPPED;

        String title = STATUS_CANCELLED.equals(finalStatus)
                ? "Token cancelled" : "Token skipped";

        String message = "Your token "
                + safeText(tokenNumber)
                + " has been marked as "
                + finalStatus + ".";

        updateCustomerToken(
                uid,
                tokenId,
                finalStatus,
                STATUS_CANCELLED.equals(finalStatus)
                        ? "cancelledAt" : "skippedAt",
                title,
                message,
                listener
        );
    }

    // --------------------------------------------------
    // UPDATE TOKEN IN BOTH DATABASE LOCATIONS
    // AND CREATE CUSTOMER NOTIFICATION
    // --------------------------------------------------

    private static void updateCustomerToken(
            String uid,
            String tokenId,
            String status,
            String timeField,
            String notificationTitle,
            String notificationMessage,
            DatabaseReference.CompletionListener listener) {

        if (isEmpty(uid) || isEmpty(tokenId)) {
            notifyError(listener, "Customer ID or token ID is missing.");
            return;
        }

        DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        DatabaseReference notificationRef = root
                .child("Notifications")
                .child(uid)
                .push();

        long currentTime = System.currentTimeMillis();

        Map<String, Object> updates = new HashMap<>();

        // Main token record
        updates.put(
                "Tokens/" + tokenId + "/status",
                status
        );

        updates.put(
                "Tokens/" + tokenId + "/" + timeField,
                currentTime
        );

        // Customer's token record
        updates.put(
                "UserTokens/" + uid + "/" + tokenId + "/status",
                status
        );

        updates.put(
                "UserTokens/" + uid + "/" + tokenId + "/" + timeField,
                currentTime
        );

        // Notification record
        Map<String, Object> notification = new HashMap<>();

        notification.put("notificationId", notificationRef.getKey());
        notification.put("title", notificationTitle);
        notification.put("message", notificationMessage);
        notification.put("type", "Queue");
        notification.put("timestamp", currentTime);
        notification.put("isRead", false);

        updates.put(
                "Notifications/" + uid + "/" + notificationRef.getKey(),
                notification
        );

        // One atomic multi-location update
        root.updateChildren(updates, listener);
    }

    // --------------------------------------------------
    // UPDATE TOKEN STATUS IN BOTH LOCATIONS
    // --------------------------------------------------

    public static void updateTokenStatus(
            String uid,
            String tokenId,
            String status,
            DatabaseReference.CompletionListener listener) {

        if (isEmpty(tokenId) || isEmpty(status)) {
            notifyError(listener, "Token ID or status is missing.");
            return;
        }

        DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        Map<String, Object> updates = new HashMap<>();

        updates.put("Tokens/" + tokenId + "/status", status);

        if (!isEmpty(uid)) {
            updates.put(
                    "UserTokens/" + uid + "/" + tokenId + "/status",
                    status
            );
        }

        long currentTime = System.currentTimeMillis();

        if (STATUS_SERVING.equalsIgnoreCase(status)) {
            updates.put("Tokens/" + tokenId + "/servedAt", currentTime);

            if (!isEmpty(uid)) {
                updates.put(
                        "UserTokens/" + uid + "/" + tokenId + "/servedAt",
                        currentTime
                );
            }

        } else if (STATUS_SERVED.equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status)) {

            updates.put("Tokens/" + tokenId + "/completedAt", currentTime);

            if (!isEmpty(uid)) {
                updates.put(
                        "UserTokens/" + uid + "/" + tokenId + "/completedAt",
                        currentTime
                );
            }

        } else if (STATUS_CANCELLED.equalsIgnoreCase(status)) {
            updates.put("Tokens/" + tokenId + "/cancelledAt", currentTime);

            if (!isEmpty(uid)) {
                updates.put(
                        "UserTokens/" + uid + "/" + tokenId + "/cancelledAt",
                        currentTime
                );
            }

        } else if (STATUS_SKIPPED.equalsIgnoreCase(status)) {
            updates.put("Tokens/" + tokenId + "/skippedAt", currentTime);

            if (!isEmpty(uid)) {
                updates.put(
                        "UserTokens/" + uid + "/" + tokenId + "/skippedAt",
                        currentTime
                );
            }
        }

        root.updateChildren(updates, listener);
    }

    // --------------------------------------------------
    // ADMIN ACTIVITY LOG
    // --------------------------------------------------

    public static void logAdminAction(
            String adminUid,
            String title,
            String description) {

        if (isEmpty(adminUid)) {
            return;
        }

        DatabaseReference ref = FirebaseDatabase.getInstance()
                .getReference("ActivityLogs")
                .child(adminUid)
                .push();

        Map<String, Object> data = new HashMap<>();

        data.put("activityId", ref.getKey());
        data.put("title", title);
        data.put("description", description);
        data.put("timestamp", System.currentTimeMillis());
        data.put("type", "Queue");

        ref.setValue(data);
    }

    // --------------------------------------------------
    // RECALCULATE QUEUE STATISTICS
    // --------------------------------------------------

    public static void updateQueueStatistics(final String queueId) {

        if (isEmpty(queueId)) {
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
                        int skipped = 0;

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

                            if (isEmpty(status)) {
                                continue;
                            }

                            if (isWaiting(status)) {
                                waiting++;
                            } else if (STATUS_SERVING.equalsIgnoreCase(status)) {
                                serving++;
                            } else if (STATUS_SERVED.equalsIgnoreCase(status)
                                    || "Completed".equalsIgnoreCase(status)) {
                                completed++;
                            } else if (STATUS_CANCELLED.equalsIgnoreCase(status)) {
                                cancelled++;
                            } else if (STATUS_SKIPPED.equalsIgnoreCase(status)) {
                                skipped++;
                            }
                        }

                        Map<String, Object> updates = new HashMap<>();

                        updates.put("peopleWaiting", waiting);
                        updates.put("waitingCount", waiting);
                        updates.put("currentWaiting", waiting);

                        updates.put("currentlyServing", serving);

                        updates.put("completedCount", completed);
                        updates.put("servedCount", completed);

                        updates.put("cancelledCount", cancelled);
                        updates.put("skippedCount", skipped);

                        updates.put("estimatedWait", waiting * 5);
                        updates.put("estimatedWaitTime", waiting * 5);

                        updates.put(
                                "updatedAt",
                                System.currentTimeMillis()
                        );

                        root.child("Queues")
                                .child(queueId)
                                .updateChildren(updates);
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {
                        // Firebase read permission or connection error.
                    }
                }
        );
    }

    // --------------------------------------------------
    // GET WAITING TOKEN COUNT
    // --------------------------------------------------

    public static void getWaitingCount(
            String queueId,
            final WaitingCountListener listener) {

        if (isEmpty(queueId) || listener == null) {
            return;
        }

        FirebaseDatabase.getInstance()
                .getReference("Tokens")
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {

                            @Override
                            public void onDataChange(DataSnapshot snapshot) {

                                int count = 0;

                                for (DataSnapshot token :
                                        snapshot.getChildren()) {

                                    String tokenQueueId =
                                            token.child("queueId")
                                                    .getValue(String.class);

                                    String status =
                                            token.child("status")
                                                    .getValue(String.class);

                                    if (queueId.equals(tokenQueueId)
                                            && isWaiting(status)) {
                                        count++;
                                    }
                                }

                                listener.onCountReceived(count);
                            }

                            @Override
                            public void onCancelled(DatabaseError error) {
                                listener.onError(error);
                            }
                        }
                );
    }

    // --------------------------------------------------
    // WAITING COUNT CALLBACK
    // --------------------------------------------------

    public interface WaitingCountListener {

        void onCountReceived(int count);

        void onError(DatabaseError error);
    }

    // --------------------------------------------------
    // ERROR CALLBACK
    // --------------------------------------------------

    private static void notifyError(
            DatabaseReference.CompletionListener listener,
            String message) {

        if (listener != null) {
            listener.onComplete(
                    DatabaseError.fromException(
                            new IllegalArgumentException(message)
                    ),
                    null
            );
        }
    }

    // --------------------------------------------------
    // HELPER METHODS
    // --------------------------------------------------

    private static boolean isWaiting(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private static boolean isEmpty(String value) {

        return value == null || value.trim().isEmpty();
    }

    private static String safeText(String value) {

        return value == null || value.trim().isEmpty()
                ? "N/A" : value;
    }
}