package com.example.flowq;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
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

    private TextView tvCounterOneWaiting;
    private TextView tvCounterTwoWaiting;
    private TextView tvCounterThreeWaiting;

    private TextView tvCounterOneStatus;
    private TextView tvCounterTwoStatus;
    private TextView tvCounterThreeStatus;

    private Button btnCounterOnePause;
    private Button btnCounterTwoPause;
    private Button btnCounterThreePause;

    private Button btnServe;
    private Button btnAddCustomer;
    private Button btnAddCustomerBottom;

    private final Map<Integer, String> queueIds = new HashMap<>();
    private final Map<Integer, Boolean> queuePaused = new HashMap<>();
    private final Map<Integer, Integer> waitingCounts = new HashMap<>();

    private ValueEventListener queueListener;
    private ValueEventListener tokenListener;

    private DataSnapshot latestQueues;
    private DataSnapshot latestTokens;

    private boolean servingInProgress = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_management);

        rootRef = FirebaseDatabase.getInstance().getReference();
        queuesRef = rootRef.child("Queues");
        tokensRef = rootRef.child("Tokens");

        initializeViews();
        setupListeners();

        loadQueues();
        loadTokens();
    }

    private void initializeViews() {

        tvCounterOneWaiting = findViewById(R.id.tvCounterOneWaiting);
        tvCounterTwoWaiting = findViewById(R.id.tvCounterTwoWaiting);
        tvCounterThreeWaiting = findViewById(R.id.tvCounterThreeWaiting);

        tvCounterOneStatus = findViewById(R.id.tvCounterOneStatus);
        tvCounterTwoStatus = findViewById(R.id.tvCounterTwoStatus);
        tvCounterThreeStatus = findViewById(R.id.tvCounterThreeStatus);

        btnCounterOnePause = findViewById(R.id.btnCounterOnePause);
        btnCounterTwoPause = findViewById(R.id.btnCounterTwoPause);
        btnCounterThreePause = findViewById(R.id.btnCounterThreePause);

        btnServe = findViewById(R.id.btnServe);
        btnAddCustomer = findViewById(R.id.btnAddCustomer);
        btnAddCustomerBottom = findViewById(R.id.btnAddCustomerBottom);
    }

    private void setupListeners() {

        btnCounterOnePause.setOnClickListener(v -> toggleQueue(1));
        btnCounterTwoPause.setOnClickListener(v -> toggleQueue(2));
        btnCounterThreePause.setOnClickListener(v -> toggleQueue(3));

        btnServe.setOnClickListener(v -> serveNextCustomer());

        btnAddCustomer.setOnClickListener(v -> showAddCustomerDialog());
        btnAddCustomerBottom.setOnClickListener(v -> showAddCustomerDialog());
    }

    private void loadQueues() {

        queueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                latestQueues = snapshot;

                queueIds.clear();
                queuePaused.clear();

                for (DataSnapshot queue : snapshot.getChildren()) {

                    String name = getQueueName(queue);
                    if (name == null) continue;

                    int counter = getCounterForName(name);

                    if (counter != 0 && !queueIds.containsKey(counter)) {
                        queueIds.put(counter, queue.getKey());

                        Boolean active = queue.child("isActive")
                                .getValue(Boolean.class);

                        String status = queue.child("status")
                                .getValue(String.class);

                        boolean paused = active != null
                                ? !active
                                : status != null
                                && (status.equalsIgnoreCase("paused")
                                || status.equalsIgnoreCase("closed")
                                || status.equalsIgnoreCase("inactive"));

                        queuePaused.put(counter, paused);
                    }
                }

                updateAllCounterStatuses();
                updateWaitingCounts();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showError("Queue loading failed: " + error.getMessage());
            }
        };

        queuesRef.addValueEventListener(queueListener);
    }

    private String getQueueName(DataSnapshot queue) {

        String name = queue.child("name").getValue(String.class);

        if (name == null) {
            name = queue.child("queueName").getValue(String.class);
        }

        if (name == null) {
            name = queue.child("service").getValue(String.class);
        }

        if (name == null) {
            name = queue.child("serviceName").getValue(String.class);
        }

        return name;
    }

    private int getCounterForName(String name) {

        String value = name.toLowerCase();

        if (value.contains("general")) return 1;

        if (value.contains("document")
                || value.contains("verification")) return 2;

        if (value.contains("support")) return 3;

        return 0;
    }

    private void loadTokens() {

        tokenListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                latestTokens = snapshot;
                updateWaitingCounts();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showError("Token loading failed: " + error.getMessage());
            }
        };

        tokensRef.addValueEventListener(tokenListener);
    }

    private void updateWaitingCounts() {

        int general = 0;
        int verification = 0;
        int support = 0;

        if (latestTokens != null) {

            for (DataSnapshot token : latestTokens.getChildren()) {

                String status = token.child("status")
                        .getValue(String.class);

                if (!isWaiting(status)) continue;

                String queueId = token.child("queueId")
                        .getValue(String.class);

                String serviceName = token.child("serviceName")
                        .getValue(String.class);

                int counter = 0;

                for (Map.Entry<Integer, String> entry : queueIds.entrySet()) {
                    if (entry.getValue().equals(queueId)) {
                        counter = entry.getKey();
                        break;
                    }
                }

                if (counter == 0 && serviceName != null) {
                    counter = getCounterForName(serviceName);
                }

                if (counter == 1) general++;
                else if (counter == 2) verification++;
                else if (counter == 3) support++;
            }
        }

        waitingCounts.put(1, general);
        waitingCounts.put(2, verification);
        waitingCounts.put(3, support);

        tvCounterOneWaiting.setText(String.valueOf(general));
        tvCounterTwoWaiting.setText(String.valueOf(verification));
        tvCounterThreeWaiting.setText(String.valueOf(support));
    }

    private boolean isWaiting(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private void toggleQueue(int counter) {

        String queueId = queueIds.get(counter);

        if (queueId == null) {
            Toast.makeText(this, "No queue assigned to this counter.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        boolean paused = Boolean.TRUE.equals(queuePaused.get(counter));
        boolean newPaused = !paused;

        Map<String, Object> updates = new HashMap<>();
        updates.put("isActive", !newPaused);
        updates.put("status", newPaused ? "Paused" : "Active");
        updates.put("updatedAt", System.currentTimeMillis());

        queuesRef.child(queueId).updateChildren(updates)
                .addOnSuccessListener(unused -> {

                    queuePaused.put(counter, newPaused);
                    updateCounterStatus(counter);

                    String message = newPaused
                            ? "Queue paused."
                            : "Queue resumed.";

                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();

                    logAction(
                            newPaused ? "Queue paused" : "Queue resumed",
                            "Counter " + counter + " was updated."
                    );
                })
                .addOnFailureListener(error ->
                        showError(error.getMessage()));
    }

    private void updateAllCounterStatuses() {
        updateCounterStatus(1);
        updateCounterStatus(2);
        updateCounterStatus(3);
    }

    private void updateCounterStatus(int counter) {

        TextView statusView;
        Button actionButton;

        if (counter == 1) {
            statusView = tvCounterOneStatus;
            actionButton = btnCounterOnePause;
        } else if (counter == 2) {
            statusView = tvCounterTwoStatus;
            actionButton = btnCounterTwoPause;
        } else {
            statusView = tvCounterThreeStatus;
            actionButton = btnCounterThreePause;
        }

        if (!queueIds.containsKey(counter)) {
            statusView.setText("● No Queue");
            actionButton.setText("Unavailable");
            actionButton.setEnabled(false);
            return;
        }

        actionButton.setEnabled(true);

        boolean paused = Boolean.TRUE.equals(queuePaused.get(counter));

        if (paused) {
            statusView.setText("● Paused");
            statusView.setTextColor(0xFFD98225);
            statusView.setBackgroundResource(R.drawable.bg_stat_pink);
            actionButton.setText("Resume");
        } else {
            statusView.setText("● Active");
            statusView.setTextColor(0xFF0AA77A);
            statusView.setBackgroundResource(R.drawable.bg_stat_green);
            actionButton.setText("Pause");
        }
    }

    private void serveNextCustomer() {

        if (latestTokens == null || latestQueues == null) {
            Toast.makeText(this, "Queue data is loading.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (servingInProgress) return;

        DataSnapshot selected = null;
        long oldestTime = Long.MAX_VALUE;

        for (DataSnapshot token : latestTokens.getChildren()) {

            String status = token.child("status")
                    .getValue(String.class);

            if (!isWaiting(status)) continue;

            String queueId = token.child("queueId")
                    .getValue(String.class);

            if (queueId == null) continue;

            DataSnapshot queue = latestQueues.child(queueId);

            if (!queue.exists()) continue;

            Boolean active = queue.child("isActive")
                    .getValue(Boolean.class);

            if (active != null && !active) continue;

            String queueStatus = queue.child("status")
                    .getValue(String.class);

            if (queueStatus != null
                    && (queueStatus.equalsIgnoreCase("paused")
                    || queueStatus.equalsIgnoreCase("closed"))) {
                continue;
            }

            Long createdAt = token.child("createdAt")
                    .getValue(Long.class);

            if (createdAt == null) createdAt = 0L;

            if (createdAt < oldestTime) {
                oldestTime = createdAt;
                selected = token;
            }
        }

        if (selected == null) {
            Toast.makeText(this, "No waiting customers in active queues.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        final String tokenId = selected.getKey();
        final String queueId = selected.child("queueId")
                .getValue(String.class);
        final String uid = selected.child("userId")
                .getValue(String.class);
        final String tokenNumber = selected.child("tokenNumber")
                .getValue(String.class);

        if (tokenId == null || queueId == null) return;

        servingInProgress = true;

        Map<String, Object> updates = new HashMap<>();
        updates.put("status", "Serving");
        updates.put("servedAt", System.currentTimeMillis());

        tokensRef.child(tokenId).updateChildren(updates)
                .addOnSuccessListener(unused -> {

                    if (uid != null && !"walk-in".equals(uid)) {
                        rootRef.child("UserTokens")
                                .child(uid)
                                .child(tokenId)
                                .child("status")
                                .setValue("Serving");
                    }

                    QueueHelper.updateQueueStatistics(queueId);

                    QueueHelper.sendNotification(
                            uid,
                            "It's your turn!",
                            "Please proceed to the service counter. Token "
                                    + tokenNumber,
                            "Queue"
                    );

                    logAction("Serving customer",
                            "Now serving token " + tokenNumber);

                    Toast.makeText(this,
                            "Now serving " + tokenNumber,
                            Toast.LENGTH_LONG).show();

                    servingInProgress = false;
                })
                .addOnFailureListener(error -> {
                    servingInProgress = false;
                    showError("Unable to serve token: " + error.getMessage());
                });
    }

    private void showAddCustomerDialog() {

        if (latestQueues == null || latestQueues.getChildrenCount() == 0) {
            Toast.makeText(this, "No queues available.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        final EditText input = new EditText(this);
        input.setHint("Customer name");
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);

        new AlertDialog.Builder(this)
                .setTitle("Add Walk-in Customer")
                .setMessage("Enter the customer's name.")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create Token", (dialog, which) -> {

                    String name = input.getText().toString().trim();

                    if (name.isEmpty()) {
                        Toast.makeText(this, "Enter customer name.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    createWalkInToken(name);
                })
                .show();
    }

    private void createWalkInToken(final String customerName) {

        final String queueId = getFirstActiveQueueId();

        if (queueId == null) {
            Toast.makeText(this, "No active queue available.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        final DatabaseReference numberRef = queuesRef
                .child(queueId)
                .child("lastTokenNumber");

        numberRef.runTransaction(new Transaction.Handler() {

            @NonNull
            @Override
            public Transaction.Result doTransaction(
                    @NonNull MutableData currentData) {

                Long number = currentData.getValue(Long.class);

                if (number == null) number = 0L;

                currentData.setValue(number + 1L);
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error,
                                   boolean committed,
                                   DataSnapshot snapshot) {

                if (error != null || !committed) {
                    showError("Unable to generate token number.");
                    return;
                }

                Long number = snapshot.getValue(Long.class);

                if (number == null) return;

                saveWalkInToken(queueId, customerName, number);
            }
        });
    }

    private String getFirstActiveQueueId() {

        for (DataSnapshot queue : latestQueues.getChildren()) {

            Boolean active = queue.child("isActive")
                    .getValue(Boolean.class);

            String status = queue.child("status")
                    .getValue(String.class);

            boolean isActive = active != null
                    ? active
                    : status != null
                    && (status.equalsIgnoreCase("active")
                    || status.equalsIgnoreCase("open"));

            if (isActive) return queue.getKey();
        }

        return null;
    }

    private void saveWalkInToken(String queueId,
                                 String customerName,
                                 long number) {

        String tokenId = tokensRef.push().getKey();
        if (tokenId == null) return;

        DataSnapshot queue = latestQueues.child(queueId);

        String queueName = getQueueName(queue);
        String service = queue.child("service")
                .getValue(String.class);

        if (service == null) service = queueName;

        long now = System.currentTimeMillis();
        String tokenNumber = "A" + number;

        Map<String, Object> token = new HashMap<>();
        token.put("tokenId", tokenId);
        token.put("queueId", queueId);
        token.put("userId", "walk-in");
        token.put("customerName", customerName);
        token.put("tokenNumber", tokenNumber);
        token.put("serviceName", service);
        token.put("organizationName", queueName);
        token.put("status", "Waiting");
        token.put("createdAt", now);
        token.put("timestamp", now);
        token.put("peopleAhead", 0);
        token.put("estimatedWaitMinutes", 0);
        token.put("progress", 0);
        token.put("isWalkIn", true);

        tokensRef.child(tokenId).setValue(token)
                .addOnSuccessListener(unused -> {

                    QueueHelper.updateQueueStatistics(queueId);

                    logAction("Walk-in customer added",
                            customerName + " received token " + tokenNumber);

                    Toast.makeText(this,
                            "Created token " + tokenNumber,
                            Toast.LENGTH_LONG).show();
                })
                .addOnFailureListener(error ->
                        showError(error.getMessage()));
    }

    private void logAction(String title, String description) {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;

        QueueHelper.logAdminAction(
                FirebaseAuth.getInstance().getCurrentUser().getUid(),
                title,
                description
        );
    }

    private void showError(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (queuesRef != null && queueListener != null) {
            queuesRef.removeEventListener(queueListener);
        }

        if (tokensRef != null && tokenListener != null) {
            tokensRef.removeEventListener(tokenListener);
        }
    }
}