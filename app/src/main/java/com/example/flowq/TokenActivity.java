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
import com.google.firebase.auth.FirebaseUser;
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

    private FirebaseAuth auth;
    private DatabaseReference tokenReference;

    private ValueEventListener tokenListener;

    private String tokenId;
    private String queueId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_token);

        initializeViews();

        auth = FirebaseAuth.getInstance();

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            Toast.makeText(this, "Please login again.", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tokenId = getIntent().getStringExtra("tokenId");
        queueId = getIntent().getStringExtra("queueId");

        if (tokenId == null || tokenId.trim().isEmpty()) {
            Toast.makeText(this, "Token information is missing.", Toast.LENGTH_LONG).show();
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
        tvNotificationMessage = findViewById(R.id.tvNotificationMessage);

        progressQueue = findViewById(R.id.progressQueue);

        btnViewQueueDetails = findViewById(R.id.btnViewQueueDetails);
        btnBack = findViewById(R.id.btnBack);
    }

    private void setupListeners() {

        btnBack.setOnClickListener(v -> finish());

        btnViewQueueDetails.setOnClickListener(v -> {

            if (queueId == null || queueId.trim().isEmpty()) {
                Toast.makeText(
                        TokenActivity.this,
                        "Queue details unavailable.",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            Intent intent = new Intent(
                    TokenActivity.this,
                    QueueDetailsActivity.class
            );

            intent.putExtra("queueId", queueId);
            startActivity(intent);
        });
    }

    /*
     * A customer listens only to their own token.
     * No root Tokens read and no customer-side token updates.
     */
    private void loadTokenDetails() {

        tokenListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!snapshot.exists()) {
                    tvQueueStatus.setText("Token not found");
                    tvNotificationMessage.setText(
                            "This token may have been removed."
                    );
                    return;
                }

                FirebaseUser user = auth.getCurrentUser();

                if (user == null) {
                    finish();
                    return;
                }

                String ownerUid = snapshot.child("userId")
                        .getValue(String.class);

                if (ownerUid == null || !ownerUid.equals(user.getUid())) {
                    tvQueueStatus.setText("Access denied");
                    tvNotificationMessage.setText(
                            "This token does not belong to your account."
                    );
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

                String savedQueueId = snapshot.child("queueId")
                        .getValue(String.class);

                if (savedQueueId != null) {
                    queueId = savedQueueId;
                }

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

                /*
                 * These values must be written by trusted admin/server
                 * logic. The customer only reads them.
                 */
                Long peopleAhead = snapshot.child("peopleAhead")
                        .getValue(Long.class);

                Long estimatedWait = snapshot.child("estimatedWaitMinutes")
                        .getValue(Long.class);

                Long progress = snapshot.child("progress")
                        .getValue(Long.class);

                if (peopleAhead != null) {
                    tvPeopleAhead.setText(peopleAhead + " people ahead");
                } else {
                    tvPeopleAhead.setText("Position updating");
                }

                if (estimatedWait != null) {
                    tvWaitTime.setText(estimatedWait + " min");
                } else {
                    tvWaitTime.setText("Calculating...");
                }

                if (progress != null) {
                    progressQueue.setProgress(
                            Math.max(0, Math.min(100, progress.intValue()))
                    );
                } else {
                    progressQueue.setProgress(0);
                }

                updateQueueStatus(status);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                Toast.makeText(
                        TokenActivity.this,
                        "Unable to load token: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        tokenReference.addValueEventListener(tokenListener);
    }

    private void updateQueueStatus(String status) {

        if (status == null) {
            tvQueueStatus.setText("Status unavailable");
            return;
        }

        if (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")) {

            tvQueueStatus.setText("You're in the queue!");

            tvNotificationMessage.setText(
                    "Your token is active. Your queue status will update automatically."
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

            tvPeopleAhead.setText("0 people ahead");
            tvWaitTime.setText("0 min");
            progressQueue.setProgress(100);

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
    }
}