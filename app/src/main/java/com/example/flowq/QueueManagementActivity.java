package com.example.flowq;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class QueueManagementActivity extends AppCompatActivity {

    private DatabaseReference rootRef;
    private DatabaseReference queuesRef;

    private LinearLayout queueCardsContainer;
    private TextView tvQueueSummary;

    private DataSnapshot latestQueues;
    private ValueEventListener queueListener;

    private final Set<String> actionsInProgress =
            new HashSet<String>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_management);

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(
                    this,
                    "Please log in again.",
                    Toast.LENGTH_LONG
            ).show();
            finish();
            return;
        }

        rootRef = FirebaseDatabase.getInstance().getReference();
        queuesRef = rootRef.child("Queues");

        queueCardsContainer =
                findViewById(R.id.queueCardsContainer);

        tvQueueSummary =
                findViewById(R.id.tvQueueSummary);

        findViewById(R.id.btnCreateQueue).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showCreateQueueDialog();
                    }
                }
        );

        loadQueues();
    }

    // --------------------------------------------------
    // LOAD QUEUES
    // --------------------------------------------------

    private void loadQueues() {

        queueListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                latestQueues = snapshot;
                renderQueues();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                showError(
                        "Unable to load queues: "
                                + error.getMessage()
                );
            }
        };

        queuesRef.addValueEventListener(queueListener);
    }

    // --------------------------------------------------
    // RENDER QUEUE CARDS
    // --------------------------------------------------

    private void renderQueues() {

        if (queueCardsContainer == null
                || latestQueues == null) {
            return;
        }

        queueCardsContainer.removeAllViews();

        int queueCount = 0;
        int activeCount = 0;
        int totalWaiting = 0;

        for (DataSnapshot queue : latestQueues.getChildren()) {

            final String queueId = queue.getKey();

            if (queueId == null) {
                continue;
            }

            queueCount++;

            int waiting = countLinkedStatus(queue, "Waiting");
            int serving = countLinkedStatus(queue, "Serving");

            boolean active = isQueueActive(queue);

            if (active) {
                activeCount++;
            }

            totalWaiting += waiting;

            DataSnapshot headNode = getHeadNode(queue);

            String currentTokenNumber = null;
            String currentTokenStatus = null;

            if (headNode != null) {
                currentTokenNumber =
                        readString(headNode, "tokenNumber");

                currentTokenStatus =
                        readString(headNode, "status");
            }

            queueCardsContainer.addView(
                    createQueueCard(
                            queueId,
                            getQueueName(queue),
                            readString(queue, "category", "type"),
                            readString(queue, "service", "serviceName"),
                            readString(queue, "location", "address"),
                            active,
                            waiting,
                            serving,
                            currentTokenNumber,
                            currentTokenStatus
                    )
            );
        }

        tvQueueSummary.setText(
                queueCount + " queues • "
                        + activeCount + " open • "
                        + totalWaiting + " waiting"
        );

        if (queueCount == 0) {

            TextView empty = new TextView(this);

            empty.setText(
                    "No queues created yet. Create a queue to get started."
            );

            empty.setTextColor(0xFF77718F);
            empty.setTextSize(14);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(
                    dp(18), dp(35), dp(18), dp(35)
            );

            queueCardsContainer.addView(empty);
        }
    }

    // --------------------------------------------------
    // CREATE QUEUE CARD
    // --------------------------------------------------

    private CardView createQueueCard(
            final String queueId,
            String name,
            String category,
            String service,
            String location,
            boolean active,
            int waiting,
            int serving,
            String currentTokenNumber,
            String currentTokenStatus) {

        CardView card = new CardView(this);

        card.setRadius(dp(18));
        card.setCardElevation(dp(3));
        card.setUseCompatPadding(true);
        card.setCardBackgroundColor(0xFFFFFFFF);

        LinearLayout body = new LinearLayout(this);

        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(
                dp(16), dp(15), dp(16), dp(15)
        );

        // Header
        LinearLayout header = new LinearLayout(this);

        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout titleColumn = new LinearLayout(this);

        titleColumn.setOrientation(LinearLayout.VERTICAL);

        titleColumn.setLayoutParams(
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        TextView title = new TextView(this);

        title.setText(name);
        title.setTextColor(0xFF17136F);
        title.setTextSize(17);
        title.setTypeface(
                null,
                android.graphics.Typeface.BOLD
        );

        titleColumn.addView(title);

        String subtitle = "";

        if (!isEmpty(category)) {
            subtitle = category;
        }

        if (!isEmpty(service)) {
            if (subtitle.isEmpty()) {
                subtitle = service;
            } else {
                subtitle += " • " + service;
            }
        }

        TextView detail = new TextView(this);

        detail.setText(
                subtitle.isEmpty() ? "Queue service" : subtitle
        );

        detail.setTextColor(0xFF77718F);
        detail.setTextSize(12);

        LinearLayout.LayoutParams detailParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        detailParams.topMargin = dp(4);

        titleColumn.addView(detail, detailParams);
        header.addView(titleColumn);

        TextView status = new TextView(this);

        status.setText(active ? "● Open" : "● Paused");
        status.setTextColor(
                active ? 0xFF07966C : 0xFFD98225
        );
        status.setTextSize(11);
        status.setTypeface(
                null,
                android.graphics.Typeface.BOLD
        );

        header.addView(status);
        body.addView(header);

        // Location
        if (!isEmpty(location)) {

            TextView locationView = new TextView(this);

            locationView.setText(location);
            locationView.setTextColor(0xFF77718F);
            locationView.setTextSize(11);

            LinearLayout.LayoutParams locationParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            locationParams.topMargin = dp(7);

            body.addView(locationView, locationParams);
        }

        // Current head token
        TextView currentTokenView = new TextView(this);

        String currentText;

        if (currentTokenNumber == null) {
            currentText = "Current token: No active token";
        } else {
            currentText = "Current token: "
                    + currentTokenNumber
                    + " • "
                    + safeText(currentTokenStatus);
        }

        currentTokenView.setText(currentText);
        currentTokenView.setTextColor(0xFF6138D8);
        currentTokenView.setTextSize(13);
        currentTokenView.setTypeface(
                null,
                android.graphics.Typeface.BOLD
        );

        LinearLayout.LayoutParams currentParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        currentParams.topMargin = dp(12);

        body.addView(currentTokenView, currentParams);

        // Statistics
        LinearLayout stats = new LinearLayout(this);

        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setPadding(0, dp(13), 0, dp(13));

        stats.addView(
                makeStat(waiting + "\nWaiting"),
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        stats.addView(
                makeStat(serving + "\nServing"),
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        body.addView(stats);

        // First action row
        LinearLayout firstActions = new LinearLayout(this);

        firstActions.setOrientation(LinearLayout.HORIZONTAL);
        firstActions.setGravity(Gravity.CENTER_VERTICAL);

        Button serveButton = createActionButton(
                "Serve Next",
                true
        );

        Button toggleButton = createActionButton(
                active ? "Pause Queue" : "Resume Queue",
                false
        );

        serveButton.setEnabled(
                active && waiting > 0 && serving == 0
        );

        addActionButton(firstActions, serveButton, 1f, 0);

        addActionButton(firstActions, toggleButton, 1f, dp(8));

        body.addView(firstActions);

        // Second action row
        LinearLayout secondActions = new LinearLayout(this);

        secondActions.setOrientation(LinearLayout.HORIZONTAL);
        secondActions.setGravity(Gravity.CENTER_VERTICAL);

        Button completeButton = createActionButton(
                "Complete",
                true
        );

        Button skipButton = createActionButton(
                "Skip",
                false
        );

        boolean headIsServing =
                "Serving".equalsIgnoreCase(currentTokenStatus);

        completeButton.setEnabled(headIsServing);
        skipButton.setEnabled(
                headNodeCanBeSkipped(currentTokenStatus)
        );

        LinearLayout.LayoutParams secondRowParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        secondRowParams.topMargin = dp(8);

        addActionButton(secondActions, completeButton, 1f, 0);
        addActionButton(secondActions, skipButton, 1f, dp(8));

        body.addView(secondActions, secondRowParams);

        // Serve Next
        serveButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        performQueueAction(queueId, "SERVE");
                    }
                }
        );

        // Pause / Resume
        toggleButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        toggleQueue(
                                queueId,
                                !active,
                                name
                        );
                    }
                }
        );

        // Complete
        completeButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        performQueueAction(queueId, "COMPLETE");
                    }
                }
        );

        // Skip
        skipButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        confirmSkip(queueId);
                    }
                }
        );

        card.addView(body);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(12);

        card.setLayoutParams(cardParams);

        return card;
    }

    // --------------------------------------------------
    // ACTION BUTTON HELPERS
    // --------------------------------------------------

    private Button createActionButton(
            String text,
            boolean primary) {

        Button button = new Button(this);

        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(12);

        if (primary) {
            button.setTextColor(0xFFFFFFFF);
            button.setBackgroundResource(
                    R.drawable.bg_primary_button
            );
        } else {
            button.setTextColor(0xFF6138D8);
            button.setBackgroundResource(
                    R.drawable.bg_outline_button
            );
        }

        return button;
    }

    private void addActionButton(
            LinearLayout row,
            Button button,
            float weight,
            int leftMargin) {

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        0,
                        dp(46),
                        weight
                );

        params.leftMargin = leftMargin;

        row.addView(button, params);
    }

    private TextView makeStat(String value) {

        TextView view = new TextView(this);

        view.setText(value);
        view.setTextColor(0xFF17136F);
        view.setTextSize(14);
        view.setGravity(Gravity.CENTER);
        view.setTypeface(
                null,
                android.graphics.Typeface.BOLD
        );

        return view;
    }

    // --------------------------------------------------
    // GET CURRENT HEAD NODE
    // --------------------------------------------------

    private DataSnapshot getHeadNode(DataSnapshot queue) {

        String headId = readString(queue, "headTokenId");

        if (isEmpty(headId)) {
            return null;
        }

        DataSnapshot node =
                queue.child("linkedTokens").child(headId);

        return node.exists() ? node : null;
    }

    // --------------------------------------------------
    // COUNT LINKED-LIST STATUSES
    // --------------------------------------------------

    private int countLinkedStatus(
            DataSnapshot queue,
            String requiredStatus) {

        int count = 0;

        DataSnapshot nodes = queue.child("linkedTokens");

        for (DataSnapshot node : nodes.getChildren()) {

            String status = readString(node, "status");

            if ("Waiting".equalsIgnoreCase(requiredStatus)
                    && isWaiting(status)) {
                count++;
            } else if ("Serving".equalsIgnoreCase(requiredStatus)
                    && "Serving".equalsIgnoreCase(status)) {
                count++;
            }
        }

        return count;
    }

    private boolean headNodeCanBeSkipped(String status) {

        return isWaiting(status)
                || "Serving".equalsIgnoreCase(status);
    }

    // --------------------------------------------------
    // SERVE / COMPLETE / SKIP
    // --------------------------------------------------

    private void performQueueAction(
            final String queueId,
            final String action) {

        if (actionsInProgress.contains(queueId)) {
            return;
        }

        actionsInProgress.add(queueId);

        QueueHelper.LinkedTokenListener callback =
                new QueueHelper.LinkedTokenListener() {

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            QueueHelper.LinkedTokenResult result) {

                        actionsInProgress.remove(queueId);

                        if (error != null) {
                            showError(error.getMessage());
                            return;
                        }

                        if (result == null) {
                            showError("No token was updated.");
                            return;
                        }

                        FirebaseUser admin =
                                FirebaseAuth.getInstance().getCurrentUser();

                        String number = result.tokenNumber;

                        if ("SERVE".equals(action)) {

                            if (admin != null) {
                                QueueHelper.logAdminAction(
                                        admin.getUid(),
                                        "Customer is being served",
                                        "Token " + number
                                                + " is now serving."
                                );
                            }

                            Toast.makeText(
                                    QueueManagementActivity.this,
                                    "Now serving token " + number,
                                    Toast.LENGTH_LONG
                            ).show();

                        } else if ("COMPLETE".equals(action)) {

                            if (admin != null) {
                                QueueHelper.logAdminAction(
                                        admin.getUid(),
                                        "Token completed",
                                        "Token " + number
                                                + " was completed."
                                );
                            }

                            Toast.makeText(
                                    QueueManagementActivity.this,
                                    "Token " + number + " completed.",
                                    Toast.LENGTH_SHORT
                            ).show();

                        } else if ("SKIP".equals(action)) {

                            if (admin != null) {
                                QueueHelper.logAdminAction(
                                        admin.getUid(),
                                        "Token skipped",
                                        "Token " + number
                                                + " was skipped."
                                );
                            }

                            Toast.makeText(
                                    QueueManagementActivity.this,
                                    "Token " + number + " skipped.",
                                    Toast.LENGTH_SHORT
                            ).show();
                        }

                        QueueHelper.updateQueueStatistics(queueId);
                    }
                };

        if ("SERVE".equals(action)) {
            QueueHelper.serveNext(queueId, callback);

        } else if ("COMPLETE".equals(action)) {
            QueueHelper.completeHead(queueId, callback);

        } else if ("SKIP".equals(action)) {
            QueueHelper.skipHead(queueId, callback);
        }
    }

    private void confirmSkip(final String queueId) {

        new AlertDialog.Builder(this)
                .setTitle("Skip current token?")
                .setMessage(
                        "The current token will be marked as Skipped "
                                + "and the queue will move to the next token."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Skip",
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(
                                    android.content.DialogInterface dialog,
                                    int which) {

                                performQueueAction(queueId, "SKIP");
                            }
                        }
                )
                .show();
    }

    // --------------------------------------------------
    // PAUSE / RESUME QUEUE
    // --------------------------------------------------

    private void toggleQueue(
            final String queueId,
            final boolean makeActive,
            final String name) {

        Map<String, Object> updates =
                new HashMap<String, Object>();

        updates.put("isActive", makeActive);
        updates.put(
                "status",
                makeActive ? "Open" : "Paused"
        );
        updates.put(
                "updatedAt",
                System.currentTimeMillis()
        );

        queuesRef.child(queueId)
                .updateChildren(updates)
                .addOnSuccessListener(
                        new com.google.android.gms.tasks.OnSuccessListener<Void>() {
                            @Override
                            public void onSuccess(Void unused) {

                                FirebaseUser user =
                                        FirebaseAuth.getInstance()
                                                .getCurrentUser();

                                if (user != null) {
                                    QueueHelper.logAdminAction(
                                            user.getUid(),
                                            makeActive
                                                    ? "Queue resumed"
                                                    : "Queue paused",
                                            name + " queue status changed."
                                    );
                                }

                                Toast.makeText(
                                        QueueManagementActivity.this,
                                        makeActive
                                                ? "Queue resumed."
                                                : "Queue paused.",
                                        Toast.LENGTH_SHORT
                                ).show();
                            }
                        }
                )
                .addOnFailureListener(
                        new com.google.android.gms.tasks.OnFailureListener() {
                            @Override
                            public void onFailure(
                                    @NonNull Exception error) {

                                showError(
                                        "Could not update queue: "
                                                + error.getMessage()
                                );
                            }
                        }
                );
    }

    // --------------------------------------------------
    // CREATE QUEUE
    // --------------------------------------------------

    private void showCreateQueueDialog() {

        LinearLayout form = new LinearLayout(this);

        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(
                dp(20), dp(8), dp(20), 0
        );

        final EditText nameInput =
                createInput("Queue name");

        final EditText categoryInput =
                createInput("Category");

        final EditText serviceInput =
                createInput("Service name");

        final EditText locationInput =
                createInput("Location / address");

        form.addView(nameInput);
        form.addView(categoryInput);
        form.addView(serviceInput);
        form.addView(locationInput);

        new AlertDialog.Builder(this)
                .setTitle("Create New Queue")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Create",
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(
                                    android.content.DialogInterface dialog,
                                    int which) {

                                String name =
                                        nameInput.getText()
                                                .toString().trim();

                                String category =
                                        categoryInput.getText()
                                                .toString().trim();

                                String service =
                                        serviceInput.getText()
                                                .toString().trim();

                                String location =
                                        locationInput.getText()
                                                .toString().trim();

                                if (name.isEmpty()
                                        || service.isEmpty()) {

                                    Toast.makeText(
                                            QueueManagementActivity.this,
                                            "Queue name and service are required.",
                                            Toast.LENGTH_SHORT
                                    ).show();

                                    return;
                                }

                                saveQueue(
                                        name,
                                        category,
                                        service,
                                        location
                                );
                            }
                        }
                )
                .show();
    }

    private EditText createInput(String hint) {

        EditText input = new EditText(this);

        input.setHint(hint);
        input.setSingleLine(true);
        input.setTextSize(14);

        input.setInputType(
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );

        return input;
    }

    private void saveQueue(
            String name,
            String category,
            String service,
            String location) {

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            showError("Please log in again.");
            return;
        }

        final DatabaseReference ref =
                queuesRef.push();

        Map<String, Object> queue =
                new HashMap<String, Object>();

        queue.put("queueId", ref.getKey());
        queue.put("name", name);
        queue.put("queueName", name);
        queue.put("category", category);
        queue.put("service", service);
        queue.put("serviceName", service);
        queue.put("location", location);
        queue.put("address", location);

        queue.put("status", "Open");
        queue.put("isActive", true);

        queue.put("lastTokenNumber", 0);

        // Empty linked list: no head or tail yet.
        queue.put("linkedTokens", new HashMap<String, Object>());

        queue.put("peopleWaiting", 0);
        queue.put("waitingCount", 0);
        queue.put("currentWaiting", 0);
        queue.put("currentlyServing", 0);
        queue.put("completedCount", 0);
        queue.put("servedCount", 0);
        queue.put("skippedCount", 0);
        queue.put("cancelledCount", 0);
        queue.put("estimatedWait", 0);
        queue.put("estimatedWaitTime", 0);

        queue.put("createdAt", System.currentTimeMillis());
        queue.put("updatedAt", System.currentTimeMillis());
        queue.put("createdBy", user.getUid());

        ref.setValue(queue)
                .addOnSuccessListener(
                        new com.google.android.gms.tasks.OnSuccessListener<Void>() {
                            @Override
                            public void onSuccess(Void unused) {

                                QueueHelper.logAdminAction(
                                        user.getUid(),
                                        "Queue created",
                                        name + " queue was created."
                                );

                                Toast.makeText(
                                        QueueManagementActivity.this,
                                        "Queue created.",
                                        Toast.LENGTH_SHORT
                                ).show();
                            }
                        }
                )
                .addOnFailureListener(
                        new com.google.android.gms.tasks.OnFailureListener() {
                            @Override
                            public void onFailure(
                                    @NonNull Exception error) {

                                showError(
                                        "Could not create queue: "
                                                + error.getMessage()
                                );
                            }
                        }
                );
    }

    // --------------------------------------------------
    // DATA HELPERS
    // --------------------------------------------------

    private String getQueueName(DataSnapshot queue) {

        String name = readString(
                queue,
                "name",
                "queueName",
                "shopName",
                "hospitalName"
        );

        return name == null ? "Unnamed queue" : name;
    }

    private String readString(
            DataSnapshot snapshot,
            String... keys) {

        for (String key : keys) {

            Object value = snapshot.child(key).getValue();

            if (value != null) {
                String text = String.valueOf(value);

                if (!text.trim().isEmpty()) {
                    return text.trim();
                }
            }
        }

        return null;
    }

    private boolean isQueueActive(DataSnapshot queue) {

        Boolean active =
                queue.child("isActive").getValue(Boolean.class);

        if (active != null) {
            return active;
        }

        String status =
                readString(queue, "status");

        return status != null
                && (status.equalsIgnoreCase("open")
                || status.equalsIgnoreCase("active"));
    }

    private boolean isWaiting(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private String safeText(String value) {
        return isEmpty(value) ? "Unknown" : value;
    }

    private void showError(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics().density + 0.5f
        );
    }

    // --------------------------------------------------
    // CLEAN UP LISTENER
    // --------------------------------------------------

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (queueListener != null && queuesRef != null) {
            queuesRef.removeEventListener(queueListener);
        }
    }
}