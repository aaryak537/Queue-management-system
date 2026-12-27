package com.example.flowq;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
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
import com.google.firebase.database.Query;
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class QueueDetailsActivity extends AppCompatActivity {

    private ImageButton btnBack;

    private TextView tvAhead;
    private TextView tvEta;
    private TextView tvQueueName;
    private TextView tvService;
    private TextView tvQueueStatus;
    private TextView tvCurrentlyServing;
    private TextView tvInsight;
    private TextView tvAheadLabel;

    private Button btnJoin;
    private Button btnLeave;

    private FirebaseAuth auth;

    private DatabaseReference rootRef;
    private DatabaseReference queueRef;
    private DatabaseReference tokensRef;
    private DatabaseReference userTokensRef;

    private Query queueTokensQuery;

    private ValueEventListener queueListener;
    private ValueEventListener tokensListener;
    private ValueEventListener userTokensListener;

    private String queueId;
    private String queueName;
    private String serviceName;
    private String category;
    private String location;

    private String currentTokenId;
    private String currentTokenNumber;

    private boolean queueOpen = false;
    private boolean joining = false;
    private boolean existingTokenLoaded = false;

    private int queueWaitingCount = 0;
    private int peopleAhead = 0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_details);

        initializeViews();

        auth = FirebaseAuth.getInstance();

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showMessage("Please login first.");
            finish();
            return;
        }

        queueId = getIntent().getStringExtra("queueId");
        queueName = getIntent().getStringExtra("queueName");
        serviceName = getIntent().getStringExtra("service");
        category = getIntent().getStringExtra("category");
        location = getIntent().getStringExtra("location");

        if (queueId == null || queueId.trim().isEmpty()) {
            showMessage("Queue information is missing.");
            finish();
            return;
        }

        if (queueName == null || queueName.trim().isEmpty()) {
            queueName = "FlowQ Queue";
        }

        if (serviceName == null || serviceName.trim().isEmpty()) {
            serviceName = "General Service";
        }

        rootRef = FirebaseDatabase.getInstance().getReference();

        queueRef = rootRef.child("Queues").child(queueId);
        tokensRef = rootRef.child("Tokens");
        userTokensRef = rootRef.child("UserTokens").child(user.getUid());

        tvQueueName.setText(queueName);
        tvService.setText(serviceName);

        tvAhead.setText("--");
        tvEta.setText("--");
        tvCurrentlyServing.setText("Loading queue...");

        setupClickListeners();

        loadQueueDetails();
        loadQueueTokens();
        findExistingToken();
    }

    private void initializeViews() {

        btnBack = findViewById(R.id.btnBack);

        tvAhead = findViewById(R.id.tvAhead);
        tvEta = findViewById(R.id.tvEta);

        tvQueueName = findViewById(R.id.tvQueueName);
        tvService = findViewById(R.id.tvService);
        tvQueueStatus = findViewById(R.id.tvQueueStatus);

        tvCurrentlyServing = findViewById(R.id.tvCurrentlyServing);
        tvInsight = findViewById(R.id.tvInsight);
        tvAheadLabel = findViewById(R.id.tvAheadLabel);

        btnJoin = findViewById(R.id.btnNotify);
        btnLeave = findViewById(R.id.btnLeave);

        btnLeave.setVisibility(View.GONE);
    }

    private void setupClickListeners() {

        btnBack.setOnClickListener(new View.OnClickListener() {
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
                    showJoinConfirmation();
                }
            }
        });

        btnLeave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                confirmLeaveQueue();
            }
        });
    }

    // -----------------------------------------
    // LOAD QUEUE INFORMATION
    // -----------------------------------------

    private void loadQueueDetails() {

        queueListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (!snapshot.exists()) {

                    queueOpen = false;

                    tvQueueStatus.setText("Queue unavailable");
                    tvInsight.setText("This queue is no longer available.");

                    updateJoinButton();
                    return;
                }

                String name = readString(
                        snapshot,
                        "name",
                        "queueName",
                        "shopName",
                        "hospitalName",
                        "organizationName"
                );

                String service = readString(
                        snapshot,
                        "service",
                        "serviceName"
                );

                String savedCategory = readString(
                        snapshot,
                        "category",
                        "type"
                );

                String savedLocation = readString(
                        snapshot,
                        "location",
                        "address"
                );

                if (name != null) {
                    queueName = name;
                    tvQueueName.setText(name);
                }

                if (service != null) {
                    serviceName = service;
                    tvService.setText(service);
                }

                if (savedCategory != null) {
                    category = savedCategory;
                }

                if (savedLocation != null) {
                    location = savedLocation;
                }

                queueOpen = isQueueOpen(snapshot);

                if (queueOpen) {
                    tvQueueStatus.setText("● Open for joining");
                    tvQueueStatus.setTextColor(0xFF18866D);
                } else {
                    tvQueueStatus.setText("● Paused / Closed");
                    tvQueueStatus.setTextColor(0xFFBE4B4B);
                }

                updateQueueInformation(snapshot);
                updateJoinButton();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showMessage("Unable to load queue: " + error.getMessage());
            }
        };

        queueRef.addValueEventListener(queueListener);
    }

    private boolean isQueueOpen(DataSnapshot snapshot) {

        String status = readString(snapshot, "status");

        if (status != null) {

            if (status.equalsIgnoreCase("paused")
                    || status.equalsIgnoreCase("closed")
                    || status.equalsIgnoreCase("inactive")) {
                return false;
            }

            if (status.equalsIgnoreCase("open")
                    || status.equalsIgnoreCase("active")) {
                return true;
            }
        }

        Boolean active = snapshot.child("isActive").getValue(Boolean.class);

        return active != null && active;
    }

    private void updateQueueInformation(DataSnapshot snapshot) {

        String description = readString(
                snapshot,
                "description",
                "details",
                "about"
        );

        String hours = readString(
                snapshot,
                "openingHours",
                "timings",
                "workingHours"
        );

        String phone = readString(
                snapshot,
                "phone",
                "phoneNumber",
                "contact"
        );

        StringBuilder information = new StringBuilder();

        appendInformation(information, "Category", category);
        appendInformation(information, "Location", location);
        appendInformation(information, "Opening hours", hours);
        appendInformation(information, "Contact", phone);

        if (description != null) {

            if (information.length() > 0) {
                information.append("\n\n");
            }

            information.append(description);
        }

        if (information.length() == 0) {
            information.append(
                    "Additional queue information has not been provided."
            );
        }

        tvInsight.setText(information.toString());
    }

    private void appendInformation(
            StringBuilder builder,
            String label,
            String value) {

        if (value == null || value.trim().isEmpty()) {
            return;
        }

        if (builder.length() > 0) {
            builder.append("\n");
        }

        builder.append(label).append(": ").append(value);
    }

    // -----------------------------------------
    // LIVE QUEUE INFORMATION
    // -----------------------------------------

    private void loadQueueTokens() {

        queueTokensQuery = tokensRef
                .orderByChild("queueId")
                .equalTo(queueId);

        tokensListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                queueWaitingCount = 0;

                String servingNumber = null;

                for (DataSnapshot token : snapshot.getChildren()) {

                    String status = readString(token, "status");

                    if (isWaitingStatus(status)) {
                        queueWaitingCount++;
                    }

                    if (isServing(status)) {
                        servingNumber = readString(token, "tokenNumber");
                    }
                }

                if (servingNumber == null) {
                    tvCurrentlyServing.setText(
                            "Currently serving: None"
                    );
                } else {
                    tvCurrentlyServing.setText(
                            "Currently serving: " + servingNumber
                    );
                }

                if (currentTokenId == null) {

                    tvAheadLabel.setText("People waiting");

                    tvAhead.setText(
                            String.valueOf(queueWaitingCount)
                    );

                    tvEta.setText(
                            (queueWaitingCount * 5) + " min"
                    );

                } else {

                    updateJoinedPosition(snapshot);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                tvAhead.setText("--");
                tvEta.setText("--");
            }
        };

        queueTokensQuery.addValueEventListener(tokensListener);
    }

    private void updateJoinedPosition(DataSnapshot snapshot) {

        if (currentTokenId == null) {
            return;
        }

        DataSnapshot myToken = snapshot.child(currentTokenId);

        if (!myToken.exists()) {
            return;
        }

        String myStatus = readString(myToken, "status");

        long myCreatedAt = readLong(
                myToken,
                "createdAt",
                "timestamp"
        );

        peopleAhead = 0;

        if (!isServing(myStatus) && !isFinalStatus(myStatus)) {

            for (DataSnapshot token : snapshot.getChildren()) {

                if (currentTokenId.equals(token.getKey())) {
                    continue;
                }

                String status = readString(token, "status");

                long createdAt = readLong(
                        token,
                        "createdAt",
                        "timestamp"
                );

                if ((isWaitingStatus(status) || isServing(status))
                        && createdAt > 0
                        && (myCreatedAt <= 0 || createdAt < myCreatedAt)) {

                    peopleAhead++;
                }
            }
        }

        tvAheadLabel.setText("People ahead");
        tvAhead.setText(String.valueOf(peopleAhead));
        tvEta.setText((peopleAhead * 5) + " min");
    }

    // -----------------------------------------
    // CHECK EXISTING CUSTOMER TOKEN
    // -----------------------------------------

    private void findExistingToken() {

        userTokensListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                existingTokenLoaded = true;

                DataSnapshot latestToken = null;
                long latestTime = Long.MIN_VALUE;

                for (DataSnapshot item : snapshot.getChildren()) {

                    String savedQueueId = readString(item, "queueId");
                    String status = readString(item, "status");

                    if (queueId.equals(savedQueueId)
                            && isQueueActiveToken(status)) {

                        long createdAt = readLong(
                                item,
                                "createdAt",
                                "timestamp"
                        );

                        if (latestToken == null || createdAt > latestTime) {
                            latestToken = item;
                            latestTime = createdAt;
                        }
                    }
                }

                if (latestToken != null) {

                    currentTokenId = latestToken.getKey();

                    currentTokenNumber = readString(
                            latestToken,
                            "tokenNumber"
                    );

                    showJoinedState();

                } else {

                    currentTokenId = null;
                    currentTokenNumber = null;

                    btnLeave.setVisibility(View.GONE);

                    updateJoinButton();
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                existingTokenLoaded = true;
                updateJoinButton();

                showMessage(
                        "Unable to check your existing token: "
                                + error.getMessage()
                );
            }
        };

        userTokensRef.addValueEventListener(userTokensListener);
    }

    // -----------------------------------------
    // JOIN CONFIRMATION
    // -----------------------------------------

    private void showJoinConfirmation() {

        if (!existingTokenLoaded) {
            showMessage("Checking your current token. Please wait.");
            return;
        }

        if (!queueOpen) {
            showMessage("This queue is currently paused or closed.");
            return;
        }

        String message =
                "Queue: " + queueName
                        + "\nService: " + serviceName
                        + "\nPeople waiting: " + queueWaitingCount
                        + "\nEstimated wait: "
                        + (queueWaitingCount * 5)
                        + " minutes."
                        + "\n\nDo you want to join this queue?";

        new AlertDialog.Builder(this)
                .setTitle("Confirm Joining")
                .setMessage(message)
                .setNegativeButton("Review Details", null)
                .setPositiveButton(
                        "Join Queue",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(
                                    DialogInterface dialog,
                                    int which) {
                                joinQueue();
                            }
                        }
                )
                .show();
    }

    // -----------------------------------------
    // GENERATE TOKEN
    // -----------------------------------------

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
            showMessage("This queue is currently paused or closed.");
            return;
        }

        joining = true;

        btnJoin.setEnabled(false);
        btnJoin.setText("Generating token...");

        final String uid = user.getUid();

        String customerName = user.getDisplayName();

        if (customerName == null || customerName.trim().isEmpty()) {
            customerName = "Customer";
        }

        final String finalCustomerName = customerName;

        queueRef.child("lastTokenNumber").runTransaction(
                new Transaction.Handler() {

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

                        if (error != null || !committed || snapshot == null) {

                            resetJoinButton();

                            showMessage(
                                    "Unable to generate token. "
                                            + (error == null
                                            ? ""
                                            : error.getMessage())
                            );

                            return;
                        }

                        Long number = snapshot.getValue(Long.class);

                        if (number == null) {
                            resetJoinButton();
                            showMessage("Unable to read token number.");
                            return;
                        }

                        createToken(
                                uid,
                                finalCustomerName,
                                number
                        );
                    }
                }
        );
    }

    private void createToken(
            final String uid,
            String customerName,
            long number) {

        final String tokenId = tokensRef.push().getKey();

        if (tokenId == null) {
            resetJoinButton();
            showMessage("Unable to generate token ID.");
            return;
        }

        final long now = System.currentTimeMillis();

        final String tokenNumber = "A" + number;

        Map<String, Object> token = new HashMap<String, Object>();

        token.put("tokenId", tokenId);
        token.put("queueId", queueId);
        token.put("userId", uid);
        token.put("customerName", customerName);
        token.put("tokenNumber", tokenNumber);

        token.put("serviceName", serviceName);
        token.put("organizationName", queueName);
        token.put("queueName", queueName);

        token.put("category", category == null ? "Other" : category);
        token.put("location", location == null ? "" : location);

        token.put("status", "Waiting");
        token.put("createdAt", now);
        token.put("timestamp", now);

        token.put("peopleAhead", queueWaitingCount);
        token.put("estimatedWaitMinutes", queueWaitingCount * 5);

        Map<String, Object> userToken = new HashMap<String, Object>();

        userToken.put("tokenId", tokenId);
        userToken.put("userId", uid);
        userToken.put("queueId", queueId);
        userToken.put("serviceId", queueId);

        userToken.put("tokenNumber", tokenNumber);
        userToken.put("customerName", customerName);

        userToken.put("shopName", queueName);
        userToken.put("organizationName", queueName);
        userToken.put("queueName", queueName);

        userToken.put("serviceName", serviceName);

        userToken.put("category", category == null ? "Other" : category);
        userToken.put("location", location == null ? "" : location);

        userToken.put("status", "Waiting");
        userToken.put("createdAt", now);
        userToken.put("timestamp", now);

        userToken.put("peopleAhead", queueWaitingCount);
        userToken.put("estimatedWaitMinutes", queueWaitingCount * 5);

        Map<String, Object> updates = new HashMap<String, Object>();

        updates.put("/Tokens/" + tokenId, token);
        updates.put("/UserTokens/" + uid + "/" + tokenId, userToken);

        rootRef.updateChildren(updates).addOnCompleteListener(
                new OnCompleteListener<Void>() {

                    @Override
                    public void onComplete(@NonNull Task<Void> task) {

                        joining = false;

                        if (!task.isSuccessful()) {

                            resetJoinButton();

                            String errorMessage = "Unable to join queue.";

                            if (task.getException() != null) {
                                errorMessage += " "
                                        + task.getException().getMessage();
                            }

                            showMessage(errorMessage);
                            return;
                        }

                        currentTokenId = tokenId;
                        currentTokenNumber = tokenNumber;

                        showJoinedState();

                        QueueHelper.sendNotification(
                                uid,
                                "Queue joined",
                                "Your token " + tokenNumber + " has been created.",
                                "Queue"
                        );

                        showMessage(
                                "Successfully joined! Your token is "
                                        + tokenNumber
                        );

                        openMyToken();
                    }
                }
        );
    }

    // -----------------------------------------
    // TOKEN SCREEN NAVIGATION
    // -----------------------------------------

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

    // -----------------------------------------
    // LEAVE QUEUE
    // -----------------------------------------

    private void confirmLeaveQueue() {

        new AlertDialog.Builder(this)
                .setTitle("Leave Queue?")
                .setMessage(
                        "Your token will be cancelled and you will lose your place."
                )
                .setNegativeButton("Keep My Place", null)
                .setPositiveButton(
                        "Leave Queue",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(
                                    DialogInterface dialog,
                                    int which) {
                                leaveQueue();
                            }
                        }
                )
                .show();
    }

    private void leaveQueue() {

        FirebaseUser user = auth.getCurrentUser();

        if (currentTokenId == null || user == null) {
            return;
        }

        final String uid = user.getUid();
        final String tokenId = currentTokenId;
        final long now = System.currentTimeMillis();

        Map<String, Object> updates = new HashMap<String, Object>();

        updates.put("/Tokens/" + tokenId + "/status", "Cancelled");

        updates.put(
                "/UserTokens/" + uid + "/" + tokenId + "/status",
                "Cancelled"
        );

        updates.put("/Tokens/" + tokenId + "/cancelledAt", now);

        updates.put(
                "/UserTokens/" + uid + "/" + tokenId + "/cancelledAt",
                now
        );

        btnLeave.setEnabled(false);

        rootRef.updateChildren(updates).addOnCompleteListener(
                new OnCompleteListener<Void>() {

                    @Override
                    public void onComplete(@NonNull Task<Void> task) {

                        btnLeave.setEnabled(true);

                        if (!task.isSuccessful()) {
                            showMessage("Unable to leave queue.");
                            return;
                        }

                        QueueHelper.sendNotification(
                                uid,
                                "Queue left",
                                "You have left " + queueName + ".",
                                "Queue"
                        );

                        currentTokenId = null;
                        currentTokenNumber = null;

                        btnLeave.setVisibility(View.GONE);

                        updateJoinButton();

                        showMessage("You left the queue.");
                    }
                }
        );
    }

    // -----------------------------------------
    // HELPERS
    // -----------------------------------------

    private boolean isQueueActiveToken(String status) {
        return isWaitingStatus(status) || isServing(status);
    }

    private boolean isWaitingStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private boolean isServing(String status) {
        return status != null && status.equalsIgnoreCase("Serving");
    }

    private boolean isFinalStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Completed")
                || status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Cancelled")
                || status.equalsIgnoreCase("Canceled")
                || status.equalsIgnoreCase("Skipped"));
    }

    private void updateJoinButton() {

        if (currentTokenId != null) {
            showJoinedState();
            return;
        }

        if (!existingTokenLoaded) {
            btnJoin.setEnabled(false);
            btnJoin.setText("Checking token...");
            return;
        }

        btnJoin.setEnabled(queueOpen);

        btnJoin.setText(
                queueOpen ? "Join Queue" : "Queue Paused"
        );
    }

    private void resetJoinButton() {
        joining = false;
        updateJoinButton();
    }

    private String readString(
            DataSnapshot snapshot,
            String... keys) {

        for (String key : keys) {

            Object value = snapshot.child(key).getValue();

            if (value != null) {

                String result = String.valueOf(value).trim();

                if (!result.isEmpty()) {
                    return result;
                }
            }
        }

        return null;
    }

    private long readLong(
            DataSnapshot snapshot,
            String... keys) {

        for (String key : keys) {

            Object value = snapshot.child(key).getValue();

            if (value instanceof Number) {
                return ((Number) value).longValue();
            }
        }

        return 0L;
    }

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (queueRef != null && queueListener != null) {
            queueRef.removeEventListener(queueListener);
        }

        if (queueTokensQuery != null && tokensListener != null) {
            queueTokensQuery.removeEventListener(tokensListener);
        }

        if (userTokensRef != null && userTokensListener != null) {
            userTokensRef.removeEventListener(userTokensListener);
        }
    }
}