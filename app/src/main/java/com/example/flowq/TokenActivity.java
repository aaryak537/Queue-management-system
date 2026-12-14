package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class TokenActivity extends AppCompatActivity {

    private TextView tvQueueStatus;
    private TextView tvServiceName;
    private TextView tvTokenNumber;
    private TextView tvPeopleAhead;
    private TextView tvWaitTime;
    private TextView tvNotificationMessage;

    private ProgressBar progressQueue;
    private Button btnViewQueueDetails;
    private ImageButton btnBack;

    private DatabaseReference rootRef;
    private DatabaseReference tokenReference;

    private ValueEventListener tokenListener;
    private ValueEventListener tokensListener;

    private String tokenId;
    private String queueId;
    private String currentStatus;

    private long createdAt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_token);

        initializeViews();

        tokenId = getIntent().getStringExtra("tokenId");
        queueId = getIntent().getStringExtra("queueId");

        if (tokenId == null || tokenId.trim().isEmpty()) {
            Toast.makeText(this, "Token information is missing.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        rootRef = FirebaseDatabase.getInstance().getReference();

        tokenReference = rootRef.child("Tokens").child(tokenId);

        setupListeners();
        loadTokenDetails();
        loadQueuePosition();
    }

    private void initializeViews() {

        tvQueueStatus = findViewById(R.id.tvQueueStatus);
        tvServiceName = findViewById(R.id.tvServiceName);
        tvTokenNumber = findViewById(R.id.tvTokenNumber);
        tvPeopleAhead = findViewById(R.id.tvPeopleAhead);
        tvWaitTime = findViewById(R.id.tvWaitTime);
        tvNotificationMessage = findViewById(R.id.tvNotificationMessage);

        progressQueue = findViewById(R.id.progressQueue);

        btnViewQueueDetails = findViewById(R.id.btnViewQueueDetails);
        btnBack = findViewById(R.id.btnBack);
    }

    private void setupListeners() {

        btnBack.setOnClickListener(v -> finish());

        btnViewQueueDetails.setOnClickListener(v -> {

            if (queueId == null || queueId.isEmpty()) {
                Toast.makeText(this, "Queue details unavailable.",
                        Toast.LENGTH_SHORT).show();
                return;
            }

            Intent intent = new Intent(
                    TokenActivity.this,
                    QueueDetailsActivity.class
            );

            intent.putExtra("queueId", queueId);
            intent.putExtra("tokenId", tokenId);

            startActivity(intent);
        });
    }

    private void loadTokenDetails() {

        tokenListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!snapshot.exists()) {
                    tvQueueStatus.setText("Token not found");
                    return;
                }

                String tokenNumber = snapshot.child("tokenNumber")
                        .getValue(String.class);

                String serviceName = snapshot.child("serviceName")
                        .getValue(String.class);

                String organizationName = snapshot.child("organizationName")
                        .getValue(String.class);

                String status = snapshot.child("status")
                        .getValue(String.class);

                Long timestamp = snapshot.child("createdAt")
                        .getValue(Long.class);

                if (timestamp == null) {
                    timestamp = snapshot.child("timestamp")
                            .getValue(Long.class);
                }

                if (timestamp != null) {
                    createdAt = timestamp;
                }

                if (queueId == null) {
                    queueId = snapshot.child("queueId")
                            .getValue(String.class);
                }

                if (tokenNumber != null) {
                    tvTokenNumber.setText(tokenNumber);
                }

                String service = "";

                if (organizationName != null) {
                    service = organizationName;
                }

                if (serviceName != null) {
                    if (!service.isEmpty()) service += " • ";
                    service += serviceName;
                }

                if (!service.isEmpty()) {
                    tvServiceName.setText(service);
                }

                currentStatus = status;
                updateQueueStatus(status);
                updateQueuePosition();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(TokenActivity.this,
                        "Unable to load token: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
            }
        };

        tokenReference.addValueEventListener(tokenListener);
    }

    private void loadQueuePosition() {

        tokensListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                updateQueuePosition(snapshot);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
            }
        };

        rootRef.child("Tokens").addValueEventListener(tokensListener);
    }

    private void updateQueuePosition() {
        rootRef.child("Tokens").addListenerForSingleValueEvent(
                new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        updateQueuePosition(snapshot);
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                    }
                }
        );
    }

    private void updateQueuePosition(DataSnapshot allTokens) {

        if (queueId == null || currentStatus == null) return;

        if (currentStatus.equalsIgnoreCase("Completed")
                || currentStatus.equalsIgnoreCase("Cancelled")) {
            tvPeopleAhead.setText("0 people ahead");
            tvWaitTime.setText("0 min");
            progressQueue.setProgress(100);
            return;
        }

        int ahead = 0;
        int totalActive = 0;

        for (DataSnapshot token : allTokens.getChildren()) {

            String otherQueueId = token.child("queueId")
                    .getValue(String.class);

            if (!queueId.equals(otherQueueId)) continue;

            String status = token.child("status")
                    .getValue(String.class);

            if (status == null) continue;

            boolean active = status.equalsIgnoreCase("Waiting")
                    || status.equalsIgnoreCase("Pending")
                    || status.equalsIgnoreCase("Next")
                    || status.equalsIgnoreCase("Serving");

            if (!active) continue;

            totalActive++;

            if (token.getKey().equals(tokenId)) continue;

            Long otherCreatedAt = token.child("createdAt")
                    .getValue(Long.class);

            if (otherCreatedAt == null) {
                otherCreatedAt = token.child("timestamp")
                        .getValue(Long.class);
            }

            if (otherCreatedAt != null
                    && otherCreatedAt < createdAt
                    && !status.equalsIgnoreCase("Serving")) {
                ahead++;
            }
        }

        tvPeopleAhead.setText(ahead + " people ahead");

        int wait = ahead * 5;
        tvWaitTime.setText(wait + " min");

        int progress = totalActive <= 0
                ? 100
                : Math.max(0, Math.min(100,
                ((totalActive - ahead - 1) * 100) / totalActive));

        progressQueue.setProgress(progress);

        Map<String, Object> updates = new HashMap<>();
        updates.put("peopleAhead", ahead);
        updates.put("estimatedWaitMinutes", wait);
        updates.put("progress", progress);

        tokenReference.updateChildren(updates);
    }

    private void updateQueueStatus(String status) {

        if (status == null) return;

        if (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")) {

            tvQueueStatus.setText("You're in the queue!");
            tvNotificationMessage.setText(
                    "Your token is active. We'll update your position."
            );

        } else if (status.equalsIgnoreCase("Next")) {

            tvQueueStatus.setText("You're next!");
            tvNotificationMessage.setText(
                    "Please get ready. Your turn is approaching."
            );

        } else if (status.equalsIgnoreCase("Serving")) {

            tvQueueStatus.setText("It's your turn!");
            tvNotificationMessage.setText(
                    "Please proceed to the service counter."
            );

        } else if (status.equalsIgnoreCase("Completed")
                || status.equalsIgnoreCase("Served")) {

            tvQueueStatus.setText("Service completed!");
            tvNotificationMessage.setText(
                    "Your queue session has been completed."
            );

        } else if (status.equalsIgnoreCase("Cancelled")) {

            tvQueueStatus.setText("Queue cancelled");
            tvNotificationMessage.setText(
                    "This token is no longer active."
            );

        } else {
            tvQueueStatus.setText("Queue status: " + status);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (tokenReference != null && tokenListener != null) {
            tokenReference.removeEventListener(tokenListener);
        }

        if (rootRef != null && tokensListener != null) {
            rootRef.child("Tokens").removeEventListener(tokensListener);
        }
    }
}