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

        if (!isEmpty(queueId)) {
            queueReference = root.child("Queues").child(queueId);
        }

        setupClickListeners();
    }

    private void initializeViews() {
        tvQueueStatus = findViewById(R.id.tvQueueStatus);
        tvServiceName = findViewById(R.id.tvServiceName);
        tvTokenNumber = findViewById(R.id.tvTokenNumber);
        tvPeopleAhead = findViewById(R.id.tvPeopleAhead);
        tvWaitTime = findViewById(R.id.tvWaitTime);
        tvNotificationMessage = findViewById(R.id.tvNotificationMessage);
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

        btnViewQueueDetails.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (isEmpty(queueId)) {
                    showMessage("Queue details are unavailable.");
                    return;
                }

                Intent intent = new Intent(TokenActivity.this, QueueDetailsActivity.class);
                intent.putExtra("queueId", queueId);
                startActivity(intent);
            }
        });
    }

    private void attachTokenListener() {
        if (tokenReference == null || tokenListenerAttached) return;

        tokenListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    tokenOwnerVerified = false;
                    tvQueueStatus.setText("Token not found");
                    tvNotificationMessage.setText("This token could not be found.");
                    btnViewQueueDetails.setEnabled(false);
                    return;
                }

                String owner = readString(snapshot, "userId");
                if (!currentUserId.equals(owner)) {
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

                btnViewQueueDetails.setEnabled(!isEmpty(queueId));
                if (queueReference != null) attachQueueListener();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                tvQueueStatus.setText("Unable to load token");
                tvNotificationMessage.setText(error.getMessage());
            }
        };

        tokenReference.addValueEventListener(tokenListener);
        tokenListenerAttached = true;
    }

    private void attachQueueListener() {
        if (queueReference == null || queueListenerAttached || !tokenOwnerVerified) return;

        queueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                if (!snapshot.exists()) {
                    tvPeopleAhead.setText("Position unavailable");
                    tvWaitTime.setText("Queue not found");
                    return;
                }
                renderLinkedListPosition(snapshot);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                tvPeopleAhead.setText("Position unavailable");
                tvWaitTime.setText("Try again later");
            }
        };

        queueReference.addValueEventListener(queueListener);
        queueListenerAttached = true;
    }

    private void renderLinkedListPosition(DataSnapshot queueSnapshot) {
        if (!tokenOwnerVerified) return;

        if (isServing(currentStatus)) {
            tvPeopleAhead.setText("It's your turn");
            tvWaitTime.setText("Now serving");
            return;
        }

        if (isFinal(currentStatus)) {
            tvPeopleAhead.setText("—");
            tvWaitTime.setText(currentStatus);
            return;
        }

        DataSnapshot nodes = queueSnapshot.child("linkedTokens");
        String cursorId = readString(queueSnapshot, "headTokenId");
        Set<String> visited = new HashSet<String>();

        long ahead = 0;
        boolean found = false;
        int safety = 0;

        while (!isEmpty(cursorId) && safety < 10000 && !visited.contains(cursorId)) {
            visited.add(cursorId);
            DataSnapshot node = nodes.child(cursorId);
            if (!node.exists()) break;

            String status = readString(node, "status");

            if (tokenId.equals(cursorId)) {
                found = true;
                break;
            }

            if (isQueuePositionStatus(status)) ahead++;

            cursorId = readString(node, "nextTokenId");
            safety++;
        }

        if (!found) {
            tvPeopleAhead.setText("Position unavailable");
            tvWaitTime.setText("Queue is updating");
            return;
        }

        tvPeopleAhead.setText(ahead + (ahead == 1 ? " person ahead" : " people ahead"));
        tvWaitTime.setText((ahead * 5L) + " min estimated");
    }

    private boolean isQueuePositionStatus(String status) {
        return status != null && ("Waiting".equalsIgnoreCase(status)
                || "Pending".equalsIgnoreCase(status)
                || "Next".equalsIgnoreCase(status)
                || "Serving".equalsIgnoreCase(status));
    }

    private void updateServiceName(String organization, String service) {
        StringBuilder value = new StringBuilder();
        if (!isEmpty(organization)) value.append(organization);
        if (!isEmpty(service)) {
            if (value.length() > 0) value.append(" • ");
            value.append(service);
        }
        tvServiceName.setText(value.length() == 0 ? "Queue service" : value.toString());
    }

    private void updateStatusUi(String status) {
        if (isEmpty(status)) {
            tvQueueStatus.setText("Status unavailable");
            tvNotificationMessage.setText("Your token status is being updated.");
            tvProgressStart.setText("Queue started");
            tvProgressEnd.setText("Your turn");
            progressQueue.setProgress(0);
            return;
        }

        if (isWaiting(status)) {
            tvQueueStatus.setText("You're in the queue!");
            tvNotificationMessage.setText("Your token is active. Your position updates automatically.");
            tvProgressStart.setText("Waiting");
            tvProgressEnd.setText("Your turn");
            progressQueue.setProgress(20);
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
        } else {
            tvQueueStatus.setText("Queue status: " + status);
            tvNotificationMessage.setText("Your token status has been updated.");
        }
    }

    private boolean isWaiting(String status) {
        return status != null && ("Waiting".equalsIgnoreCase(status)
                || "Pending".equalsIgnoreCase(status));
    }

    private boolean isServing(String status) {
        return status != null && "Serving".equalsIgnoreCase(status);
    }

    private boolean isCompleted(String status) {
        return status != null && ("Served".equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status));
    }

    private boolean isCancelled(String status) {
        return status != null && ("Cancelled".equalsIgnoreCase(status)
                || "Canceled".equalsIgnoreCase(status));
    }

    private boolean isFinal(String status) {
        return isCompleted(status) || isCancelled(status)
                || (status != null && "Skipped".equalsIgnoreCase(status));
    }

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

    private boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void detachListeners() {
        if (tokenReference != null && tokenListener != null && tokenListenerAttached) {
            tokenReference.removeEventListener(tokenListener);
        }
        if (queueReference != null && queueListener != null && queueListenerAttached) {
            queueReference.removeEventListener(queueListener);
        }
        tokenListener = null;
        queueListener = null;
        tokenListenerAttached = false;
        queueListenerAttached = false;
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
