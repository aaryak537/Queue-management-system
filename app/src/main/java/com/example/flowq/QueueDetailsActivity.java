package com.example.flowq;

import android.app.AlertDialog;
import android.content.DialogInterface;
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
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.FirebaseFunctionsException;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.functions.HttpsCallableResult;

import java.util.HashMap;
import java.util.Map;

public class QueueDetailsActivity extends AppCompatActivity {

    private TextView tvBack;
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
    private FirebaseFunctions functions;

    private DatabaseReference rootRef;
    private DatabaseReference queueRef;
    private DatabaseReference userTokensRef;

    private ValueEventListener queueListener;
    private ValueEventListener userTokensListener;

    private DataSnapshot latestQueueSnapshot;

    private String queueId;
    private String queueName;
    private String serviceName;
    private String category;
    private String location;

    private String currentTokenId;
    private String currentTokenNumber;
    private String currentTokenStatus;

    private boolean queueOpen = false;
    private boolean joining = false;
    private boolean leaving = false;
    private boolean existingTokenLoaded = false;

    private int queueWaitingCount = 0;
    private int peopleAhead = 0;

    private long estimatedWaitMinutes = 0;

    private static final long WAIT_TIME_PER_PERSON = 5L;
    private static final int MAX_LINKED_NODES = 5000;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_queue_details);

        initializeViews();

        auth = FirebaseAuth.getInstance();
        functions = FirebaseFunctions.getInstance();

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showMessage("Please login first.");
            finish();
            return;
        }

        rootRef = FirebaseDatabase.getInstance().getReference();

        queueId = getIntent().getStringExtra("queueId");
        queueName = getIntent().getStringExtra("queueName");
        serviceName = getIntent().getStringExtra("service");
        category = getIntent().getStringExtra("category");
        location = getIntent().getStringExtra("location");

        if (queueId == null || queueId.trim().isEmpty()) {
            showMessage("Queue information missing.");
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

        userTokensRef = rootRef
                .child("UserTokens")
                .child(user.getUid());

        tvQueueName.setText(queueName);
        tvService.setText(serviceName);

        setupClickListeners();

        loadQueueDetails();
        findExistingToken();
    }

    // --------------------------------------------------
    // INITIALIZATION
    // --------------------------------------------------

    private void initializeViews() {

        tvBack = findViewById(R.id.btnBack);
        tvAhead = findViewById(R.id.tvAhead);
        tvEta = findViewById(R.id.tvEta);

        tvQueueName = findViewById(R.id.tvQueueName);
        tvService = findViewById(R.id.tvService);

        tvQueueStatus = findViewById(R.id.tvQueueStatus);

        tvCurrentlyServing =
                findViewById(R.id.tvCurrentlyServing);

        tvInsight = findViewById(R.id.tvInsight);

        tvAheadLabel = findViewById(R.id.tvAheadLabel);

        btnJoin = findViewById(R.id.btnNotify);
        btnLeave = findViewById(R.id.btnLeave);

        tvAhead.setText("--");
        tvEta.setText("--");

        btnLeave.setVisibility(View.GONE);
    }

    private void setupClickListeners() {

        tvBack.setOnClickListener(new View.OnClickListener() {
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

    // --------------------------------------------------
    // QUEUE DETAILS
    // --------------------------------------------------

    private void loadQueueDetails() {

        queueListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                latestQueueSnapshot = snapshot;

                if (!snapshot.exists()) {

                    queueOpen = false;

                    tvQueueStatus.setText("Queue unavailable");

                    btnJoin.setEnabled(false);
                    btnJoin.setText("Queue unavailable");

                    tvCurrentlyServing.setText(
                            "Currently serving: None"
                    );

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

                updateLinkedListInformation(snapshot);

                updateJoinButton();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                showMessage(
                        "Unable to load queue: "
                                + error.getMessage()
                );
            }
        };

        queueRef.addValueEventListener(queueListener);
    }

    private boolean isQueueOpen(DataSnapshot snapshot) {

        Boolean active = snapshot
                .child("isActive")
                .getValue(Boolean.class);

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

        return active != null && active;
    }

    private void updateQueueInformation(
            DataSnapshot snapshot) {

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

        StringBuilder information = new StringBuilder();

        if (category != null) {

            information.append("Category: ")
                    .append(category);
        }

        if (location != null) {

            if (information.length() > 0) {
                information.append("\n");
            }

            information.append("Location: ")
                    .append(location);
        }

        if (description != null) {

            if (information.length() > 0) {
                information.append("\n\n");
            }

            information.append(description);
        }

        if (hours != null) {

            if (information.length() > 0) {
                information.append("\n");
            }

            information.append("Hours: ")
                    .append(hours);
        }

        if (information.length() == 0) {

            information.append(
                    "Live queue information will appear here."
            );
        }

        tvInsight.setText(information.toString());
    }

    // --------------------------------------------------
    // LINKED LIST QUEUE CALCULATION
    // --------------------------------------------------

    private void updateLinkedListInformation(
            DataSnapshot queueSnapshot) {

        DataSnapshot linkedTokens =
                queueSnapshot.child("linkedTokens");

        String headTokenId = readString(
                queueSnapshot,
                "headTokenId"
        );

        queueWaitingCount = 0;
        peopleAhead = 0;

        String servingNumber = null;

        boolean myTokenFound = false;

        String currentNodeId = headTokenId;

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

            String status = readString(node, "status");

            String tokenNumber = readString(
                    node,
                    "tokenNumber"
            );

            if (isServing(status)) {

                servingNumber = tokenNumber;
            }

            if (isWaitingStatus(status)) {

                queueWaitingCount++;

                if (currentTokenId != null) {

                    if (currentTokenId.equals(currentNodeId)) {

                        myTokenFound = true;

                    } else if (!myTokenFound) {

                        peopleAhead++;
                    }
                }
            }

            if (isServing(status)
                    && currentTokenId != null
                    && currentTokenId.equals(currentNodeId)) {

                myTokenFound = true;
                peopleAhead = 0;
            }

            currentNodeId = readString(
                    node,
                    "nextTokenId"
            );
        }

        if (servingNumber == null
                || servingNumber.trim().isEmpty()) {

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

            estimatedWaitMinutes =
                    queueWaitingCount * WAIT_TIME_PER_PERSON;

        } else {

            if (!myTokenFound) {

                peopleAhead = 0;

                if (isFinalStatus(currentTokenStatus)) {

                    tvAheadLabel.setText("Queue position");

                    tvAhead.setText("--");
                    tvEta.setText("--");

                    return;
                }
            }

            tvAheadLabel.setText("People ahead");

            tvAhead.setText(
                    String.valueOf(peopleAhead)
            );

            estimatedWaitMinutes =
                    peopleAhead * WAIT_TIME_PER_PERSON;
        }

        tvEta.setText(
                estimatedWaitMinutes + " min"
        );
    }

    // --------------------------------------------------
    // EXISTING TOKEN
    // --------------------------------------------------

    private void findExistingToken() {

        userTokensListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                existingTokenLoaded = true;

                DataSnapshot latestToken = null;

                long latestTime = Long.MIN_VALUE;

                for (DataSnapshot item : snapshot.getChildren()) {

                    String savedQueueId = readString(
                            item,
                            "queueId"
                    );

                    String status = readString(
                            item,
                            "status"
                    );

                    if (queueId.equals(savedQueueId)
                            && isQueueActiveToken(status)) {

                        long createdAt = readLong(
                                item,
                                "createdAt",
                                "timestamp"
                        );

                        if (latestToken == null
                                || createdAt > latestTime) {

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

                    currentTokenStatus = readString(
                            latestToken,
                            "status"
                    );

                    tvQueueStatus.setText(
                            "Your token status: "
                                    + currentTokenStatus
                    );

                    showJoinedState();

                } else {

                    currentTokenId = null;
                    currentTokenNumber = null;
                    currentTokenStatus = null;

                    btnLeave.setVisibility(View.GONE);

                    updateJoinButton();
                }

                if (latestQueueSnapshot != null) {

                    updateLinkedListInformation(
                            latestQueueSnapshot
                    );
                }
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                existingTokenLoaded = true;

                updateJoinButton();

                showMessage(
                        "Unable to check your token: "
                                + error.getMessage()
                );
            }
        };

        userTokensRef.addValueEventListener(
                userTokensListener
        );
    }

    // --------------------------------------------------
    // JOIN QUEUE CONFIRMATION
    // --------------------------------------------------

    private void showJoinConfirmation() {

        if (!existingTokenLoaded) {

            showMessage(
                    "Checking your current token. Please wait."
            );

            return;
        }

        if (!queueOpen) {

            showMessage(
                    "This queue is currently paused or closed."
            );

            return;
        }

        String message =
                "Join " + queueName + "?\n\n"
                        + "Service: " + serviceName + "\n"
                        + "People waiting: " + queueWaitingCount
                        + "\nEstimated wait: "
                        + (queueWaitingCount * WAIT_TIME_PER_PERSON)
                        + " minutes.";

        new AlertDialog.Builder(this)
                .setTitle("Confirm Joining")
                .setMessage(message)
                .setNegativeButton(
                        "Cancel",
                        null
                )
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

    // --------------------------------------------------
    // SECURE JOIN THROUGH FIREBASE CLOUD FUNCTION
    // --------------------------------------------------

    private void joinQueue() {

        if (joining || currentTokenId != null) {
            return;
        }

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {

            showMessage("Please login again.");
            finish();

            return;
        }

        if (!queueOpen) {

            showMessage(
                    "This queue is currently paused."
            );

            return;
        }

        joining = true;

        btnJoin.setEnabled(false);
        btnJoin.setText("Generating token...");

        Map<String, Object> payload =
                new HashMap<String, Object>();

        payload.put("queueId", queueId);

        // These are descriptive fields only.
        // The backend must verify the queue and user itself.
        payload.put("queueName", queueName);
        payload.put("serviceName", serviceName);

        functions
                .getHttpsCallable("joinQueue")
                .call(payload)
                .addOnCompleteListener(
                        new OnCompleteListener<HttpsCallableResult>() {

                            @Override
                            public void onComplete(
                                    @NonNull Task<HttpsCallableResult> task) {

                                joining = false;

                                if (!task.isSuccessful()) {

                                    resetJoinButton();

                                    showMessage(
                                            getFunctionError(task.getException())
                                    );

                                    return;
                                }

                                Object response =
                                        task.getResult().getData();

                                if (!(response instanceof Map)) {

                                    resetJoinButton();

                                    showMessage(
                                            "Invalid response from queue server."
                                    );

                                    return;
                                }

                                Map<?, ?> result =
                                        (Map<?, ?>) response;

                                String tokenId = getMapString(
                                        result,
                                        "tokenId"
                                );

                                String tokenNumber = getMapString(
                                        result,
                                        "tokenNumber"
                                );

                                if (tokenId == null
                                        || tokenNumber == null) {

                                    resetJoinButton();

                                    showMessage(
                                            "The server did not return valid token details."
                                    );

                                    return;
                                }

                                currentTokenId = tokenId;
                                currentTokenNumber = tokenNumber;
                                currentTokenStatus = "Waiting";

                                showJoinedState();

                                if (latestQueueSnapshot != null) {

                                    updateLinkedListInformation(
                                            latestQueueSnapshot
                                    );
                                }

                                showMessage(
                                        "Successfully joined! Your token is "
                                                + tokenNumber
                                );

                                openMyToken();
                            }
                        }
                );
    }

    // --------------------------------------------------
    // OPEN TOKEN SCREEN
    // --------------------------------------------------

    private void showJoinedState() {

        btnJoin.setText("View My Token");

        btnJoin.setEnabled(true);

        btnLeave.setVisibility(View.VISIBLE);
        btnLeave.setEnabled(true);
    }

    private void openMyToken() {

        if (currentTokenId == null) {
            return;
        }

        Intent intent = new Intent(
                QueueDetailsActivity.this,
                TokenActivity.class
        );

        intent.putExtra(
                "tokenId",
                currentTokenId
        );

        intent.putExtra(
                "queueId",
                queueId
        );

        startActivity(intent);
    }

    // --------------------------------------------------
    // LEAVE QUEUE CONFIRMATION
    // --------------------------------------------------

    private void confirmLeaveQueue() {

        if (currentTokenId == null) {
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Leave Queue?")
                .setMessage(
                        "Your token will be cancelled and "
                                + "you will lose your place."
                )
                .setNegativeButton(
                        "Keep My Place",
                        null
                )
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

    // --------------------------------------------------
    // SECURE CANCELLATION THROUGH CLOUD FUNCTION
    // --------------------------------------------------

    private void leaveQueue() {

        if (leaving || currentTokenId == null) {
            return;
        }

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showMessage("Please login again.");
            return;
        }

        leaving = true;

        btnLeave.setEnabled(false);

        Map<String, Object> payload =
                new HashMap<String, Object>();

        payload.put("queueId", queueId);
        payload.put("tokenId", currentTokenId);

        functions
                .getHttpsCallable("cancelQueueToken")
                .call(payload)
                .addOnCompleteListener(
                        new OnCompleteListener<HttpsCallableResult>() {

                            @Override
                            public void onComplete(
                                    @NonNull Task<HttpsCallableResult> task) {

                                leaving = false;
                                btnLeave.setEnabled(true);

                                if (!task.isSuccessful()) {

                                    showMessage(
                                            getFunctionError(task.getException())
                                    );

                                    return;
                                }

                                showMessage(
                                        "You have left the queue."
                                );

                                currentTokenId = null;
                                currentTokenNumber = null;
                                currentTokenStatus = null;

                                btnLeave.setVisibility(View.GONE);

                                updateJoinButton();

                                if (latestQueueSnapshot != null) {

                                    updateLinkedListInformation(
                                            latestQueueSnapshot
                                    );
                                }
                            }
                        }
                );
    }

    // --------------------------------------------------
    // STATUS HELPERS
    // --------------------------------------------------

    private boolean isQueueActiveToken(String status) {

        return isWaitingStatus(status)
                || isServing(status);
    }

    private boolean isWaitingStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private boolean isServing(String status) {

        return status != null
                && status.equalsIgnoreCase("Serving");
    }

    private boolean isFinalStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Completed")
                || status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Cancelled")
                || status.equalsIgnoreCase("Skipped"));
    }

    // --------------------------------------------------
    // BUTTON STATE
    // --------------------------------------------------

    private void updateJoinButton() {

        if (currentTokenId != null) {

            showJoinedState();

            return;
        }

        if (joining) {

            btnJoin.setEnabled(false);
            btnJoin.setText("Generating token...");

            return;
        }

        if (!existingTokenLoaded) {

            btnJoin.setEnabled(false);
            btnJoin.setText("Checking token...");

            return;
        }

        btnJoin.setEnabled(queueOpen);

        btnJoin.setText(
                queueOpen
                        ? "Join Queue"
                        : "Queue Paused"
        );
    }

    private void resetJoinButton() {

        joining = false;

        updateJoinButton();
    }

    // --------------------------------------------------
    // DATA HELPERS
    // --------------------------------------------------

    private String readString(
            DataSnapshot snapshot,
            String... keys) {

        for (String key : keys) {

            Object value = snapshot.child(key).getValue();

            if (value != null) {

                String result =
                        String.valueOf(value).trim();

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

    private String getMapString(
            Map<?, ?> map,
            String key) {

        Object value = map.get(key);

        if (value == null) {
            return null;
        }

        return String.valueOf(value);
    }

    // --------------------------------------------------
    // FUNCTION ERROR HANDLING
    // --------------------------------------------------

    private String getFunctionError(Exception exception) {

        if (exception == null) {
            return "Something went wrong. Please try again.";
        }

        if (exception instanceof FirebaseFunctionsException) {

            FirebaseFunctionsException functionException =
                    (FirebaseFunctionsException) exception;

            Object details = functionException.getDetails();

            if (details instanceof Map) {

                Map<?, ?> errorDetails = (Map<?, ?>) details;

                String message = getMapString(
                        errorDetails,
                        "message"
                );

                if (message != null) {
                    return message;
                }
            }

            return functionException.getMessage() == null
                    ? "Queue operation failed."
                    : functionException.getMessage();
        }

        return exception.getMessage() == null
                ? "Queue operation failed."
                : exception.getMessage();
    }

    // --------------------------------------------------
    // MESSAGE
    // --------------------------------------------------

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

    // --------------------------------------------------
    // LISTENER CLEANUP
    // --------------------------------------------------

    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (queueRef != null && queueListener != null) {

            queueRef.removeEventListener(queueListener);
        }

        if (userTokensRef != null
                && userTokensListener != null) {

            userTokensRef.removeEventListener(
                    userTokensListener
            );
        }
    }
}