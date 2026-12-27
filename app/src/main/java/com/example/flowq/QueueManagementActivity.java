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
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class QueueManagementActivity extends AppCompatActivity {

    private DatabaseReference rootRef;
    private DatabaseReference queuesRef;
    private DatabaseReference tokensRef;

    private LinearLayout queueCardsContainer;
    private TextView tvQueueSummary;

    private DataSnapshot latestQueues;
    private DataSnapshot latestTokens;

    private ValueEventListener queueListener;
    private ValueEventListener tokenListener;

    private boolean servingInProgress = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_management);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Please log in again.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        rootRef = FirebaseDatabase.getInstance().getReference();
        queuesRef = rootRef.child("Queues");
        tokensRef = rootRef.child("Tokens");

        queueCardsContainer = findViewById(R.id.queueCardsContainer);
        tvQueueSummary = findViewById(R.id.tvQueueSummary);

        findViewById(R.id.btnCreateQueue).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showCreateQueueDialog();
                    }
                }
        );

        loadQueues();
        loadTokens();
    }

    // ---------------------------------------------------------
    // FIREBASE LISTENERS
    // ---------------------------------------------------------

    private void loadQueues() {
        queueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                latestQueues = snapshot;
                renderQueues();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showError("Unable to load queues: " + error.getMessage());
            }
        };

        queuesRef.addValueEventListener(queueListener);
    }

    private void loadTokens() {
        tokenListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                latestTokens = snapshot;
                renderQueues();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showError("Unable to load tokens: " + error.getMessage());
            }
        };

        tokensRef.addValueEventListener(tokenListener);
    }

    // ---------------------------------------------------------
    // RENDER QUEUES
    // ---------------------------------------------------------

    private void renderQueues() {
        if (queueCardsContainer == null || latestQueues == null) {
            return;
        }

        queueCardsContainer.removeAllViews();

        int queueCount = 0;
        int activeCount = 0;
        int totalWaiting = 0;

        for (DataSnapshot queue : latestQueues.getChildren()) {
            String queueId = queue.getKey();

            if (queueId == null) {
                continue;
            }

            queueCount++;

            int waiting = countTokens(queueId, "Waiting");
            int serving = countTokens(queueId, "Serving");

            boolean active = isQueueActive(queue);

            if (active) {
                activeCount++;
            }

            totalWaiting += waiting;

            CardView queueCard = createQueueCard(
                    queueId,
                    getQueueName(queue),
                    readString(queue, "category", "type"),
                    readString(queue, "service", "serviceName"),
                    readString(queue, "location", "address"),
                    active,
                    waiting,
                    serving
            );

            queueCardsContainer.addView(queueCard);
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
            empty.setPadding(dp(18), dp(35), dp(18), dp(35));

            queueCardsContainer.addView(empty);
        }
    }

    // ---------------------------------------------------------
    // QUEUE CARD
    // ---------------------------------------------------------

    private CardView createQueueCard(
            final String queueId,
            String name,
            String category,
            String service,
            String location,
            boolean active,
            int waiting,
            int serving) {

        CardView card = new CardView(this);
        card.setRadius(dp(18));
        card.setCardElevation(dp(3));
        card.setUseCompatPadding(true);
        card.setCardBackgroundColor(0xFFFFFFFF);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(15), dp(16), dp(15));

        // Queue title and status.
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
        title.setTypeface(null, android.graphics.Typeface.BOLD);

        titleColumn.addView(title);

        String subtitle = "";

        if (category != null && !category.trim().isEmpty()) {
            subtitle = category;
        }

        if (service != null && !service.trim().isEmpty()) {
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
        status.setTextColor(active ? 0xFF07966C : 0xFFD98225);
        status.setTextSize(11);
        status.setTypeface(null, android.graphics.Typeface.BOLD);

        header.addView(status);
        body.addView(header);

        // Queue location.
        if (location != null && !location.trim().isEmpty()) {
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

        // Waiting and serving statistics.
        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setPadding(0, dp(13), 0, dp(13));

        TextView waitingView = makeStat(waiting + "\nWaiting");
        TextView servingView = makeStat(serving + "\nServing");

        stats.addView(
                waitingView,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        stats.addView(
                servingView,
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                )
        );

        body.addView(stats);

        // Customer token list.
        addCustomerTokenList(body, queueId);

        // Queue actions.
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        Button serveButton = new Button(this);
        serveButton.setText("Serve Next");
        serveButton.setAllCaps(false);
        serveButton.setTextColor(0xFFFFFFFF);
        serveButton.setBackgroundResource(R.drawable.bg_primary_button);
        serveButton.setEnabled(active && waiting > 0);

        actions.addView(
                serveButton,
                new LinearLayout.LayoutParams(
                        0,
                        dp(46),
                        1
                )
        );

        Button toggleButton = new Button(this);
        toggleButton.setText(active ? "Pause Queue" : "Resume Queue");
        toggleButton.setAllCaps(false);
        toggleButton.setTextColor(0xFF6138D8);
        toggleButton.setBackgroundResource(R.drawable.bg_outline_button);

        LinearLayout.LayoutParams toggleParams =
                new LinearLayout.LayoutParams(
                        0,
                        dp(46),
                        1
                );

        toggleParams.leftMargin = dp(8);
        actions.addView(toggleButton, toggleParams);

        body.addView(actions);

        serveButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                serveNextCustomer(queueId);
            }
        });

        toggleButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                toggleQueue(queueId, !active, name);
            }
        });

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

    // ---------------------------------------------------------
    // CUSTOMER TOKEN LIST INSIDE EACH QUEUE CARD
    // ---------------------------------------------------------

    private void addCustomerTokenList(
            LinearLayout parent,
            String queueId) {

        TextView heading = new TextView(this);
        heading.setText("Customer Tokens");
        heading.setTextColor(0xFF17136F);
        heading.setTextSize(14);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);

        LinearLayout.LayoutParams headingParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        headingParams.topMargin = dp(4);
        parent.addView(heading, headingParams);

        LinearLayout tokenList = new LinearLayout(this);
        tokenList.setOrientation(LinearLayout.VERTICAL);
        tokenList.setPadding(dp(10), dp(8), dp(10), dp(8));
        tokenList.setBackgroundColor(0xFFF5F2FF);

        int visibleCount = 0;

        if (latestTokens != null) {
            for (DataSnapshot token : latestTokens.getChildren()) {
                String tokenQueueId =
                        readString(token, "queueId");

                if (!queueId.equals(tokenQueueId)) {
                    continue;
                }

                String tokenStatus = readString(token, "status");

                if (!isActiveTokenStatus(tokenStatus)) {
                    continue;
                }

                String tokenNumber = readString(token, "tokenNumber");
                String customerName = readString(
                        token,
                        "customerName",
                        "name"
                );

                if (customerName == null || customerName.trim().isEmpty()) {
                    customerName = "Customer";
                }

                if (tokenNumber == null || tokenNumber.trim().isEmpty()) {
                    tokenNumber = "Token";
                }

                TextView tokenRow = new TextView(this);
                tokenRow.setText(
                        tokenNumber + "  •  " + customerName
                                + "  •  " + tokenStatus
                );
                tokenRow.setTextColor(0xFF393052);
                tokenRow.setTextSize(12);
                tokenRow.setPadding(0, dp(5), 0, dp(5));

                tokenList.addView(tokenRow);
                visibleCount++;
            }
        }

        if (visibleCount == 0) {
            TextView empty = new TextView(this);
            empty.setText("No active customer tokens yet.");
            empty.setTextColor(0xFF77718F);
            empty.setTextSize(12);
            empty.setPadding(0, dp(5), 0, dp(5));

            tokenList.addView(empty);
        }

        parent.addView(tokenList);
    }

    private boolean isActiveTokenStatus(String status) {
        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next")
                || status.equalsIgnoreCase("Serving"));
    }

    private TextView makeStat(String value) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextColor(0xFF17136F);
        view.setTextSize(14);
        view.setGravity(Gravity.CENTER);
        view.setTypeface(null, android.graphics.Typeface.BOLD);
        return view;
    }

    // ---------------------------------------------------------
    // TOKEN COUNTS
    // ---------------------------------------------------------

    private int countTokens(String queueId, String requiredStatus) {
        int count = 0;

        if (latestTokens == null || queueId == null) {
            return count;
        }

        for (DataSnapshot token : latestTokens.getChildren()) {
            String tokenQueueId = readString(token, "queueId");
            String status = readString(token, "status");

            if (!queueId.equals(tokenQueueId) || status == null) {
                continue;
            }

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

    // ---------------------------------------------------------
    // PAUSE / RESUME QUEUE
    // ---------------------------------------------------------

    private void toggleQueue(
            final String queueId,
            final boolean makeActive,
            final String name) {

        Map<String, Object> updates = new HashMap<String, Object>();

        updates.put("isActive", makeActive);
        updates.put("status", makeActive ? "Open" : "Paused");
        updates.put("updatedAt", System.currentTimeMillis());

        queuesRef.child(queueId).updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    FirebaseUser user =
                            FirebaseAuth.getInstance().getCurrentUser();

                    if (user != null) {
                        QueueHelper.logAdminAction(
                                user.getUid(),
                                makeActive ? "Queue resumed" : "Queue paused",
                                name + " queue status changed."
                        );
                    }

                    Toast.makeText(
                            QueueManagementActivity.this,
                            makeActive ? "Queue resumed." : "Queue paused.",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .addOnFailureListener(error ->
                        showError("Could not update queue: "
                                + error.getMessage()));
    }

    // ---------------------------------------------------------
    // SERVE NEXT CUSTOMER
    // ---------------------------------------------------------

    private void serveNextCustomer(final String queueId) {
        if (servingInProgress) {
            return;
        }

        if (latestTokens == null) {
            showError("Token data is still loading.");
            return;
        }

        if (latestQueues == null
                || !isQueueActive(latestQueues.child(queueId))) {
            showError("This queue is paused.");
            return;
        }

        DataSnapshot selected = null;
        long oldestTime = Long.MAX_VALUE;

        // Find the oldest waiting token.
        for (DataSnapshot token : latestTokens.getChildren()) {
            String tokenQueueId = readString(token, "queueId");
            String status = readString(token, "status");

            if (!queueId.equals(tokenQueueId) || !isWaiting(status)) {
                continue;
            }

            long createdAt = getLong(token.child("createdAt"));

            if (createdAt < oldestTime) {
                oldestTime = createdAt;
                selected = token;
            }
        }

        if (selected == null) {
            Toast.makeText(
                    this,
                    "No waiting customer in this queue.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        final String tokenId = selected.getKey();

        if (tokenId == null) {
            showError("Invalid token ID.");
            return;
        }

        servingInProgress = true;

        // Transaction prevents two admin devices from serving
        // the same waiting token at the same time.
        tokensRef.child(tokenId).runTransaction(
                new Transaction.Handler() {

                    @NonNull
                    @Override
                    public Transaction.Result doTransaction(
                            @NonNull MutableData currentData) {

                        String currentQueueId =
                                currentData.child("queueId")
                                        .getValue(String.class);

                        String currentStatus =
                                currentData.child("status")
                                        .getValue(String.class);

                        if (!queueId.equals(currentQueueId)
                                || !isWaiting(currentStatus)) {
                            return Transaction.abort();
                        }

                        currentData.child("status").setValue("Serving");
                        currentData.child("servedAt")
                                .setValue(System.currentTimeMillis());

                        return Transaction.success(currentData);
                    }

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            boolean committed,
                            DataSnapshot snapshot) {

                        if (error != null) {
                            servingInProgress = false;
                            showError("Unable to serve token: "
                                    + error.getMessage());
                            return;
                        }

                        if (!committed || snapshot == null) {
                            servingInProgress = false;
                            showError(
                                    "This token has already been updated. Refreshing queue."
                            );
                            return;
                        }

                        String uid = readString(snapshot, "userId");

                        Object numberValue =
                                snapshot.child("tokenNumber").getValue();

                        final String tokenNumber =
                                numberValue == null
                                        ? tokenId
                                        : String.valueOf(numberValue);

                        if (uid == null || uid.trim().isEmpty()) {
                            servingInProgress = false;
                            showError("Token has no customer user ID.");
                            return;
                        }

                        // Sync the customer's UserTokens record and
                        // create the status notification.
                        QueueHelper.syncServingToken(
                                uid,
                                tokenId,
                                tokenNumber,
                                new DatabaseReference.CompletionListener() {
                                    @Override
                                    public void onComplete(
                                            DatabaseError syncError,
                                            DatabaseReference ref) {

                                        servingInProgress = false;

                                        FirebaseUser admin =
                                                FirebaseAuth.getInstance()
                                                        .getCurrentUser();

                                        if (admin != null) {
                                            QueueHelper.logAdminAction(
                                                    admin.getUid(),
                                                    "Customer is being served",
                                                    "Token " + tokenNumber
                                                            + " is now serving."
                                            );
                                        }

                                        QueueHelper.updateQueueStatistics(queueId);

                                        if (syncError != null) {
                                            showError(
                                                    "Token was set to Serving, "
                                                            + "but customer sync failed: "
                                                            + syncError.getMessage()
                                            );
                                            return;
                                        }

                                        Toast.makeText(
                                                QueueManagementActivity.this,
                                                "Now serving token " + tokenNumber,
                                                Toast.LENGTH_LONG
                                        ).show();
                                    }
                                }
                        );
                    }
                },
                false
        );
    }

    // ---------------------------------------------------------
    // CREATE QUEUE
    // ---------------------------------------------------------

    private void showCreateQueueDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText nameInput = createInput("Queue name");
        final EditText categoryInput = createInput("Category");
        final EditText serviceInput = createInput("Service name");
        final EditText locationInput = createInput("Location / address");

        form.addView(nameInput);
        form.addView(categoryInput);
        form.addView(serviceInput);
        form.addView(locationInput);

        new AlertDialog.Builder(this)
                .setTitle("Create New Queue")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create", (dialog, which) -> {
                    String name =
                            nameInput.getText().toString().trim();

                    String category =
                            categoryInput.getText().toString().trim();

                    String service =
                            serviceInput.getText().toString().trim();

                    String location =
                            locationInput.getText().toString().trim();

                    if (name.isEmpty() || service.isEmpty()) {
                        Toast.makeText(
                                QueueManagementActivity.this,
                                "Queue name and service are required.",
                                Toast.LENGTH_SHORT
                        ).show();
                        return;
                    }

                    saveQueue(name, category, service, location);
                })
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

        final DatabaseReference ref = queuesRef.push();

        Map<String, Object> queue = new HashMap<String, Object>();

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
        queue.put("peopleWaiting", 0);
        queue.put("waitingCount", 0);
        queue.put("currentWaiting", 0);
        queue.put("currentlyServing", 0);
        queue.put("estimatedWait", 0);
        queue.put("estimatedWaitTime", 0);

        queue.put("createdAt", System.currentTimeMillis());
        queue.put("updatedAt", System.currentTimeMillis());
        queue.put("createdBy", user.getUid());

        ref.setValue(queue)
                .addOnSuccessListener(unused -> {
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
                })
                .addOnFailureListener(error ->
                        showError("Could not create queue: "
                                + error.getMessage()));
    }

    // ---------------------------------------------------------
    // FIREBASE DATA HELPERS
    // ---------------------------------------------------------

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
                String result = String.valueOf(value);

                if (!result.trim().isEmpty()) {
                    return result.trim();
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
                queue.child("status").getValue(String.class);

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

    private long getLong(DataSnapshot snapshot) {
        Object value = snapshot.getValue();

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        return 0L;
    }

    private void showError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return (int) (
                value * getResources().getDisplayMetrics().density + 0.5f
        );
    }

    // ---------------------------------------------------------
    // REMOVE FIREBASE LISTENERS
    // ---------------------------------------------------------

    @Override
    protected void onDestroy() {
        if (queueListener != null && queuesRef != null) {
            queuesRef.removeEventListener(queueListener);
        }

        if (tokenListener != null && tokensRef != null) {
            tokensRef.removeEventListener(tokenListener);
        }

        super.onDestroy();
    }
}