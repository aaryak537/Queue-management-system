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

import java.util.HashSet;
import java.util.Set;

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
    private DatabaseReference queueReference;

    private ValueEventListener tokenListener;
    private ValueEventListener queueListener;

    private String tokenId;
    private String queueId;
    private String currentTokenNumber;
    private String currentStatus;
    private String currentUserId;
    private String serviceName;

    private boolean tokenOwnerVerified;
    private boolean tokenListenerAttached;
    private boolean queueListenerAttached;

    private static final int MAX_LINKED_NODES = 5000;
    private static final long WAIT_TIME_PER_PERSON = 5L;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_token);

        initializeViews();

        auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showMessage("Please log in again.");
            finish();
            return;
        }

        currentUserId = user.getUid();
        tokenId = getIntent().getStringExtra("tokenId");
        queueId = getIntent().getStringExtra("queueId");

        if (isEmpty(tokenId)) {
            showMessage("Token information is missing.");
            finish();
            return;
        }

        DatabaseReference root = FirebaseDatabase.getInstance().getReference();
        tokenReference = root.child("Tokens").child(tokenId);

        setupClickListeners();
    }

    private void initializeViews() {
        tvQueueStatus = findViewById(R.id.tvQueueStatus);
        tvServiceName = findViewById(R.id.tvServiceName);
        tvTokenNumber = findViewById(R.id.tvTokenNumber);
        tvPeopleAhead = findViewById(R.id.tvPeopleAhead);
        tvWaitTime = findViewById(R.id.tvWaitTime);
        tvNotificationMessage = findViewById(R.id.tvNotificationMessage);

        tvNotificationMessage =
                findViewById(R.id.tvNotificationMessage);

        tvProgressStart = findViewById(R.id.tvProgressStart);
        tvProgressEnd = findViewById(R.id.tvProgressEnd);
        progressQueue = findViewById(R.id.progressQueue);
        btnViewQueueDetails = findViewById(R.id.btnViewQueueDetails);
        btnBack = findViewById(R.id.btnBack);

        tvTokenNumber.setText("—");
        tvPeopleAhead.setText("Loading position...");
        tvWaitTime.setText("Calculating...");
        progressQueue.setProgress(0);
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });

        btnViewQueueDetails.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        if (queueId == null || queueId.trim().isEmpty()) {
                            showMessage("Queue details unavailable.");
                            return;
                        }

                        Intent intent = new Intent(
                                TokenActivity.this,
                                QueueDetailsActivity.class
                        );

                Intent intent = new Intent(TokenActivity.this, QueueDetailsActivity.class);
                intent.putExtra("queueId", queueId);
                startActivity(intent);
            }
        });
    }

    // --------------------------------------------------
    // TOKEN LISTENER
    // --------------------------------------------------

    private void attachTokenListener() {

        if (tokenReference == null || tokenListener != null) {
            return;
        }

        tokenListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    tokenOwnerVerified = false;
                    tvQueueStatus.setText("Token not found");

                    tvNotificationMessage.setText(
                            "This token could not be found."
                    );

                    btnViewQueueDetails.setEnabled(false);
                    return;
                }

                FirebaseUser user = auth.getCurrentUser();

                if (user == null) {
                    finish();
                    return;
                }

                String ownerUid = getStringValue(snapshot, "userId");

                if (ownerUid == null
                        || !ownerUid.equals(user.getUid())) {

                    tokenOwnerVerified = false;
                    tvQueueStatus.setText("Access denied");
                    tvNotificationMessage.setText("This token does not belong to your account.");
                    btnViewQueueDetails.setEnabled(false);
                    return;
                }

                tokenOwnerVerified = true;
                currentTokenNumber = readString(snapshot, "tokenNumber");
                currentStatus = readString(snapshot, "status");
                queueId = readString(snapshot, "queueId");

                if (isEmpty(currentTokenNumber)) currentTokenNumber = "—";
                tvTokenNumber.setText(currentTokenNumber);

                String org = readString(snapshot, "organizationName", "queueName");
                serviceName = readString(snapshot, "serviceName", "service");
                updateServiceName(org, serviceName);
                updateStatusUi(currentStatus);

                if (queueReference == null && !isEmpty(queueId)) {
                    queueReference = FirebaseDatabase.getInstance()
                            .getReference("Queues").child(queueId);
                    attachQueueListener();
                }

                String savedQueueId =
                        getStringValue(snapshot, "queueId");

                if (savedQueueId == null || savedQueueId.trim().isEmpty()) {
                    showMessage("Queue information is missing.");
                    return;
                }

                queueId = savedQueueId;

                currentTokenNumber =
                        getStringValue(snapshot, "tokenNumber");

                currentStatus =
                        getStringValue(snapshot, "status");

                String serviceName =
                        getStringValue(snapshot, "serviceName");

                String organizationName =
                        getStringValue(snapshot, "organizationName");

                if (currentTokenNumber != null) {
                    tvTokenNumber.setText(currentTokenNumber);
                }

                updateServiceName(organizationName, serviceName);
                updateQueueStatus(currentStatus);
                updateProgress(currentStatus);

                btnViewQueueDetails.setEnabled(true);

                attachQueueListener();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                tvQueueStatus.setText("Unable to load token");

                tvNotificationMessage.setText(
                        "Please check your connection and try again."
                );

                showMessage(error.getMessage());
            }
        };

        tokenReference.addValueEventListener(tokenListener);
    }

    // --------------------------------------------------
    // LINKED-LIST QUEUE LISTENER
    // --------------------------------------------------

    private void attachQueueListener() {

        if (!tokenOwnerVerified
                || queueId == null
                || queueId.trim().isEmpty()) {
            return;
        }

        if (queueReference != null) {

            if (queueListener != null) {
                queueReference.removeEventListener(queueListener);
            }
        }

        queueReference = FirebaseDatabase.getInstance()
                .getReference("Queues")
                .child(queueId);

        queueListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot queueSnapshot) {

                if (!tokenOwnerVerified) {
                    return;
                }

                if (!queueSnapshot.exists()) {

                    tvPeopleAhead.setText("Unavailable");
                    tvWaitTime.setText("Unavailable");
                    return;
                }

                calculateLinkedListPosition(queueSnapshot);
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                tvPeopleAhead.setText("Position unavailable");
                tvWaitTime.setText("Try again later");
            }
        };

        queueReference.addValueEventListener(queueListener);
    }

    private void calculateLinkedListPosition(
            DataSnapshot queueSnapshot) {

        if (currentStatus == null) {
            return;
        }

        if (isCancelled(currentStatus)
                || isSkipped(currentStatus)) {

            tvPeopleAhead.setText("—");
            tvWaitTime.setText("—");
            return;
        }

        if (isCompleted(currentStatus)) {

            tvPeopleAhead.setText("0 people ahead");
            tvWaitTime.setText("0 min");
            return;
        }

        if (isServing(currentStatus)) {

            tvPeopleAhead.setText("0 people ahead");
            tvWaitTime.setText("Your turn");
            return;
        }

        DataSnapshot linkedTokens =
                queueSnapshot.child("linkedTokens");

        String currentNodeId =
                getStringValue(queueSnapshot, "headTokenId");

        if (currentNodeId == null || currentNodeId.trim().isEmpty()) {

            tvPeopleAhead.setText("Position unavailable");
            tvWaitTime.setText("Calculating...");
            return;
        }

        long peopleAhead = 0;

        boolean foundMyToken = false;
        boolean foundServingToken = false;

        int visitedNodes = 0;

        while (currentNodeId != null
                && !currentNodeId.trim().isEmpty()
                && visitedNodes < MAX_LINKED_NODES) {

            DataSnapshot node =
                    linkedTokens.child(currentNodeId);

            if (!node.exists()) {
                break;
            }

            visitedNodes++;

            String nodeStatus =
                    getStringValue(node, "status");

            if (isServing(nodeStatus)) {
                foundServingToken = true;
            }

            if (currentNodeId.equals(tokenId)) {
                foundMyToken = true;
                break;
            }

            if (isWaiting(nodeStatus) || isServing(nodeStatus)) {
                peopleAhead++;
            }

            currentNodeId =
                    getStringValue(node, "nextTokenId");
        }

        if (!foundMyToken) {

            tvPeopleAhead.setText("Position unavailable");
            tvWaitTime.setText("Refreshing...");
            return;
        }

        long estimatedWait = peopleAhead * WAIT_TIME_PER_PERSON;

        tvPeopleAhead.setText(
                peopleAhead + " people ahead"
        );

        if (peopleAhead == 0 && foundServingToken) {

            tvWaitTime.setText("You're next");

        } else {

            tvWaitTime.setText(
                    estimatedWait + " min"
            );
        }
    }

    // --------------------------------------------------
    // DISPLAY DETAILS
    // --------------------------------------------------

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

        if (text.length() == 0) {
            text.append("Queue service");
        }

        tvServiceName.setText(text.toString());
    }

    private void updateQueueStatus(String status) {

        if (status == null) {
            tvQueueStatus.setText("Status unavailable");
            tvNotificationMessage.setText(
                    "Your token status is being updated."
            );
            return;
        }

        if (isWaiting(status)) {
            tvQueueStatus.setText("You're in the queue!");
            tvNotificationMessage.setText("Your token is active. Your position updates automatically.");
            tvProgressStart.setText("Waiting");
            tvProgressEnd.setText("Your turn");
            progressQueue.setProgress(20);
        } else if ("Next".equalsIgnoreCase(status)) {

            tvNotificationMessage.setText(
                    "Your token is active. Your position updates automatically."
            );

            tvProgressStart.setText("Waiting");
            tvProgressEnd.setText("Your turn");

        } else if ("Next".equalsIgnoreCase(status)) {

            tvQueueStatus.setText("You're next!");
            tvNotificationMessage.setText("Please get ready. Your turn is approaching.");
            tvProgressStart.setText("Almost there");
            tvProgressEnd.setText("You're next");
            progressQueue.setProgress(70);
        } else if (isServing(status)) {
            tvQueueStatus.setText("It's your turn!");
            tvNotificationMessage.setText("Please proceed to the service counter.");
            tvProgressStart.setText("Serving");
            tvProgressEnd.setText("Your turn");
            progressQueue.setProgress(90);
        } else if (isCompleted(status)) {
            tvQueueStatus.setText("Service completed!");
            tvNotificationMessage.setText("Your queue session has been completed.");
            tvProgressStart.setText("Completed");
            tvProgressEnd.setText("Finished");
            progressQueue.setProgress(100);

        } else if (isCancelled(status)) {
            tvQueueStatus.setText("Queue cancelled");
            tvNotificationMessage.setText("This token is no longer active.");
            tvProgressStart.setText("Cancelled");
            tvProgressEnd.setText("Inactive");
            progressQueue.setProgress(0);
        } else if ("Skipped".equalsIgnoreCase(status)) {
            tvQueueStatus.setText("Token skipped");
            tvNotificationMessage.setText("This token was skipped by the service desk.");
            tvProgressStart.setText("Skipped");
            tvProgressEnd.setText("Inactive");
            progressQueue.setProgress(0);

        } else if (isSkipped(status)) {

            tvQueueStatus.setText("Token skipped");

            tvNotificationMessage.setText(
                    "This token has been skipped by the administrator."
            );

            tvProgressStart.setText("Skipped");
            tvProgressEnd.setText("Inactive");

        } else {
            tvQueueStatus.setText("Queue status: " + status);
            tvNotificationMessage.setText("Your token status has been updated.");
        }
    }

    private void updateProgress(String status) {

        int progress = 0;

        if (isWaiting(status)) {
            progress = 20;
        } else if ("Next".equalsIgnoreCase(status)) {
            progress = 70;
        } else if (isServing(status)) {
            progress = 90;
        } else if (isCompleted(status)) {
            progress = 100;
        }

        progressQueue.setProgress(progress);
    }

    // --------------------------------------------------
    // STATUS HELPERS
    // --------------------------------------------------

    private boolean isWaiting(String status) {
        return status != null && ("Waiting".equalsIgnoreCase(status)
                || "Pending".equalsIgnoreCase(status));
    }

    private boolean isServing(String status) {
        return status != null && "Serving".equalsIgnoreCase(status);
    }

    private boolean isCompleted(String status) {

        return status != null
                && (status.equalsIgnoreCase("Completed")
                || status.equalsIgnoreCase("Served"));
    }

    private boolean isCancelled(String status) {
        return status != null && ("Cancelled".equalsIgnoreCase(status)
                || "Canceled".equalsIgnoreCase(status));
    }

    private boolean isSkipped(String status) {

        return status != null
                && status.equalsIgnoreCase("Skipped");
    }

    // --------------------------------------------------
    // DATA HELPER
    // --------------------------------------------------

    private String getStringValue(
            DataSnapshot snapshot,
            String key) {

    private String readString(DataSnapshot snapshot, String key) {
        Object value = snapshot.child(key).getValue();
        return value == null ? null : String.valueOf(value);
    }

    private String readString(DataSnapshot snapshot, String firstKey, String secondKey) {
        String value = readString(snapshot, firstKey);
        if (isEmpty(value)) {
            value = readString(snapshot, secondKey);
        }
        return value;
    }

    // --------------------------------------------------
    // LISTENER CLEANUP
    // --------------------------------------------------

    private void detachListeners() {

        if (tokenReference != null && tokenListener != null) {
            tokenReference.removeEventListener(tokenListener);
        }

        if (queueReference != null && queueListener != null) {
            queueReference.removeEventListener(queueListener);
        }
        tokenListener = null;
        queueListener = null;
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
