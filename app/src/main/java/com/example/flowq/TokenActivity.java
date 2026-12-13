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

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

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

    private DatabaseReference tokenReference;
    private ValueEventListener tokenListener;

    private String tokenId;
    private String queueId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_token);

        initializeViews();

        tokenId = getIntent().getStringExtra("tokenId");
        queueId = getIntent().getStringExtra("queueId");

        if (tokenId == null || tokenId.trim().isEmpty()) {
            Toast.makeText(this,
                    "Token information is missing.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        tokenReference = FirebaseDatabase.getInstance()
                .getReference("Tokens")
                .child(tokenId);

        setupListeners();
        loadTokenDetails();
    }

    private void initializeViews() {

        tvQueueStatus = findViewById(R.id.tvQueueStatus);
        tvServiceName = findViewById(R.id.tvServiceName);
        tvTokenNumber = findViewById(R.id.tvTokenNumber);
        tvPeopleAhead = findViewById(R.id.tvPeopleAhead);
        tvWaitTime = findViewById(R.id.tvWaitTime);
        tvNotificationMessage =
                findViewById(R.id.tvNotificationMessage);

        progressQueue = findViewById(R.id.progressQueue);

        btnViewQueueDetails =
                findViewById(R.id.btnViewQueueDetails);

        btnBack = findViewById(R.id.btnBack);
    }

    private void setupListeners() {

        btnBack.setOnClickListener(v -> finish());

        btnViewQueueDetails.setOnClickListener(v -> {

            if (queueId == null || queueId.isEmpty()) {
                Toast.makeText(this,
                        "Queue details unavailable",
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
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                if (!snapshot.exists()) {
                    tvQueueStatus.setText("Token not found");
                    return;
                }

                String tokenNumber = snapshot.child("tokenNumber")
                        .getValue(String.class);

                String serviceName = snapshot.child("serviceName")
                        .getValue(String.class);

                String organizationName =
                        snapshot.child("organizationName")
                                .getValue(String.class);

                Long peopleAhead = snapshot.child("peopleAhead")
                        .getValue(Long.class);

                Long waitTime = snapshot.child("estimatedWaitMinutes")
                        .getValue(Long.class);

                Long progress = snapshot.child("progress")
                        .getValue(Long.class);

                String status = snapshot.child("status")
                        .getValue(String.class);

                if (tokenNumber != null) {
                    tvTokenNumber.setText(tokenNumber);
                }

                String service = "";

                if (organizationName != null) {
                    service = organizationName;
                }

                if (serviceName != null) {
                    if (!service.isEmpty()) {
                        service += " • ";
                    }
                    service += serviceName;
                }

                if (!service.isEmpty()) {
                    tvServiceName.setText(service);
                }

                if (peopleAhead != null) {
                    tvPeopleAhead.setText(
                            peopleAhead + " people ahead"
                    );
                }

                if (waitTime != null) {
                    tvWaitTime.setText(waitTime + " min");
                }

                if (progress != null) {
                    progressQueue.setProgress(
                            Math.max(0, Math.min(100,
                                    progress.intValue()))
                    );
                }

                updateQueueStatus(status);
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                Toast.makeText(
                        TokenActivity.this,
                        "Unable to load token: " +
                                error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        tokenReference.addValueEventListener(tokenListener);
    }

    private void updateQueueStatus(String status) {

        if (status == null) return;

        switch (status.toLowerCase()) {

            case "waiting":
            case "active":
                tvQueueStatus.setText("You're in the queue!");
                tvNotificationMessage.setText(
                        "You'll get notified when your number is near."
                );
                break;

            case "next":
                tvQueueStatus.setText("You're next!");
                tvNotificationMessage.setText(
                        "Please get ready. Your turn is approaching."
                );
                break;

            case "serving":
                tvQueueStatus.setText("It's your turn!");
                tvNotificationMessage.setText(
                        "Please proceed to the service counter."
                );
                break;

            case "completed":
                tvQueueStatus.setText("Service completed!");
                tvNotificationMessage.setText(
                        "Your queue session has been completed."
                );
                break;

            case "cancelled":
                tvQueueStatus.setText("Queue cancelled");
                tvNotificationMessage.setText(
                        "This token is no longer active."
                );
                break;

            default:
                tvQueueStatus.setText("Queue status: " + status);
                break;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (tokenReference != null && tokenListener != null) {
            tokenReference.removeEventListener(tokenListener);
        }
    }
}