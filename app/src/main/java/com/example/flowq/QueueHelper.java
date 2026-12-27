package com.example.flowq;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public final class QueueHelper {

    public static final String WAITING = "Waiting";
    public static final String SERVING = "Serving";
    public static final String SERVED = "Served";
    public static final String SKIPPED = "Skipped";
    public static final String CANCELLED = "Cancelled";

    private static final String ACTION_SERVE = "SERVE";
    private static final String ACTION_COMPLETE = "COMPLETE";
    private static final String ACTION_SKIP = "SKIP";

    private QueueHelper() {
    }

    // --------------------------------------------------
    // RESULT AND CALLBACK
    // --------------------------------------------------

    public static class LinkedTokenResult {
        public String queueId;
        public String tokenId;
        public String userId;
        public String tokenNumber;
        public String status;
        public long createdAt;
    }

    public interface LinkedTokenListener {
        void onComplete(DatabaseError error, LinkedTokenResult result);
    }

    // --------------------------------------------------
    // CUSTOMER: APPEND TOKEN TO LINKED LIST
    //
    // Queues/{queueId}
    //   headTokenId
    //   tailTokenId
    //   lastTokenNumber
    //   linkedTokens/{tokenId}
    //       tokenId
    //       queueId
    //       userId
    //       tokenNumber
    //       status
    //       createdAt
    //       nextTokenId
    // --------------------------------------------------

    public static void appendToken(
            final String queueId,
            final String uid,
            final LinkedTokenListener listener) {

        if (isEmpty(queueId) || isEmpty(uid)) {
            notifyLinkedError(listener, "Queue ID or user ID is missing.");
            return;
        }

        final DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        final DatabaseReference queueRef =
                root.child("Queues").child(queueId);

        final String tokenId =
                root.child("Tokens").push().getKey();

        if (isEmpty(tokenId)) {
            notifyLinkedError(listener, "Could not generate token ID.");
            return;
        }

        final long createdAt = System.currentTimeMillis();
        final String[] generatedNumber = new String[1];

        queueRef.runTransaction(
                new Transaction.Handler() {

                    @Override
                    public Transaction.Result doTransaction(
                            MutableData queueData) {

                        if (queueData.getValue() == null) {
                            return Transaction.abort();
                        }

                        Boolean active =
                                queueData.child("isActive").getValue(Boolean.class);

                        String queueStatus =
                                queueData.child("status").getValue(String.class);

                        boolean isOpen = Boolean.TRUE.equals(active)
                                || "Open".equalsIgnoreCase(queueStatus)
                                || "Active".equalsIgnoreCase(queueStatus);

                        if (!isOpen) {
                            return Transaction.abort();
                        }

                        long lastNumber = readLong(
                                queueData.child("lastTokenNumber")
                        );

                        long nextNumber = lastNumber + 1L;
                        generatedNumber[0] = String.valueOf(nextNumber);

                        MutableData linkedTokens =
                                queueData.child("linkedTokens");

                        String headId = readString(
                                queueData.child("headTokenId")
                        );

                        String tailId = readString(
                                queueData.child("tailTokenId")
                        );

                        Map<String, Object> node =
                                new HashMap<String, Object>();

                        node.put("tokenId", tokenId);
                        node.put("queueId", queueId);
                        node.put("userId", uid);
                        node.put("tokenNumber", nextNumber);
                        node.put("status", WAITING);
                        node.put("createdAt", createdAt);
                        node.put("nextTokenId", "");

                        if (isEmpty(headId)) {

                            // Empty linked list: new node is head and tail.
                            queueData.child("headTokenId").setValue(tokenId);
                            queueData.child("tailTokenId").setValue(tokenId);

                        } else {

                            // Append to the current tail.
                            if (isEmpty(tailId)) {
                                return Transaction.abort();
                            }

                            MutableData tailNode =
                                    linkedTokens.child(tailId);

                            if (tailNode.getValue() == null) {
                                return Transaction.abort();
                            }

                            String existingNext = readString(
                                    tailNode.child("nextTokenId")
                            );

                            if (!isEmpty(existingNext)) {
                                return Transaction.abort();
                            }

                            tailNode.child("nextTokenId").setValue(tokenId);
                            queueData.child("tailTokenId").setValue(tokenId);
                        }

                        linkedTokens.child(tokenId).setValue(node);

                        queueData.child("lastTokenNumber")
                                .setValue(nextNumber);

                        queueData.child("updatedAt")
                                .setValue(createdAt);

                        return Transaction.success(queueData);
                    }

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            boolean committed,
                            DataSnapshot snapshot) {

                        if (error != null) {
                            notifyLinkedError(listener, error.getMessage());
                            return;
                        }

                        if (!committed || snapshot == null) {
                            notifyLinkedError(
                                    listener,
                                    "Queue is paused or its linked-list data is invalid."
                            );
                            return;
                        }

                        DataSnapshot node =
                                snapshot.child("linkedTokens").child(tokenId);

                        String number = readString(node.child("tokenNumber"));

                        if (number == null) {
                            number = generatedNumber[0];
                        }

                        final LinkedTokenResult result =
                                createResult(queueId, node, tokenId, uid, number);

                        // The linked-list transaction is the canonical write.
                        // These two records are synchronized after it succeeds.
                        syncTokenMirrors(
                                result,
                                WAITING,
                                null,
                                "Token created",
                                "Your queue token " + number + " has been created.",
                                new DatabaseReference.CompletionListener() {
                                    @Override
                                    public void onComplete(
                                            DatabaseError syncError,
                                            DatabaseReference ref) {

                                        if (listener != null) {
                                            listener.onComplete(syncError, result);
                                        }
                                    }
                                }
                        );
                    }
                },
                false
        );
    }

    // --------------------------------------------------
    // ADMIN: SERVE CURRENT HEAD
    // Head remains unchanged while the token is Serving.
    // --------------------------------------------------

    public static void serveNext(
            String queueId,
            LinkedTokenListener listener) {

        processHead(queueId, ACTION_SERVE, listener);
    }

    // --------------------------------------------------
    // ADMIN: COMPLETE CURRENT HEAD
    // Mark Served, then advance head.
    // --------------------------------------------------

    public static void completeHead(
            String queueId,
            LinkedTokenListener listener) {

        processHead(queueId, ACTION_COMPLETE, listener);
    }

    // --------------------------------------------------
    // ADMIN: SKIP CURRENT HEAD
    // Mark Skipped, then advance head.
    // --------------------------------------------------

    public static void skipHead(
            String queueId,
            LinkedTokenListener listener) {

        processHead(queueId, ACTION_SKIP, listener);
    }

    // --------------------------------------------------
    // LINKED-LIST HEAD TRANSACTION
    // --------------------------------------------------

    private static void processHead(
            final String queueId,
            final String action,
            final LinkedTokenListener listener) {

        if (isEmpty(queueId)) {
            notifyLinkedError(listener, "Queue ID is missing.");
            return;
        }

        final DatabaseReference queueRef =
                FirebaseDatabase.getInstance()
                        .getReference("Queues")
                        .child(queueId);

        final String[] processedId = new String[1];

        queueRef.runTransaction(
                new Transaction.Handler() {

                    @Override
                    public Transaction.Result doTransaction(
                            MutableData queueData) {

                        if (queueData.getValue() == null) {
                            return Transaction.abort();
                        }

                        String headId = readString(
                                queueData.child("headTokenId")
                        );

                        if (isEmpty(headId)) {
                            return Transaction.abort();
                        }

                        MutableData node =
                                queueData.child("linkedTokens").child(headId);

                        if (node.getValue() == null) {
                            return Transaction.abort();
                        }

                        String currentStatus = readString(
                                node.child("status")
                        );

                        if (ACTION_SERVE.equals(action)) {

                            if (!isWaiting(currentStatus)) {
                                return Transaction.abort();
                            }

                            node.child("status").setValue(SERVING);
                            node.child("servedAt")
                                    .setValue(System.currentTimeMillis());

                        } else if (ACTION_COMPLETE.equals(action)) {

                            if (!SERVING.equalsIgnoreCase(currentStatus)) {
                                return Transaction.abort();
                            }

                            node.child("status").setValue(SERVED);
                            node.child("completedAt")
                                    .setValue(System.currentTimeMillis());

                            advanceHead(queueData, node);

                        } else if (ACTION_SKIP.equals(action)) {

                            if (!isWaiting(currentStatus)
                                    && !SERVING.equalsIgnoreCase(currentStatus)) {
                                return Transaction.abort();
                            }

                            node.child("status").setValue(SKIPPED);
                            node.child("skippedAt")
                                    .setValue(System.currentTimeMillis());

                            advanceHead(queueData, node);

                        } else {
                            return Transaction.abort();
                        }

                        processedId[0] = headId;

                        queueData.child("updatedAt")
                                .setValue(System.currentTimeMillis());

                        return Transaction.success(queueData);
                    }

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            boolean committed,
                            DataSnapshot snapshot) {

                        if (error != null) {
                            notifyLinkedError(listener, error.getMessage());
                            return;
                        }

                        if (!committed || snapshot == null
                                || isEmpty(processedId[0])) {
                            notifyLinkedError(
                                    listener,
                                    "No valid token is available for this action."
                            );
                            return;
                        }

                        DataSnapshot node = snapshot
                                .child("linkedTokens")
                                .child(processedId[0]);

                        String uid = readString(node.child("userId"));
                        String number = readString(node.child("tokenNumber"));

                        if (number == null) {
                            number = processedId[0];
                        }

                        String finalStatus;

                        if (ACTION_SERVE.equals(action)) {
                            finalStatus = SERVING;
                        } else if (ACTION_COMPLETE.equals(action)) {
                            finalStatus = SERVED;
                        } else {
                            finalStatus = SKIPPED;
                        }

                        final LinkedTokenResult result =
                                createResult(
                                        queueId,
                                        node,
                                        processedId[0],
                                        uid,
                                        number
                                );

                        result.status = finalStatus;

                        String title;
                        String message;

                        if (SERVING.equals(finalStatus)) {
                            title = "It's your turn!";
                            message = "Please proceed. Token " + number
                                    + " is now being served.";
                        } else if (SERVED.equals(finalStatus)) {
                            title = "Service completed";
                            message = "Your token " + number
                                    + " has been completed.";
                        } else {
                            title = "Token skipped";
                            message = "Your token " + number
                                    + " has been skipped by the admin.";
                        }

                        syncTokenMirrors(
                                result,
                                finalStatus,
                                timestampField(finalStatus),
                                title,
                                message,
                                new DatabaseReference.CompletionListener() {
                                    @Override
                                    public void onComplete(
                                            DatabaseError syncError,
                                            DatabaseReference ref) {

                                        if (listener != null) {
                                            listener.onComplete(syncError, result);
                                        }
                                    }
                                }
                        );
                    }
                },
                false
        );
    }

    private static void advanceHead(
            MutableData queueData,
            MutableData currentNode) {

        String nextId = readString(
                currentNode.child("nextTokenId")
        );

        if (isEmpty(nextId)) {
            queueData.child("headTokenId").setValue(null);
            queueData.child("tailTokenId").setValue(null);
        } else {
            queueData.child("headTokenId").setValue(nextId);
        }
    }

    // --------------------------------------------------
    // SYNCHRONIZE CUSTOMER RECORDS AND NOTIFICATION
    // --------------------------------------------------

    private static void syncTokenMirrors(
            LinkedTokenResult result,
            String status,
            String timeField,
            String notificationTitle,
            String notificationMessage,
            DatabaseReference.CompletionListener listener) {

        if (result == null || isEmpty(result.tokenId)) {
            notifyError(listener, "Token information is missing.");
            return;
        }

        DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();


        Map<String, Object> updates =
                new HashMap<String, Object>();

        long now = System.currentTimeMillis();

        String tokenPath = "Tokens/" + result.tokenId;

        updates.put(tokenPath + "/tokenId", result.tokenId);
        updates.put(tokenPath + "/queueId", result.queueId);
        updates.put(tokenPath + "/userId", result.userId);
        updates.put(tokenPath + "/tokenNumber", parseNumber(result.tokenNumber));
        updates.put(tokenPath + "/status", status);
        updates.put(tokenPath + "/createdAt", result.createdAt);

        if (!isEmpty(timeField)) {
            updates.put(tokenPath + "/" + timeField, now);
        }

        if (!isEmpty(result.userId)) {

            String userTokenPath =
                    "UserTokens/" + result.userId + "/" + result.tokenId;

            updates.put(userTokenPath + "/tokenId", result.tokenId);
            updates.put(userTokenPath + "/queueId", result.queueId);
            updates.put(userTokenPath + "/userId", result.userId);
            updates.put(
                    userTokenPath + "/tokenNumber",
                    parseNumber(result.tokenNumber)
            );
            updates.put(userTokenPath + "/status", status);
            updates.put(userTokenPath + "/createdAt", result.createdAt);

            if (!isEmpty(timeField)) {
                updates.put(userTokenPath + "/" + timeField, now);
            }

            if (!isEmpty(notificationTitle)
                    && !isEmpty(notificationMessage)) {

                DatabaseReference notificationRef = root
                        .child("Notifications")
                        .child(result.userId)
                        .push();

                Map<String, Object> notification =
                        new HashMap<String, Object>();

                notification.put(
                        "notificationId",
                        notificationRef.getKey()
                );
                notification.put("title", notificationTitle);
                notification.put("message", notificationMessage);
                notification.put("type", "Queue");
                notification.put("timestamp", now);
                notification.put("isRead", false);

                updates.put(
                        "Notifications/" + result.userId + "/"
                                + notificationRef.getKey(),
                        notification
                );
            }
        }

        root.updateChildren(updates, listener);
    }

    private static String timestampField(String status) {

        if (SERVING.equals(status)) {
            return "servedAt";
        }

        if (SERVED.equals(status)) {
            return "completedAt";
        }

        if (SKIPPED.equals(status)) {
            return "skippedAt";
        }

        return null;
    }

    // --------------------------------------------------
    // EXISTING COMPATIBILITY METHODS
    // --------------------------------------------------

    public static void syncServingToken(
            String uid,
            String tokenId,
            String tokenNumber,
            DatabaseReference.CompletionListener listener) {

        syncLegacyStatus(
                uid, tokenId, tokenNumber, SERVING,
                "servedAt", "It's your turn!",
                "Please proceed to the service counter. Token "
                        + safeText(tokenNumber) + " is now being served.",
                listener
        );
    }

    public static void syncCompletedToken(
            String uid,
            String tokenId,
            String tokenNumber,
            DatabaseReference.CompletionListener listener) {

        syncLegacyStatus(
                uid, tokenId, tokenNumber, SERVED,
                "completedAt", "Service completed",
                "Your service for token " + safeText(tokenNumber)
                        + " has been completed.",
                listener
        );
    }

    public static void syncFinalTokenStatus(
            String uid,
            String tokenId,
            String tokenNumber,
            String status,
            DatabaseReference.CompletionListener listener) {

        if (!CANCELLED.equalsIgnoreCase(status)
                && !SKIPPED.equalsIgnoreCase(status)) {
            notifyError(listener, "Unsupported final token status.");
            return;
        }

        String finalStatus = CANCELLED.equalsIgnoreCase(status)
                ? CANCELLED : SKIPPED;

        String timeField = CANCELLED.equals(finalStatus)
                ? "cancelledAt" : "skippedAt";

        syncLegacyStatus(
                uid,
                tokenId,
                tokenNumber,
                finalStatus,
                timeField,
                "Token " + finalStatus.toLowerCase(),
                "Your token " + safeText(tokenNumber)
                        + " has been marked as " + finalStatus + ".",
                listener
        );
    }

    private static void syncLegacyStatus(
            String uid,
            String tokenId,
            String tokenNumber,
            String status,
            String timeField,
            String title,
            String message,
            DatabaseReference.CompletionListener listener) {

        if (isEmpty(tokenId)) {
            notifyError(listener, "Token ID is missing.");
            return;
        }

        DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        Map<String, Object> updates =
                new HashMap<String, Object>();

        long now = System.currentTimeMillis();

        updates.put("Tokens/" + tokenId + "/status", status);
        updates.put("Tokens/" + tokenId + "/" + timeField, now);

        if (!isEmpty(uid)) {
            updates.put(
                    "UserTokens/" + uid + "/" + tokenId + "/status",
                    status
            );
            updates.put(
                    "UserTokens/" + uid + "/" + tokenId + "/" + timeField,
                    now
            );

            DatabaseReference notificationRef = root
                    .child("Notifications")
                    .child(uid)
                    .push();

            Map<String, Object> notification =
                    new HashMap<String, Object>();

            notification.put("notificationId", notificationRef.getKey());
            notification.put("title", title);
            notification.put("message", message);
            notification.put("type", "Queue");
            notification.put("timestamp", now);
            notification.put("isRead", false);

            updates.put(
                    "Notifications/" + uid + "/" + notificationRef.getKey(),
                    notification
            );
        }

        root.updateChildren(updates, listener);
    }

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

        Map<String, Object> updates =
                new HashMap<String, Object>();

        updates.put("Tokens/" + tokenId + "/status", status);

        if (!isEmpty(uid)) {
            updates.put(
                    "UserTokens/" + uid + "/" + tokenId + "/status",
                    status
            );
        }

        root.updateChildren(updates, listener);
    }

    // --------------------------------------------------
    // NOTIFICATIONS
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

        Map<String, Object> data =
                new HashMap<String, Object>();

        data.put("notificationId", ref.getKey());
        data.put("title", title);
        data.put("message", message);
        data.put("type", type);
        data.put("timestamp", System.currentTimeMillis());
        data.put("isRead", false);

        ref.setValue(data);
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

        Map<String, Object> data =
                new HashMap<String, Object>();

        data.put("activityId", ref.getKey());
        data.put("title", title);
        data.put("description", description);
        data.put("timestamp", System.currentTimeMillis());
        data.put("type", "Queue");

        ref.setValue(data);
    }

    // --------------------------------------------------
    // LINKED-LIST STATISTICS
    // --------------------------------------------------

    public static void updateQueueStatistics(final String queueId) {

        if (isEmpty(queueId)) {
            return;
        }

        final DatabaseReference queueRef =
                FirebaseDatabase.getInstance()
                        .getReference("Queues")
                        .child(queueId);

        queueRef.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(DataSnapshot queue) {

                        int waiting = 0;
                        int serving = 0;
                        int completed = 0;
                        int skipped = 0;
                        int cancelled = 0;

                        DataSnapshot nodes = queue.child("linkedTokens");

                        for (DataSnapshot node : nodes.getChildren()) {

                            String status =
                                    readString(node.child("status"));

                            if (isWaiting(status)) {
                                waiting++;
                            } else if (SERVING.equalsIgnoreCase(status)) {
                                serving++;
                            } else if (SERVED.equalsIgnoreCase(status)) {
                                completed++;
                            } else if (SKIPPED.equalsIgnoreCase(status)) {
                                skipped++;
                            } else if (CANCELLED.equalsIgnoreCase(status)) {
                                cancelled++;
                            }
                        }

                        Map<String, Object> updates =
                                new HashMap<String, Object>();

                        updates.put("peopleWaiting", waiting);
                        updates.put("waitingCount", waiting);
                        updates.put("currentWaiting", waiting);
                        updates.put("currentlyServing", serving);
                        updates.put("completedCount", completed);
                        updates.put("servedCount", completed);
                        updates.put("skippedCount", skipped);
                        updates.put("cancelledCount", cancelled);
                        updates.put("estimatedWait", waiting * 5);
                        updates.put("estimatedWaitTime", waiting * 5);
                        updates.put("updatedAt", System.currentTimeMillis());

                        queueRef.updateChildren(updates);
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {
                    }
                }
        );
    }

    public static void getWaitingCount(
            final String queueId,
            final WaitingCountListener listener) {

        if (isEmpty(queueId) || listener == null) {
            return;
        }

        FirebaseDatabase.getInstance()
                .getReference("Queues")
                .child(queueId)
                .child("linkedTokens")
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {

                            @Override
                            public void onDataChange(DataSnapshot snapshot) {

                                int count = 0;

                                for (DataSnapshot node : snapshot.getChildren()) {
                                    if (isWaiting(
                                            readString(node.child("status")))) {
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

    public interface WaitingCountListener {
        void onCountReceived(int count);
        void onError(DatabaseError error);
    }

    // --------------------------------------------------
    // RESULT HELPERS
    // --------------------------------------------------

    private static LinkedTokenResult createResult(
            String queueId,
            DataSnapshot node,
            String tokenId,
            String uid,
            String number) {

        LinkedTokenResult result = new LinkedTokenResult();

        result.queueId = queueId;
        result.tokenId = tokenId;
        result.userId = uid;
        result.tokenNumber = number;
        result.status = readString(node.child("status"));
        result.createdAt = readLong(node.child("createdAt"));

        return result;
    }

    private static long parseNumber(String value) {
        try {
            return Long.parseLong(value);
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private static long readLong(DataSnapshot snapshot) {
        if (snapshot == null) {
            return 0L;
        }

        Object value = snapshot.getValue();

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }

        return 0L;
    }

    // MutableData is used inside Firebase transactions.
    private static long readLong(MutableData data) {
        if (data == null) {
            return 0L;
        }

        Object value = data.getValue();

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        if (value != null) {
            try {
                return Long.parseLong(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }

        return 0L;
    }

    private static String readString(DataSnapshot snapshot) {
        if (snapshot == null) {
            return null;
        }

        Object value = snapshot.getValue();

        if (value == null) {
            return null;
        }

        return String.valueOf(value);
    }

    // MutableData is used inside Firebase transactions.
    private static String readString(MutableData data) {
        if (data == null) {
            return null;
        }

        Object value = data.getValue();

        if (value == null) {
            return null;
        }

        return String.valueOf(value);
    }

    private static boolean isWaiting(String status) {
        return status != null
                && (WAITING.equalsIgnoreCase(status)
                || "Pending".equalsIgnoreCase(status)
                || "Next".equalsIgnoreCase(status));
    }

    private static boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String safeText(String value) {
        return isEmpty(value) ? "N/A" : value;
    }

    private static void notifyLinkedError(
            LinkedTokenListener listener,
            String message) {

        if (listener != null) {
            listener.onComplete(
                    DatabaseError.fromException(
                            new IllegalStateException(message)
                    ),
                    null
            );
        }
    }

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
}