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

    private String queueId;
    private String queueName;
    private String serviceName;
    private String location;

    private String currentTokenId;
    private boolean queueOpen = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_details);

        auth = FirebaseAuth.getInstance();
        rootRef = FirebaseDatabase.getInstance().getReference();

        tvBack = findViewById(R.id.btnBack);
        tvToken = findViewById(R.id.tvToken);
        tvAhead = findViewById(R.id.tvAhead);
        tvEta = findViewById(R.id.tvEta);

        btnJoin = findViewById(R.id.btnNotify);
        btnLeave = findViewById(R.id.btnLeave);

        queueId = getIntent().getStringExtra("queueId");
        queueName = getIntent().getStringExtra("queueName");
        serviceName = getIntent().getStringExtra("service");
        location = getIntent().getStringExtra("location");

        if (queueId == null || queueId.trim().isEmpty()) {
            Toast.makeText(this, "Queue information missing.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        if (queueName == null) queueName = "FlowQ Queue";
        if (serviceName == null) serviceName = "General Service";

        queueRef = rootRef.child("Queues").child(queueId);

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
                joinQueue();
            }
        });

        btnLeave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                leaveQueue();
            }
        });

        loadQueue();
        findExistingToken();
    }

    private void loadQueue() {

        queueRef.addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!snapshot.exists()) {
                    btnJoin.setEnabled(false);
                    btnJoin.setText("Queue unavailable");
                    return;
                }

                Boolean active = snapshot.child("isActive")
                        .getValue(Boolean.class);

                String status = snapshot.child("status")
                        .getValue(String.class);

                queueOpen = active != null
                        ? active
                        : status != null
                        && (status.equalsIgnoreCase("active")
                        || status.equalsIgnoreCase("open"));

                if (!queueOpen && currentTokenId == null) {
                    btnJoin.setEnabled(false);
                    btnJoin.setText("Queue Paused");
                } else if (currentTokenId == null) {
                    btnJoin.setEnabled(true);
                    btnJoin.setText("Join Queue");
                }

                String name = snapshot.child("name")
                        .getValue(String.class);

                if (name == null) {
                    name = snapshot.child("queueName")
                            .getValue(String.class);
                }

                if (name != null) {
                    queueName = name;
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(QueueDetailsActivity.this,
                        error.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void findExistingToken() {

        if (auth.getCurrentUser() == null) return;

        final String uid = auth.getCurrentUser().getUid();

        rootRef.child("Tokens").addListenerForSingleValueEvent(
                new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {

                        for (DataSnapshot token : snapshot.getChildren()) {

                            String tokenUid = token.child("userId")
                                    .getValue(String.class);

                            String tokenQueue = token.child("queueId")
                                    .getValue(String.class);

                            String status = token.child("status")
                                    .getValue(String.class);

                            if (uid.equals(tokenUid)
                                    && queueId.equals(tokenQueue)
                                    && isActiveStatus(status)) {

                                currentTokenId = token.getKey();
                                showJoinedState(token);
                                return;
                            }
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                    }
                }
        );
    }

    private boolean isActiveStatus(String status) {
        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Next")
                || status.equalsIgnoreCase("Serving"));
    }

    private void joinQueue() {

        if (auth.getCurrentUser() == null) {
            Toast.makeText(this, "Please login first.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        if (!queueOpen) {
            Toast.makeText(this, "This queue is currently paused.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        btnJoin.setEnabled(false);

        final String uid = auth.getCurrentUser().getUid();
        final String customerName = auth.getCurrentUser().getDisplayName() == null
                ? "Customer"
                : auth.getCurrentUser().getDisplayName();

        final DatabaseReference numberRef =
                queueRef.child("lastTokenNumber");

        numberRef.runTransaction(new Transaction.Handler() {

            @NonNull
            @Override
            public Transaction.Result doTransaction(
                    @NonNull MutableData currentData) {

                Long oldNumber = currentData.getValue(Long.class);

                if (oldNumber == null) oldNumber = 0L;

                currentData.setValue(oldNumber + 1L);
                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(DatabaseError error,
                                   boolean committed,
                                   DataSnapshot snapshot) {

                if (error != null || !committed) {
                    btnJoin.setEnabled(true);
                    Toast.makeText(QueueDetailsActivity.this,
                            "Unable to create token.",
                            Toast.LENGTH_LONG).show();
                    return;
                }

                Long number = snapshot.getValue(Long.class);

                if (number == null) {
                    btnJoin.setEnabled(true);
                    return;
                }

                createToken(uid, customerName, number);
            }
        });
    }

    private void createToken(String uid,
                             String customerName,
                             long number) {

        final String tokenId = rootRef.child("Tokens").push().getKey();

        if (tokenId == null) {
            btnJoin.setEnabled(true);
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
        token.put("peopleAhead", 0);
        token.put("estimatedWaitMinutes", 0);
        token.put("progress", 0);

        Map<String, Object> history = new HashMap<>();
        history.put("tokenId", tokenId);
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

                    QueueHelper.updateQueueStatistics(queueId);

                    QueueHelper.sendNotification(
                            uid,
                            "Queue joined",
                            "Your token " + tokenNumber
                                    + " has been created.",
                            "Queue"
                    );

                    showJoinedState(null);

                    Intent intent = new Intent(
                            QueueDetailsActivity.this,
                            TokenActivity.class
                    );

                    intent.putExtra("tokenId", tokenId);
                    intent.putExtra("queueId", queueId);

                    startActivity(intent);
                })
                .addOnFailureListener(error -> {
                    btnJoin.setEnabled(true);
                    Toast.makeText(QueueDetailsActivity.this,
                            "Unable to join: " + error.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
    }

    private void showJoinedState(DataSnapshot token) {

        btnJoin.setText("View My Token");
        btnJoin.setEnabled(true);
        btnLeave.setVisibility(View.VISIBLE);

        if (token != null) {
            String number = token.child("tokenNumber")
                    .getValue(String.class);

            if (number != null) {
                tvToken.setText(number);
            }
        }

        btnJoin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                Intent intent = new Intent(
                        QueueDetailsActivity.this,
                        TokenActivity.class
                );

                intent.putExtra("tokenId", currentTokenId);
                intent.putExtra("queueId", queueId);

                startActivity(intent);
            }
        });
    }

    private void leaveQueue() {

        if (currentTokenId == null) return;

        final String uid = auth.getCurrentUser().getUid();

        rootRef.child("Tokens").child(currentTokenId)
                .child("status").setValue("Cancelled")
                .addOnSuccessListener(unused -> {

                    rootRef.child("UserTokens")
                            .child(uid)
                            .child(currentTokenId)
                            .child("status")
                            .setValue("Cancelled");

                    QueueHelper.updateQueueStatistics(queueId);

                    QueueHelper.sendNotification(
                            uid,
                            "Queue left",
                            "You have left " + queueName + ".",
                            "Queue"
                    );

                    Toast.makeText(this, "You left the queue.",
                            Toast.LENGTH_SHORT).show();

                    currentTokenId = null;
                    btnLeave.setVisibility(View.GONE);
                    btnJoin.setText("Join Queue");
                    btnJoin.setEnabled(queueOpen);
                })
                .addOnFailureListener(error ->
                        Toast.makeText(this,
                                error.getMessage(),
                                Toast.LENGTH_LONG).show());
    }
}