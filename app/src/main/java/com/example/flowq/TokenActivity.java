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
    private TextView tvProgressStart;
    private TextView tvProgressEnd;

    private ProgressBar progressQueue;

    private Button btnViewQueueDetails;
    private ImageButton btnBack;

    private FirebaseAuth auth;
    private DatabaseReference tokenReference;
    private DatabaseReference allTokensReference;

    private ValueEventListener tokenListener;
    private ValueEventListener allTokensListener;

    private String tokenId;
    private String queueId;
    private String currentTokenNumber;
    private String currentStatus;

    private long currentPeopleAhead = -1;
    private long currentWaitTime = -1;

    private boolean tokenListenerAttached = false;
    private boolean allTokensListenerAttached = false;
    private boolean tokenOwnerVerified = false;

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

        allTokensReference = FirebaseDatabase.getInstance()
                .getReference("Tokens");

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

        tvProgressStart = findViewById(R.id.tvProgressStart);
        tvProgressEnd = findViewById(R.id.tvProgressEnd);

        progressQueue = findViewById(R.id.progressQueue);

        btnViewQueueDetails =
                findViewById(R.id.btnViewQueueDetails);

        btnBack = findViewById(R.id.btnBack);

        tvTokenNumber.setText("—");
        tvPeopleAhead.setText("Loading position...");
        tvWaitTime.setText("Calculating...");
        progressQueue.setProgress(0);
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

                            showMessage("Queue details unavailable.");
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

        if (tokenReference == null || tokenListenerAttached) {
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

                String ownerUid = getStringValue(
                        snapshot,
                        "userId"
                );

                if (ownerUid == null
                        || !ownerUid.equals(user.getUid())) {

                    tokenOwnerVerified = false;

                    tvQueueStatus.setText("Access denied");

                    tvNotificationMessage.setText(
                            "This token does not belong to your account."
                    );

                    btnViewQueueDetails.setEnabled(false);
                    return;
                }

                tokenOwnerVerified = true;

                displayTokenDetails(snapshot);
                attachAllTokensListener();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                tvQueueStatus.setText("Unable to load token");

                tvNotificationMessage.setText(
                        "Please check your connection and try again."
                );

                btnViewQueueDetails.setEnabled(false);

                showMessage(
                        "Token loading failed: " + error.getMessage()
                );
            }
        };

        tokenReference.addValueEventListener(tokenListener);
        tokenListenerAttached = true;
    }

    private void displayTokenDetails(DataSnapshot snapshot) {

        currentTokenNumber = getStringValue(
                snapshot,
                "tokenNumber"
        );

        String serviceName = getStringValue(
                snapshot,
                "serviceName"
        );

        String organizationName = getStringValue(
                snapshot,
                "organizationName"
        );

        currentStatus = getStringValue(
                snapshot,
                "status"
        );

        String savedQueueId = getStringValue(
                snapshot,
                "queueId"
        );

        if (savedQueueId != null) {
            queueId = savedQueueId;
        }

        if (currentTokenNumber != null
                && !currentTokenNumber.isEmpty()) {

            tvTokenNumber.setText(currentTokenNumber);
        }

        updateServiceName(organizationName, serviceName);
        updateQueueStatus(currentStatus);
        updateProgress(currentStatus);

        btnViewQueueDetails.setEnabled(
                queueId != null && !queueId.trim().isEmpty()
        );

        if (isServing(currentStatus)
                || isCompleted(currentStatus)
                || isCancelled(currentStatus)) {

            currentPeopleAhead = 0;
            currentWaitTime = 0;

            updatePositionDisplay();
        }
    }

    private void updateServiceName(
            String organizationName,
            String serviceName) {

        StringBuilder text = new StringBuilder();

        if (organizationName != null
                && !organizationName.trim().isEmpty()) {

            text.append(organizationName);
        }

        if (serviceName != null
                && !serviceName.trim().isEmpty()) {

            if (text.length() > 0) {
                text.append(" • ");
            }

            text.append(serviceName);
        }

        if (text.length() > 0) {
            tvServiceName.setText(text.toString());
        } else {
            tvServiceName.setText("Queue service");
        }
    }

    private void attachAllTokensListener() {

        if (allTokensReference == null
                || allTokensListenerAttached
                || !tokenOwnerVerified) {
            return;
        }

        allTokensListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                if (!tokenOwnerVerified
                        || queueId == null
                        || currentTokenNumber == null) {
                    return;
                }

                if (isServing(currentStatus)
                        || isCompleted(currentStatus)
                        || isCancelled(currentStatus)) {

                    currentPeopleAhead = 0;
                    currentWaitTime = 0;
                    updatePositionDisplay();
                    return;
                }

                long myNumber = extractTokenNumber(
                        currentTokenNumber
                );

                if (myNumber < 0) {
                    return;
                }

                long peopleAhead = 0;

                for (DataSnapshot tokenSnapshot
                        : snapshot.getChildren()) {

                    String otherTokenId = tokenSnapshot.getKey();

                    if (otherTokenId == null
                            || otherTokenId.equals(tokenId)) {
                        continue;
                    }

                    String otherQueueId = getStringValue(
                            tokenSnapshot,
                            "queueId"
                    );

                    if (!queueId.equals(otherQueueId)) {
                        continue;
                    }

                    String otherStatus = getStringValue(
                            tokenSnapshot,
                            "status"
                    );

                    if (!isActiveWaitingStatus(otherStatus)) {
                        continue;
                    }

                    String otherNumber = getStringValue(
                            tokenSnapshot,
                            "tokenNumber"
                    );

                    long otherNumericNumber =
                            extractTokenNumber(otherNumber);

                    if (otherNumericNumber >= 0
                            && otherNumericNumber < myNumber) {

                        peopleAhead++;
                    }
                }

                currentPeopleAhead = peopleAhead;
                currentWaitTime = peopleAhead * 5;

                updatePositionDisplay();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                tvPeopleAhead.setText("Position unavailable");

                tvWaitTime.setText("Try again later");
            }
        };

        allTokensReference.addValueEventListener(allTokensListener);
        allTokensListenerAttached = true;
    }

    private boolean isActiveWaitingStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private long extractTokenNumber(String tokenNumber) {

        if (tokenNumber == null) {
            return -1;
        }

        StringBuilder digits = new StringBuilder();

        for (int i = 0; i < tokenNumber.length(); i++) {

            char character = tokenNumber.charAt(i);

            if (Character.isDigit(character)) {
                digits.append(character);
            }
        }

        if (digits.length() == 0) {
            return -1;
        }

        try {
            return Long.parseLong(digits.toString());
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void updatePositionDisplay() {

        if (currentPeopleAhead < 0) {
            return;
        }

        if (isCancelled(currentStatus)) {

            tvPeopleAhead.setText("—");
            tvWaitTime.setText("—");
            return;
        }

        tvPeopleAhead.setText(
                currentPeopleAhead + " people ahead"
        );

        tvWaitTime.setText(
                currentWaitTime + " min"
        );
    }

    private void updateProgress(String status) {

        int progress;

        if (isWaiting(status)) {
            progress = 20;
        } else if (status != null
                && status.equalsIgnoreCase("Next")) {
            progress = 70;
        } else if (isServing(status)) {
            progress = 90;
        } else if (isCompleted(status)) {
            progress = 100;
        } else {
            progress = 0;
        }

        progressQueue.setProgress(progress);
    }

    private void updateQueueStatus(String status) {

        if (status == null || status.trim().isEmpty()) {

            tvQueueStatus.setText("Status unavailable");

            tvNotificationMessage.setText(
                    "Your token status is being updated."
            );

            tvProgressStart.setText("Queue started");
            tvProgressEnd.setText("Your turn");

            return;
        }

        if (isWaiting(status)) {

            tvQueueStatus.setText("You're in the queue!");

            tvNotificationMessage.setText(
                    "Your token is active. Your position "
                            + "will update automatically."
            );

            tvProgressStart.setText("Waiting");
            tvProgressEnd.setText("Your turn");

        } else if (status.equalsIgnoreCase("Next")) {

            tvQueueStatus.setText("You're next!");

            tvNotificationMessage.setText(
                    "Please get ready. Your turn is approaching."
            );

            tvProgressStart.setText("Almost there");
            tvProgressEnd.setText("You're next");

        } else if (isServing(status)) {

            tvQueueStatus.setText("It's your turn!");

            tvNotificationMessage.setText(
                    "Please proceed to the service counter."
            );

            tvProgressStart.setText("Serving");
            tvProgressEnd.setText("Your turn");

        } else if (isCompleted(status)) {

            tvQueueStatus.setText("Service completed!");

            tvNotificationMessage.setText(
                    "Your queue session has been completed."
            );

            tvProgressStart.setText("Completed");
            tvProgressEnd.setText("Finished");

            progressQueue.setProgress(100);

        } else if (isCancelled(status)) {

            tvQueueStatus.setText("Queue cancelled");

            tvNotificationMessage.setText(
                    "This token is no longer active."
            );

            tvProgressStart.setText("Cancelled");
            tvProgressEnd.setText("Inactive");

            progressQueue.setProgress(0);

        } else {

            tvQueueStatus.setText("Queue status: " + status);

            tvNotificationMessage.setText(
                    "Your token status has been updated."
            );
        }
    }

    private boolean isWaiting(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending"));
    }

    private boolean isServing(String status) {

        return status != null
                && status.equalsIgnoreCase("Serving");
    }

    private boolean isCompleted(String status) {

        return status != null
                && (status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Completed"));
    }

    private boolean isCancelled(String status) {

        return status != null
                && (status.equalsIgnoreCase("Cancelled")
                || status.equalsIgnoreCase("Canceled"));
    }

    private String getStringValue(
            DataSnapshot snapshot,
            String key) {

        Object value = snapshot.child(key).getValue();

        if (value == null) {
            return null;
        }

        return String.valueOf(value);
    }

    private void detachListeners() {

        if (tokenReference != null
                && tokenListener != null
                && tokenListenerAttached) {

            tokenReference.removeEventListener(tokenListener);
        }

        if (allTokensReference != null
                && allTokensListener != null
                && allTokensListenerAttached) {

            allTokensReference.removeEventListener(
                    allTokensListener
            );
        }

        tokenListener = null;
        allTokensListener = null;

        tokenListenerAttached = false;
        allTokensListenerAttached = false;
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
        detachListeners();
        super.onStop();
    }
}