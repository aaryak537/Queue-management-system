package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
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

public class QueueDetailsActivity extends AppCompatActivity {

    private TextView tvBack, tvToken, tvAhead, tvEta;
    private TextView tvQueueName, tvService, tvQueueStatus;
    private TextView tvCurrentlyServing, tvInsight;

    private Button btnJoin, btnLeave;

    private FirebaseAuth auth;
    private DatabaseReference rootRef;
    private DatabaseReference queueRef;
    private DatabaseReference userTokensRef;

    private ValueEventListener queueListener;
    private ValueEventListener userTokensListener;

    private String queueId;
    private String queueName;
    private String serviceName;
    private String location;
    private String currentTokenId;

    private boolean queueOpen = false;
    private boolean joining = false;
    private boolean existingTokenLoaded = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_details);

        initializeViews();

        auth = FirebaseAuth.getInstance();
        rootRef = FirebaseDatabase.getInstance().getReference();

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Please login first.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        queueId = getIntent().getStringExtra("queueId");
        queueName = getIntent().getStringExtra("queueName");
        serviceName = getIntent().getStringExtra("service");
        location = getIntent().getStringExtra("location");

        if (queueId == null || queueId.trim().isEmpty()) {
            Toast.makeText(this, "Queue information missing.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        if (queueName == null || queueName.trim().isEmpty()) {
            queueName = "FlowQ Queue";
        }

        if (serviceName == null || serviceName.trim().isEmpty()) {
            serviceName = "General Service";
        }

        queueRef = rootRef.child("Queues").child(queueId);
        userTokensRef = rootRef.child("UserTokens").child(user.getUid());

        tvQueueName.setText(queueName);
        tvService.setText(serviceName);

        if (location != null && !location.trim().isEmpty()) {
            tvInsight.setText("Location: " + location);
        }

        setupClickListeners();
        loadQueue();
        findExistingToken();
    }

    private void initializeViews() {
        tvBack = findViewById(R.id.btnBack);
        tvToken = findViewById(R.id.tvToken);
        tvAhead = findViewById(R.id.tvAhead);
        tvEta = findViewById(R.id.tvEta);

        tvQueueName = findViewById(R.id.tvQueueName);
        tvService = findViewById(R.id.tvService);
        tvQueueStatus = findViewById(R.id.tvQueueStatus);
        tvCurrentlyServing = findViewById(R.id.tvCurrentlyServing);
        tvInsight = findViewById(R.id.tvInsight);

        btnJoin = findViewById(R.id.btnNotify);
        btnLeave = findViewById(R.id.btnLeave);
    }

    private void setupClickListeners() {

        tvBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });

        btnJoin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (currentTokenId != null) {
                    openMyToken();
                } else {
                    joinQueue();
                }
            }
        });

        btnLeave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                leaveQueue();
            }
        });

        btnLeave.setVisibility(View.GONE);
    }

    private void loadQueue() {

        queueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!snapshot.exists()) {
                    queueOpen = false;
                    tvQueueStatus.setText("Unavailable");
                    btnJoin.setEnabled(false);
                    btnJoin.setText("Queue unavailable");
                    return;
                }

                queueName = readString(snapshot,
                        "name", "queueName", "shopName",
                        "hospitalName", "organizationName");

                serviceName = readString(snapshot,
                        "service", "serviceName");

                if (queueName != null) {
                    tvQueueName.setText(queueName);
                }

                if (serviceName != null) {
                    tvService.setText(serviceName);
                }

                queueOpen = isQueueOpen(snapshot);

                if (queueOpen) {
                    tvQueueStatus.setText("● Active");
                    tvQueueStatus.setTextColor(
                            getResources().getColor(R.color.flowq_success)
                    );
                } else {
                    tvQueueStatus.setText("● Paused / Closed");
                    tvQueueStatus.setTextColor(
                            getResources().getColor(R.color.flowq_danger)
                    );
                }

                String serving = readString(snapshot,
                        "currentlyServing", "currentServingToken",
                        "servingTokenNumber");

                if (serving == null) {
                    serving = "Not available";
                }

                tvCurrentlyServing.setText("Currently serving: " + serving);

                Long waiting = readLong(snapshot,
                        "peopleWaiting", "waitingCount", "currentWaiting");

                if (waiting != null) {
                    tvAhead.setText(String.valueOf(waiting));
                }

                Long wait = readLong(snapshot,
                        "estimatedWaitMinutes", "estimatedWait",
                        "waitTime", "estimatedWaitTime");

                if (wait != null) {
                    tvEta.setText(String.valueOf(wait));
                }

                if (currentTokenId == null && !joining) {
                    updateJoinButton();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showMessage("Unable to load queue: " + error.getMessage());
            }
        };

        queueRef.addValueEventListener(queueListener);
    }

    private boolean isQueueOpen(DataSnapshot snapshot) {

        Boolean active = snapshot.child("isActive").getValue(Boolean.class);

        String status = readString(snapshot, "status");

        if (status != null) {
            if (status.equalsIgnoreCase("paused")
                    || status.equalsIgnoreCase("closed")
                    || status.equalsIgnoreCase("inactive")) {
                return false;
            }

            if (status.equalsIgnoreCase("active")
                    || status.equalsIgnoreCase("open")) {
                return true;
            }
        }

        return active == null || active;
    }

    private String readString(DataSnapshot snapshot, String... keys) {

        for (String key : keys) {
            String value = snapshot.child(key).getValue(String.class);

            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }

        return null;
    }

    private Long readLong(DataSnapshot snapshot, String... keys) {

        for (String key : keys) {
            Long value = snapshot.child(key).getValue(Long.class);

            if (value != null) {
                return value;
            }

            Integer intValue = snapshot.child(key).getValue(Integer.class);

            if (intValue != null) {
                return intValue.longValue();
            }
        }

        return null;
    }

    private void findExistingToken() {

        userTokensListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                existingTokenLoaded = true;
                currentTokenId = null;

                DataSnapshot latestToken = null;
                long latestTime = Long.MIN_VALUE;

                for (DataSnapshot item : snapshot.getChildren()) {

                    String savedQueueId = item.child("queueId")
                            .getValue(String.class);

                    String status = item.child("status")
                            .getValue(String.class);

                    if (queueId.equals(savedQueueId)
                            && isActiveStatus(status)) {

                        Long createdAt = item.child("createdAt")
                                .getValue(Long.class);

                        long time = createdAt == null ? 0L : createdAt;

                        if (latestToken == null || time > latestTime) {
                            latestToken = item;
                            latestTime = time;
                        }
                    }
                }

                if (latestToken != null) {

                    currentTokenId = latestToken.getKey();

                    String tokenNumber = latestToken.child("tokenNumber")
                            .getValue(String.class);

                    if (tokenNumber != null) {
                        tvToken.setText(tokenNumber);
                    }

                    String status = latestToken.child("status")
                            .getValue(String.class);

                    tvQueueStatus.setText("Your token: " + status);
                    showJoinedState();

                } else {
                    tvToken.setText("--");
                    btnLeave.setVisibility(View.GONE);
                    updateJoinButton();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showMessage("Unable to check your existing token.");
            }
        };

        userTokensRef.addValueEventListener(userTokensListener);
    }

    private boolean isActiveStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next")
                || status.equalsIgnoreCase("Serving"));
    }

    private void updateJoinButton() {

        if (!existingTokenLoaded) {
            btnJoin.setEnabled(false);
            btnJoin.setText("Checking your token...");
            return;
        }

        btnJoin.setEnabled(queueOpen);
        btnJoin.setText(queueOpen ? "Join Queue" : "Queue Paused");
    }

    private void joinQueue() {

        if (joining || currentTokenId != null) {
            return;
        }

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            finish();
            return;
        }

        if (!queueOpen) {
            showMessage("This queue is currently paused.");
            return;
        }

        joining = true;
        btnJoin.setEnabled(false);
        btnJoin.setText("Creating token...");

        final String uid = user.getUid();

        String customerName = user.getDisplayName();

        if (customerName == null || customerName.trim().isEmpty()) {
            customerName = "Customer";
        }

        final String finalCustomerName = customerName;

        queueRef.child("lastTokenNumber")
                .runTransaction(new Transaction.Handler() {

                    @NonNull
                    @Override
                    public Transaction.Result doTransaction(
                            @NonNull MutableData currentData) {

                        Long oldNumber = currentData.getValue(Long.class);

                        if (oldNumber == null) {
                            oldNumber = 0L;
                        }

                        currentData.setValue(oldNumber + 1L);
                        return Transaction.success(currentData);
                    }

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            boolean committed,
                            DataSnapshot snapshot) {

                        if (error != null || !committed) {
                            resetJoinButton();
                            showMessage("Unable to generate token. Please try again.");
                            return;
                        }

                        Long number = snapshot.getValue(Long.class);

                        if (number == null) {
                            resetJoinButton();
                            return;
                        }

                        createToken(uid, finalCustomerName, number);
                    }
                });
    }

    private void createToken(
            String uid,
            String customerName,
            long number) {

        final String tokenId = rootRef.child("Tokens").push().getKey();

        if (tokenId == null) {
            resetJoinButton();
            showMessage("Unable to generate token ID.");
            return;
        }

        final long now = System.currentTimeMillis();
        final String tokenNumber = "A" + number;

        Map<String, Object> token = new HashMap<>();
        token.put("tokenId", tokenId);
        token.put("queueId", queueId);
        token.put("userId", uid);
        token.put("customerName", customerName);
        token.put("tokenNumber", tokenNumber);
        token.put("serviceName", serviceName);
        token.put("organizationName", queueName);
        token.put("status", "Waiting");
        token.put("createdAt", now);
        token.put("timestamp", now);

        Map<String, Object> history = new HashMap<>();
        history.put("tokenId", tokenId);
        history.put("userId", uid);
        history.put("queueId", queueId);
        history.put("serviceId", queueId);
        history.put("tokenNumber", tokenNumber);
        history.put("customerName", customerName);
        history.put("shopName", queueName);
        history.put("queueName", queueName);
        history.put("serviceName", serviceName);
        history.put("status", "Waiting");
        history.put("createdAt", now);
        history.put("timestamp", now);

        Map<String, Object> updates = new HashMap<>();
        updates.put("/Tokens/" + tokenId, token);
        updates.put("/UserTokens/" + uid + "/" + tokenId, history);

        rootRef.updateChildren(updates)
                .addOnCompleteListener(new OnCompleteListener<Void>() {
                    @Override
                    public void onComplete(@NonNull Task<Void> task) {

                        joining = false;

                        if (!task.isSuccessful()) {
                            resetJoinButton();

                            String message = "Unable to join queue.";

                            if (task.getException() != null) {
                                message += " " + task.getException().getMessage();
                            }

                            showMessage(message);
                            return;
                        }

                        currentTokenId = tokenId;
                        tvToken.setText(tokenNumber);

                        showJoinedState();

                        QueueHelper.sendNotification(
                                uid,
                                "Queue joined",
                                "Your token " + tokenNumber + " has been created.",
                                "Queue"
                        );

                        openMyToken();
                    }
                });
    }

    private void showJoinedState() {
        btnJoin.setText("View My Token");
        btnJoin.setEnabled(true);
        btnLeave.setVisibility(View.VISIBLE);
    }

    private void openMyToken() {

        if (currentTokenId == null) {
            return;
        }

        Intent intent = new Intent(
                QueueDetailsActivity.this,
                TokenActivity.class
        );

        intent.putExtra("tokenId", currentTokenId);
        intent.putExtra("queueId", queueId);

        startActivity(intent);
    }

    private void leaveQueue() {

        FirebaseUser user = auth.getCurrentUser();

        if (currentTokenId == null || user == null) {
            return;
        }

        final String uid = user.getUid();
        final String tokenId = currentTokenId;

        Map<String, Object> updates = new HashMap<>();
        updates.put("/Tokens/" + tokenId + "/status", "Cancelled");
        updates.put("/UserTokens/" + uid + "/" + tokenId + "/status", "Cancelled");
        updates.put("/Tokens/" + tokenId + "/cancelledAt", System.currentTimeMillis());
        updates.put("/UserTokens/" + uid + "/" + tokenId + "/cancelledAt",
                System.currentTimeMillis());

        btnLeave.setEnabled(false);

        rootRef.updateChildren(updates)
                .addOnCompleteListener(new OnCompleteListener<Void>() {
                    @Override
                    public void onComplete(@NonNull Task<Void> task) {

                        btnLeave.setEnabled(true);

                        if (!task.isSuccessful()) {
                            showMessage("Unable to leave queue. Check database permissions.");
                            return;
                        }

                        QueueHelper.sendNotification(
                                uid,
                                "Queue left",
                                "You have left " + queueName + ".",
                                "Queue"
                        );

                        showMessage("You left the queue.");

                        currentTokenId = null;
                        tvToken.setText("--");
                        btnLeave.setVisibility(View.GONE);
                        updateJoinButton();
                    }
                });
    }

    private void resetJoinButton() {
        joining = false;
        updateJoinButton();
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (queueRef != null && queueListener != null) {
            queueRef.removeEventListener(queueListener);
        }

        if (userTokensRef != null && userTokensListener != null) {
            userTokensRef.removeEventListener(userTokensListener);
        }
    }
}