package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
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

    private boolean listenerAttached = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_token);

        initializeViews();

        auth = FirebaseAuth.getInstance();

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showMessage("Please login again.");
            finish();
            return;
        }

        tokenId = getIntent().getStringExtra("tokenId");
        queueId = getIntent().getStringExtra("queueId");

        if (tokenId == null || tokenId.trim().isEmpty()) {
            showMessage("Token information is missing.");
            finish();
            return;
        }

        tokenReference = FirebaseDatabase.getInstance()
                .getReference("Tokens")
                .child(tokenId);

        setupClickListeners();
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

    private void setupClickListeners() {

        btnBack.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        finish();
                    }
                }
        );

        btnViewQueueDetails.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        if (queueId == null
                                || queueId.trim().isEmpty()) {

                            showMessage(
                                    "Queue details unavailable."
                            );
                            return;
                        }

                        Intent intent = new Intent(
                                TokenActivity.this,
                                QueueDetailsActivity.class
                        );

                        intent.putExtra("queueId", queueId);
                        startActivity(intent);
                    }
                }
        );
    }

    private void attachTokenListener() {

        if (tokenReference == null || listenerAttached) {
            return;
        }

        tokenListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                if (!snapshot.exists()) {

                    tvQueueStatus.setText("Token not found");
                    tvNotificationMessage.setText(
                            "This token may have been removed."
                    );

                    btnViewQueueDetails.setEnabled(false);
                    return;
                }

                FirebaseUser user = auth.getCurrentUser();

                if (user == null) {
                    finish();
                    return;
                }

                String ownerUid = snapshot.child("userId")
                        .getValue(String.class);

                if (ownerUid == null
                        || !ownerUid.equals(user.getUid())) {

                    tvQueueStatus.setText("Access denied");
                    tvNotificationMessage.setText(
                            "This token does not belong to your account."
                    );

                    btnViewQueueDetails.setEnabled(false);
                    return;
                }

                displayTokenDetails(snapshot);
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                tvQueueStatus.setText("Unable to load token");

                tvNotificationMessage.setText(
                        error.getMessage()
                );

                showMessage(
                        "Unable to load token: " + error.getMessage()
                );
            }
        };

        tokenReference.addValueEventListener(tokenListener);
        listenerAttached = true;
    }

    private void displayTokenDetails(DataSnapshot snapshot) {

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

        StringBuilder serviceText = new StringBuilder();

        if (organizationName != null
                && !organizationName.trim().isEmpty()) {

            serviceText.append(organizationName);
        }

        if (serviceName != null
                && !serviceName.trim().isEmpty()) {

            if (serviceText.length() > 0) {
                serviceText.append(" • ");
            }

            serviceText.append(serviceName);
        }

        if (serviceText.length() > 0) {
            tvServiceName.setText(serviceText.toString());
        }

        long peopleAhead = getLongValue(
                snapshot.child("peopleAhead")
        );

        long estimatedWait = getLongValue(
                snapshot.child("estimatedWaitMinutes")
        );

        long progress = getLongValue(
                snapshot.child("progress")
        );

        if (snapshot.hasChild("peopleAhead")) {
            tvPeopleAhead.setText(
                    peopleAhead + " people ahead"
            );
        } else {
            tvPeopleAhead.setText("Position updating");
        }

        if (snapshot.hasChild("estimatedWaitMinutes")) {
            tvWaitTime.setText(
                    estimatedWait + " min"
            );
        } else {
            tvWaitTime.setText("Calculating...");
        }

        if (snapshot.hasChild("progress")) {
            progressQueue.setProgress(
                    (int) Math.max(0, Math.min(100, progress))
            );
        } else {
            progressQueue.setProgress(0);
        }

        updateQueueStatus(status);
        btnViewQueueDetails.setEnabled(
                queueId != null && !queueId.trim().isEmpty()
        );
    }

    private long getLongValue(DataSnapshot snapshot) {

        Object value = snapshot.getValue();

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }

        return 0;
    }

    private void updateQueueStatus(String status) {

        if (status == null) {
            tvQueueStatus.setText("Status unavailable");
            tvNotificationMessage.setText(
                    "Your token status is being updated."
            );
            return;
        }

        if (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")) {

            tvQueueStatus.setText("You're in the queue!");

            tvNotificationMessage.setText(
                    "Your token is active. Your queue status "
                            + "will update automatically."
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

            tvPeopleAhead.setText("—");
            tvWaitTime.setText("—");
            progressQueue.setProgress(0);

        } else {

            tvQueueStatus.setText("Queue status: " + status);
        }
    }

    private void detachTokenListener() {

        if (tokenReference != null && tokenListener != null
                && listenerAttached) {

            tokenReference.removeEventListener(tokenListener);
        }

        tokenListener = null;
        listenerAttached = false;
    }

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    @Override
    protected void onStart() {
        super.onStart();
        attachTokenListener();
    }

    @Override
    protected void onStop() {
        detachTokenListener();
        super.onStop();
    }
}