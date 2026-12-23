package com.example.flowq;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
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

    private boolean servingInProgress;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_management);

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
                });

        loadQueues();
        loadTokens();
    }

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

    private void renderQueues() {
        if (queueCardsContainer == null || latestQueues == null) return;

        queueCardsContainer.removeAllViews();

        int queueCount = 0;
        int totalWaiting = 0;
        int activeCount = 0;

        for (DataSnapshot queue : latestQueues.getChildren()) {
            queueCount++;
            String queueId = queue.getKey();
            int waiting = countTokens(queueId, "waiting");
            int serving = countTokens(queueId, "serving");
            totalWaiting += waiting;

            boolean active = isQueueActive(queue);
            if (active) activeCount++;

            queueCardsContainer.addView(createQueueCard(
                    queueId, getQueueName(queue), readString(queue, "category", "type"),
                    readString(queue, "service", "serviceName"),
                    readString(queue, "location", "address"),
                    active, waiting, serving));
        }

        tvQueueSummary.setText(queueCount + " queues • " + activeCount
                + " open • " + totalWaiting + " waiting");

        if (queueCount == 0) {
            TextView empty = new TextView(this);
            empty.setText("No queues created yet. Create a queue to get started.");
            empty.setTextColor(0xFF77718F);
            empty.setTextSize(14);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(18), dp(35), dp(18), dp(35));
            queueCardsContainer.addView(empty);
        }
    }

    private CardView createQueueCard(final String queueId, String name,
                                     String category, String service,
                                     String location, boolean active,
                                     int waiting, int serving) {
        CardView card = new CardView(this);
        card.setRadius(dp(18));
        card.setCardElevation(dp(3));
        card.setUseCompatPadding(true);
        card.setCardBackgroundColor(0xFFFFFFFF);

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(16), dp(15), dp(16), dp(15));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        titleColumn.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView title = new TextView(this);
        title.setText(name);
        title.setTextColor(0xFF17136F);
        title.setTextSize(17);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        titleColumn.addView(title);

        String subtitle = "";
        if (category != null && !category.trim().isEmpty()) subtitle = category;
        if (service != null && !service.trim().isEmpty()) {
            subtitle += subtitle.isEmpty() ? service : " • " + service;
        }
        TextView detail = new TextView(this);
        detail.setText(subtitle.isEmpty() ? "Queue service" : subtitle);
        detail.setTextColor(0xFF77718F);
        detail.setTextSize(12);
        LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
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

        if (location != null && !location.trim().isEmpty()) {
            TextView locationView = new TextView(this);
            locationView.setText(location);
            locationView.setTextColor(0xFF77718F);
            locationView.setTextSize(11);
            LinearLayout.LayoutParams locationParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            locationParams.topMargin = dp(7);
            body.addView(locationView, locationParams);
        }

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        stats.setPadding(0, dp(13), 0, dp(13));

        TextView waitingView = makeStat(waiting + "\nWaiting");
        TextView servingView = makeStat(serving + "\nServing");
        stats.addView(waitingView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(servingView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        body.addView(stats);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.CENTER_VERTICAL);

        Button serveButton = new Button(this);
        serveButton.setText("Serve Next");
        serveButton.setAllCaps(false);
        serveButton.setTextColor(0xFFFFFFFF);
        serveButton.setBackgroundResource(R.drawable.bg_primary_button);
        serveButton.setEnabled(active && waiting > 0);
        actions.addView(serveButton, new LinearLayout.LayoutParams(
                0, dp(46), 1));

        Button toggleButton = new Button(this);
        toggleButton.setText(active ? "Pause Queue" : "Resume Queue");
        toggleButton.setAllCaps(false);
        toggleButton.setTextColor(0xFF6138D8);
        toggleButton.setBackgroundResource(R.drawable.bg_outline_button);
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(
                0, dp(46), 1);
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
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        cardParams.bottomMargin = dp(12);
        card.setLayoutParams(cardParams);
        return card;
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

    private int countTokens(String queueId, String type) {
        int count = 0;
        if (latestTokens == null || queueId == null) return count;

        for (DataSnapshot token : latestTokens.getChildren()) {
            String tokenQueueId = token.child("queueId").getValue(String.class);
            String status = token.child("status").getValue(String.class);
            if (!queueId.equals(tokenQueueId) || status == null) continue;

            if ("waiting".equals(type) && isWaiting(status)) count++;
            if ("serving".equals(type) && status.equalsIgnoreCase("Serving")) count++;
        }
        return count;
    }

    private void toggleQueue(String queueId, boolean makeActive, String name) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("isActive", makeActive);
        updates.put("status", makeActive ? "Open" : "Paused");
        updates.put("updatedAt", System.currentTimeMillis());

        queuesRef.child(queueId).updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    if (user != null) {
                        QueueHelper.logAdminAction(user.getUid(),
                                makeActive ? "Queue resumed" : "Queue paused",
                                name + " queue status changed.");
                    }
                    Toast.makeText(this, makeActive ? "Queue resumed." : "Queue paused.",
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error ->
                        showError("Could not update queue: " + error.getMessage()));
    }

    private void serveNextCustomer(final String queueId) {
        if (servingInProgress) return;
        if (latestTokens == null) {
            showError("Token data is still loading.");
            return;
        }

        DataSnapshot selected = null;
        long oldestTime = Long.MAX_VALUE;

        for (DataSnapshot token : latestTokens.getChildren()) {
            String tokenQueueId = token.child("queueId").getValue(String.class);
            String status = token.child("status").getValue(String.class);
            if (!queueId.equals(tokenQueueId) || !isWaiting(status)) continue;

            Long createdAt = token.child("createdAt").getValue(Long.class);
            if (createdAt == null) createdAt = 0L;

            if (createdAt < oldestTime) {
                oldestTime = createdAt;
                selected = token;
            }
        }

        if (selected == null) {
            Toast.makeText(this, "No waiting customer in this queue.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        final String tokenId = selected.getKey();
        final String uid = selected.child("userId").getValue(String.class);
        final String tokenNumber = selected.child("tokenNumber").getValue(String.class);

        if (tokenId == null) return;

        servingInProgress = true;
        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Serving");
        updates.put("servedAt", System.currentTimeMillis());

        tokensRef.child(tokenId).updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    if (uid != null && !uid.trim().isEmpty()
                            && !"walk-in".equals(uid)) {
                        rootRef.child("UserTokens").child(uid).child(tokenId)
                                .child("status").setValue("Serving");
                        QueueHelper.sendNotification(uid, "It's your turn!",
                                "Please proceed to the service counter. Token "
                                        + tokenNumber, "Queue");
                    }

                    FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
                    if (user != null) {
                        QueueHelper.logAdminAction(user.getUid(),
                                "Customer is being served",
                                "Token " + tokenNumber + " is now serving.");
                    }
                    QueueHelper.updateQueueStatistics(queueId);
                    servingInProgress = false;
                    Toast.makeText(this, "Now serving " + tokenNumber,
                            Toast.LENGTH_LONG).show();
                })
                .addOnFailureListener(error -> {
                    servingInProgress = false;
                    showError("Unable to serve token: " + error.getMessage());
                });
    }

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
                    String name = nameInput.getText().toString().trim();
                    String category = categoryInput.getText().toString().trim();
                    String service = serviceInput.getText().toString().trim();
                    String location = locationInput.getText().toString().trim();

                    if (name.isEmpty() || service.isEmpty()) {
                        Toast.makeText(this, "Queue name and service are required.",
                                Toast.LENGTH_SHORT).show();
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
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        return input;
    }

    private void saveQueue(String name, String category,
                           String service, String location) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            showError("Please log in again.");
            return;
        }

        DatabaseReference ref = queuesRef.push();
        Map<String, Object> queue = new HashMap<>();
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
        queue.put("currentlyServing", 0);
        queue.put("estimatedWait", 0);
        queue.put("createdAt", System.currentTimeMillis());
        queue.put("createdBy", user.getUid());

        ref.setValue(queue)
                .addOnSuccessListener(unused -> {
                    QueueHelper.logAdminAction(user.getUid(), "Queue created",
                            name + " queue was created.");
                    Toast.makeText(this, "Queue created.",
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error ->
                        showError("Could not create queue: " + error.getMessage()));
    }

    private String getQueueName(DataSnapshot queue) {
        String name = readString(queue, "name", "queueName", "shopName", "hospitalName");
        return name == null ? "Unnamed queue" : name;
    }

    private String readString(DataSnapshot snapshot, String... keys) {
        for (String key : keys) {
            String value = snapshot.child(key).getValue(String.class);
            if (value != null && !value.trim().isEmpty()) return value.trim();
        }
        return null;
    }

    private boolean isQueueActive(DataSnapshot queue) {
        Boolean active = queue.child("isActive").getValue(Boolean.class);
        if (active != null) return active;
        String status = queue.child("status").getValue(String.class);
        return status != null && (status.equalsIgnoreCase("open")
                || status.equalsIgnoreCase("active"));
    }

    private boolean isWaiting(String status) {
        return status != null && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private void showError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (queueListener != null) queuesRef.removeEventListener(queueListener);
        if (tokenListener != null) tokensRef.removeEventListener(tokenListener);
    }
}
