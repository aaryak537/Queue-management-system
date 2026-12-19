package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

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

    private TextView tvToken;
    private TextView tvAhead;
    private TextView tvEta;
    private TextView tvBack;

    private Button btnJoin;
    private Button btnLeave;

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

        if (queueName == null) {
            queueName = "FlowQ Queue";
        }

        if (serviceName == null) {
            serviceName = "General Service";
        }

        queueRef = rootRef.child("Queues").child(queueId);
        userTokensRef = rootRef.child("UserTokens").child(user.getUid());

        setupClickListeners();
        loadQueue();
        findExistingToken();
    }

    private void initializeViews() {
        tvBack = findViewById(R.id.btnBack);
        tvToken = findViewById(R.id.tvToken);
        tvAhead = findViewById(R.id.tvAhead);
        tvEta = findViewById(R.id.tvEta);

        btnJoin = findViewById(R.id.btnNotify);
        btnLeave = findViewById(R.id.btnLeave);
    }

    private void setupClickListeners() {

        tvBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        btnJoin.setText("Join Queue");

        btnLeave.setVisibility(View.GONE);

        btnJoin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                if (currentTokenId != null) {
                    openMyToken();
                } else {
                    joinQueue();
                }
            }
        });

        btnLeave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                leaveQueue();
            }
        });
    }

    private void loadQueue() {

        queueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!snapshot.exists()) {
                    queueOpen = false;
                    btnJoin.setEnabled(false);
                    btnJoin.setText("Queue unavailable");
                    return;
                }

                Boolean active = snapshot.child("isActive")
                        .getValue(Boolean.class);

                String status = snapshot.child("status")
                        .getValue(String.class);

                if (active != null) {
                    queueOpen = active;
                } else {
                    queueOpen = status != null
                            && (status.equalsIgnoreCase("active")
                            || status.equalsIgnoreCase("open"));
                }

                String name = getStringValue(snapshot, "name", "queueName");

                if (name != null) {
                    queueName = name;
                }

                if (currentTokenId == null) {
                    btnJoin.setEnabled(queueOpen);
                    btnJoin.setText(queueOpen ? "Join Queue" : "Queue Paused");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(
                        QueueDetailsActivity.this,
                        "Queue error: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        queueRef.addValueEventListener(queueListener);
    }

    private String getStringValue(DataSnapshot snapshot, String... keys) {

        for (String key : keys) {
            String value = snapshot.child(key).getValue(String.class);

            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }

        return null;
    }

    /*
     * Read only this customer's history.
     * Do not read the entire Tokens node from a customer account.
     */
    private void findExistingToken() {

        if (userTokensRef == null) {
            return;
        }

        userTokensListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                currentTokenId = null;

                for (DataSnapshot item : snapshot.getChildren()) {

                    String savedQueueId = item.child("queueId")
                            .getValue(String.class);

                    String status = item.child("status")
                            .getValue(String.class);

                    if (queueId.equals(savedQueueId) && isActiveStatus(status)) {

                        currentTokenId = item.getKey();

                        String tokenNumber = item.child("tokenNumber")
                                .getValue(String.class);

                        if (tokenNumber != null) {
                            tvToken.setText(tokenNumber);
                        }

                        showJoinedState();
                        return;
                    }
                }

                if (currentTokenId == null) {
                    btnLeave.setVisibility(View.GONE);
                    btnJoin.setText(queueOpen ? "Join Queue" : "Queue Paused");
                    btnJoin.setEnabled(queueOpen);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(
                        QueueDetailsActivity.this,
                        "Unable to check your existing token.",
                        Toast.LENGTH_SHORT
                ).show();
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

    private void joinQueue() {

        if (joining) {
            return;
        }

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            finish();
            return;
        }

        if (!queueOpen) {
            Toast.makeText(this, "This queue is currently paused.", Toast.LENGTH_SHORT).show();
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

        final DatabaseReference numberRef = queueRef.child("lastTokenNumber");

        numberRef.runTransaction(new Transaction.Handler() {

            @NonNull
            @Override
            public Transaction.Result doTransaction(@NonNull MutableData currentData) {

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
                    Toast.makeText(
                            QueueDetailsActivity.this,
                            "Unable to generate token. Please try again.",
                            Toast.LENGTH_LONG
                    ).show();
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
        // Required by the UserTokens/{uid}/{tokenId} Firebase validation rule.
        history.put("userId", uid);
        history.put("queueId", queueId);
        history.put("serviceId", queueId);
        history.put("tokenNumber", tokenNumber);
        history.put("shopName", queueName);
        history.put("queueName", queueName);
        history.put("status", "Waiting");
        history.put("createdAt", now);

        Map<String, Object> updates = new HashMap<>();
        updates.put("/Tokens/" + tokenId, token);
        updates.put("/UserTokens/" + uid + "/" + tokenId, history);

        rootRef.updateChildren(updates)
                .addOnSuccessListener(unused -> {

                    currentTokenId = tokenId;
                    joining = false;

                    showJoinedState();

                    QueueHelper.sendNotification(
                            uid,
                            "Queue joined",
                            "Your token " + tokenNumber + " has been created.",
                            "Queue"
                    );

                    openMyToken();
                })
                .addOnFailureListener(error -> {

                    resetJoinButton();

                    Toast.makeText(
                            QueueDetailsActivity.this,
                            "Unable to join queue: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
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

    /*
     * Update only the status fields.
     * Queue statistics remain the responsibility of the admin module.
     */
    private void leaveQueue() {

        if (currentTokenId == null || auth.getCurrentUser() == null) {
            return;
        }

        final String uid = auth.getCurrentUser().getUid();
        final String tokenId = currentTokenId;

        Map<String, Object> updates = new HashMap<>();
        updates.put("/Tokens/" + tokenId + "/status", "Cancelled");
        updates.put("/UserTokens/" + uid + "/" + tokenId + "/status", "Cancelled");

        btnLeave.setEnabled(false);

        rootRef.updateChildren(updates)
                .addOnSuccessListener(unused -> {

                    QueueHelper.sendNotification(
                            uid,
                            "Queue left",
                            "You have left " + queueName + ".",
                            "Queue"
                    );

                    Toast.makeText(
                            QueueDetailsActivity.this,
                            "You left the queue.",
                            Toast.LENGTH_SHORT
                    ).show();

                    currentTokenId = null;
                    btnLeave.setVisibility(View.GONE);
                    btnLeave.setEnabled(true);
                    btnJoin.setText(queueOpen ? "Join Queue" : "Queue Paused");
                    btnJoin.setEnabled(queueOpen);
                })
                .addOnFailureListener(error -> {

                    btnLeave.setEnabled(true);

                    Toast.makeText(
                            QueueDetailsActivity.this,
                            "Unable to leave queue: " + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void resetJoinButton() {

        joining = false;
        btnJoin.setEnabled(queueOpen);
        btnJoin.setText(queueOpen ? "Join Queue" : "Queue Paused");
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