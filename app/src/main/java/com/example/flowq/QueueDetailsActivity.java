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

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.functions.FirebaseFunctions;
import com.google.firebase.functions.HttpsCallableResult;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class QueueDetailsActivity extends AppCompatActivity {

    private View btnBack;
    private TextView tvToken;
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
    private DatabaseReference queueRef;
    private DatabaseReference userTokensRef;

    private ValueEventListener queueListener;
    private ValueEventListener userTokensListener;

    private String uid;
    private String queueId;
    private String queueName;
    private String serviceName;
    private String category;
    private String location;

    private String currentTokenId;
    private String currentTokenNumber;
    private String currentTokenStatus;

    private boolean queueOpen;
    private boolean joining;
    private boolean existingTokenLoaded;

    private DataSnapshot latestQueue;
    private int waitingCount;
    private int peopleAhead;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_details);

        initializeViews();

        auth = FirebaseAuth.getInstance();
        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showMessage("Please log in first.");
            finish();
            return;
        }

        uid = user.getUid();
        functions = FirebaseFunctions.getInstance();

        queueId = getIntent().getStringExtra("queueId");
        queueName = getIntent().getStringExtra("queueName");
        serviceName = getIntent().getStringExtra("service");
        category = getIntent().getStringExtra("category");
        location = getIntent().getStringExtra("location");

        if (isEmpty(queueId)) {
            showMessage("Queue information is missing.");
            finish();
            return;
        }

        if (isEmpty(queueName)) queueName = "FlowQ Queue";
        if (isEmpty(serviceName)) serviceName = "General Service";

        DatabaseReference root = FirebaseDatabase.getInstance().getReference();
        queueRef = root.child("Queues").child(queueId);
        userTokensRef = root.child("UserTokens").child(uid);

        tvQueueName.setText(queueName);
        tvService.setText(serviceName);

        setupClickListeners();
    }

    private void initializeViews() {
        btnBack = findViewById(R.id.btnBack);
        tvToken = findViewById(R.id.tvToken);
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

        tvToken.setText("—");
        tvAhead.setText("—");
        tvEta.setText("—");
        btnLeave.setVisibility(View.GONE);
        btnJoin.setEnabled(false);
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
                if (!isEmpty(currentTokenId)) {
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

    private void attachListeners() {
        if (queueRef != null && queueListener == null) {
            queueListener = new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    latestQueue = snapshot;
                    renderQueue(snapshot);
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    showMessage("Unable to load queue: " + error.getMessage());
                }
            };
            queueRef.addValueEventListener(queueListener);
        }

        if (userTokensRef != null && userTokensListener == null) {
            userTokensListener = new ValueEventListener() {
                @Override
                public void onDataChange(@NonNull DataSnapshot snapshot) {
                    existingTokenLoaded = true;
                    findMyActiveToken(snapshot);
                    if (latestQueue != null) {
                        renderLinkedList(latestQueue);
                    }
                    updateJoinButton();
                }

                @Override
                public void onCancelled(@NonNull DatabaseError error) {
                    existingTokenLoaded = true;
                    updateJoinButton();
                    showMessage("Unable to load your tokens: " + error.getMessage());
                }
            };
            userTokensRef.addValueEventListener(userTokensListener);
        }
    }

    private void renderQueue(DataSnapshot snapshot) {
        if (!snapshot.exists()) {
            queueOpen = false;
            tvQueueStatus.setText("Queue unavailable");
            tvCurrentlyServing.setText("Currently serving: None");
            btnJoin.setEnabled(false);
            btnJoin.setText("Queue unavailable");
            return;
        }

        String savedName = readString(snapshot, "name", "queueName", "shopName",
                "hospitalName", "organizationName");
        String savedService = readString(snapshot, "serviceName", "service");
        if (!isEmpty(savedName)) {
            queueName = savedName;
            tvQueueName.setText(savedName);
        }
        if (!isEmpty(savedService)) {
            serviceName = savedService;
            tvService.setText(savedService);
        }

        String savedCategory = readString(snapshot, "category", "type");
        String savedLocation = readString(snapshot, "location", "address");
        if (!isEmpty(savedCategory)) category = savedCategory;
        if (!isEmpty(savedLocation)) location = savedLocation;

        queueOpen = isQueueOpen(snapshot);
        if (queueOpen) {
            tvQueueStatus.setText("● Open for joining");
            tvQueueStatus.setTextColor(0xFF18866D);
        } else {
            tvQueueStatus.setText("● Paused / Closed");
            tvQueueStatus.setTextColor(0xFFBE4B4B);
        }

        updateInsight(snapshot);
        renderLinkedList(snapshot);
        updateJoinButton();
    }

    private boolean isQueueOpen(DataSnapshot snapshot) {
        String status = readString(snapshot, "status");
        if (!isEmpty(status)) {
            if ("paused".equalsIgnoreCase(status)
                    || "closed".equalsIgnoreCase(status)
                    || "inactive".equalsIgnoreCase(status)) {
                return false;
            }
            if ("open".equalsIgnoreCase(status)
                    || "active".equalsIgnoreCase(status)) {
                return true;
            }
        }
        Boolean active = snapshot.child("isActive").getValue(Boolean.class);
        return active != null && active;
    }

    private void updateInsight(DataSnapshot snapshot) {
        String description = readString(snapshot, "description", "details", "about");
        String hours = readString(snapshot, "openingHours", "timings", "workingHours");
        StringBuilder info = new StringBuilder();

        if (!isEmpty(category)) info.append("Category: ").append(category);
        if (!isEmpty(location)) {
            if (info.length() > 0) info.append("\n");
            info.append("Location: ").append(location);
        }
        if (!isEmpty(description)) {
            if (info.length() > 0) info.append("\n\n");
            info.append(description);
        }
        if (!isEmpty(hours)) {
            if (info.length() > 0) info.append("\n");
            info.append("Hours: ").append(hours);
        }
        if (info.length() == 0) {
            info.append("Live queue information will appear here.");
        }
        tvInsight.setText(info.toString());
    }

    /*
     * The linked list is the source of truth for live queue order.
     * headTokenId -> linkedTokens/{id}/nextTokenId -> next node.
     */
    private void renderLinkedList(DataSnapshot queueSnapshot) {
        DataSnapshot nodes = queueSnapshot.child("linkedTokens");
        String cursorId = readString(queueSnapshot, "headTokenId");
        Set<String> visited = new HashSet<String>();

        waitingCount = 0;
        peopleAhead = 0;
        String servingNumber = null;
        boolean foundMyToken = false;
        int safety = 0;

        while (!isEmpty(cursorId) && safety < 10000 && !visited.contains(cursorId)) {
            visited.add(cursorId);
            DataSnapshot node = nodes.child(cursorId);

            if (!node.exists()) break;

            String status = readString(node, "status");
            String number = readString(node, "tokenNumber");
            String nodeUserId = readString(node, "userId");

            if (isServing(status)) {
                servingNumber = number;
            } else if (isWaiting(status)) {
                waitingCount++;
                if (!isEmpty(currentTokenId) && currentTokenId.equals(cursorId)) {
                    foundMyToken = true;
                } else if (!isEmpty(currentTokenId) && !foundMyToken) {
                    peopleAhead++;
                }
            }

            if (!isEmpty(currentTokenId) && currentTokenId.equals(cursorId)) {
                foundMyToken = true;
            }

            cursorId = readString(node, "nextTokenId");
            safety++;
        }

        if (isEmpty(servingNumber)) {
            tvCurrentlyServing.setText("Currently serving: None");
        } else {
            tvCurrentlyServing.setText("Currently serving: " + servingNumber);
        }

        if (isEmpty(currentTokenId)) {
            tvAheadLabel.setText("People waiting");
            tvAhead.setText(String.valueOf(waitingCount));
            tvEta.setText((waitingCount * 5L) + " min");
        } else if (isServing(currentTokenStatus)) {
            tvAheadLabel.setText("Your position");
            tvAhead.setText("Now serving");
            tvEta.setText("It's your turn");
        } else if (isFinalStatus(currentTokenStatus)) {
            tvAheadLabel.setText("Token status");
            tvAhead.setText(currentTokenStatus);
            tvEta.setText("—");
        } else {
            tvAheadLabel.setText("People ahead");
            tvAhead.setText(String.valueOf(peopleAhead));
            tvEta.setText((peopleAhead * 5L) + " min");
        }
    }

    private void findMyActiveToken(DataSnapshot snapshot) {
        DataSnapshot selected = null;
        long newest = Long.MIN_VALUE;

        for (DataSnapshot child : snapshot.getChildren()) {
            String savedQueueId = readString(child, "queueId");
            String status = readString(child, "status");

            if (queueId.equals(savedQueueId) && isActiveStatus(status)) {
                long createdAt = readLong(child, "createdAt");
                if (selected == null || createdAt > newest) {
                    selected = child;
                    newest = createdAt;
                }
            }
        }

        if (selected == null) {
            currentTokenId = null;
            currentTokenNumber = null;
            currentTokenStatus = null;
            tvToken.setText("—");
            btnLeave.setVisibility(View.GONE);
            return;
        }

        currentTokenId = selected.getKey();
        currentTokenNumber = readString(selected, "tokenNumber");
        currentTokenStatus = readString(selected, "status");

        tvToken.setText(isEmpty(currentTokenNumber) ? "—" : currentTokenNumber);
        btnLeave.setVisibility(isCancellable(currentTokenStatus) ? View.VISIBLE : View.GONE);
        if (isServing(currentTokenStatus)) {
            tvQueueStatus.setText("Your token is being served");
        } else if (isFinalStatus(currentTokenStatus)) {
            tvQueueStatus.setText("Your token status: " + currentTokenStatus);
        }
    }

    private void showJoinConfirmation() {
        if (!existingTokenLoaded) {
            showMessage("Checking your current token. Please wait.");
            return;
        }
        if (!queueOpen) {
            showMessage("This queue is currently paused or closed.");
            return;
        }

        String message = "Join " + queueName + "?\n\n"
                + "Service: " + serviceName + "\n"
                + "People waiting: " + waitingCount + "\n"
                + "Estimated wait: " + (waitingCount * 5L) + " minutes.";

        new AlertDialog.Builder(this)
                .setTitle("Confirm Joining")
                .setMessage(message)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Join Queue", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        joinQueue();
                    }
                })
                .show();
    }

    private void joinQueue() {
        if (joining || !isEmpty(currentTokenId)) return;
        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }
        if (!queueOpen) {
            showMessage("This queue is currently paused.");
            return;
        }

        joining = true;
        btnJoin.setEnabled(false);
        btnJoin.setText("Generating token...");

        java.util.HashMap<String, Object> data = new java.util.HashMap<String, Object>();
        data.put("queueId", queueId);
        data.put("queueName", queueName);
        data.put("serviceName", serviceName);

        functions.getHttpsCallable("joinQueue")
                .call(data)
                .addOnCompleteListener(this, new OnCompleteListener<HttpsCallableResult>() {
                    @Override
                    public void onComplete(@NonNull Task<HttpsCallableResult> task) {
                        joining = false;
                        if (!task.isSuccessful()) {
                            btnJoin.setEnabled(queueOpen);
                            btnJoin.setText("Join Queue");
                            Exception error = task.getException();
                            showMessage(error == null ? "Unable to join queue." : error.getLocalizedMessage());
                            return;
                        }

                        Object result = task.getResult().getData();
                        if (!(result instanceof Map)) {
                            btnJoin.setEnabled(queueOpen);
                            btnJoin.setText("Join Queue");
                            showMessage("The server returned an invalid token response.");
                            return;
                        }

                        Map<?, ?> response = (Map<?, ?>) result;
                        String tokenId = asString(response.get("tokenId"));
                        String number = asString(response.get("tokenNumber"));

                        if (isEmpty(tokenId)) {
                            btnJoin.setEnabled(queueOpen);
                            btnJoin.setText("Join Queue");
                            showMessage("Token was created but its ID was not returned.");
                            return;
                        }

                        currentTokenId = tokenId;
                        currentTokenNumber = number;
                        currentTokenStatus = "Waiting";
                        tvToken.setText(isEmpty(number) ? "—" : number);
                        showJoinedState();
                        openMyToken();
                    }
                });
    }

    private void confirmLeaveQueue() {
        if (isEmpty(currentTokenId) || !isCancellable(currentTokenStatus)) {
            showMessage("This token can no longer be cancelled.");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Leave Queue?")
                .setMessage("Do you want to cancel token " + currentTokenNumber + "?")
                .setNegativeButton("Keep Token", null)
                .setPositiveButton("Leave Queue", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        cancelQueueToken();
                    }
                })
                .show();
    }

    private void cancelQueueToken() {
        btnLeave.setEnabled(false);

        java.util.HashMap<String, Object> data = new java.util.HashMap<String, Object>();
        data.put("queueId", queueId);
        data.put("tokenId", currentTokenId);

        functions.getHttpsCallable("cancelQueueToken")
                .call(data)
                .addOnCompleteListener(this, new OnCompleteListener<HttpsCallableResult>() {
                    @Override
                    public void onComplete(@NonNull Task<HttpsCallableResult> task) {
                        btnLeave.setEnabled(true);
                        if (!task.isSuccessful()) {
                            Exception error = task.getException();
                            showMessage(error == null ? "Unable to cancel token." : error.getLocalizedMessage());
                            return;
                        }
                        currentTokenStatus = "Cancelled";
                        btnLeave.setVisibility(View.GONE);
                        tvQueueStatus.setText("Your token has been cancelled");
                        tvAhead.setText("Cancelled");
                        tvEta.setText("—");
                        showMessage("You have left the queue.");
                    }
                });
    }

    private void showJoinedState() {
        btnJoin.setEnabled(true);
        btnJoin.setText("View My Token");
        btnLeave.setVisibility(isCancellable(currentTokenStatus) ? View.VISIBLE : View.GONE);
    }

    private void updateJoinButton() {
        if (!isEmpty(currentTokenId)) {
            showJoinedState();
            return;
        }
        if (!existingTokenLoaded) {
            btnJoin.setEnabled(false);
            btnJoin.setText("Checking token...");
            return;
        }
        btnJoin.setEnabled(queueOpen && !joining);
        btnJoin.setText(queueOpen ? "Join Queue" : "Queue Paused");
    }

    private void openMyToken() {
        if (isEmpty(currentTokenId)) return;
        Intent intent = new Intent(QueueDetailsActivity.this, TokenActivity.class);
        intent.putExtra("tokenId", currentTokenId);
        intent.putExtra("queueId", queueId);
        startActivity(intent);
    }

    private boolean isActiveStatus(String status) {
        return isWaiting(status) || isServing(status);
    }

    private boolean isCancellable(String status) {
        return isWaiting(status);
    }

    private boolean isWaiting(String status) {
        return status != null && ("Waiting".equalsIgnoreCase(status)
                || "Pending".equalsIgnoreCase(status) || "Next".equalsIgnoreCase(status));
    }

    private boolean isServing(String status) {
        return status != null && "Serving".equalsIgnoreCase(status);
    }

    private boolean isFinalStatus(String status) {
        return status != null && ("Served".equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status)
                || "Cancelled".equalsIgnoreCase(status)
                || "Skipped".equalsIgnoreCase(status));
    }

    private String readString(DataSnapshot snapshot, String... keys) {
        for (String key : keys) {
            Object value = snapshot.child(key).getValue();
            if (value != null) {
                String text = String.valueOf(value).trim();
                if (!text.isEmpty() && !"null".equalsIgnoreCase(text)) return text;
            }
        }
        return null;
    }

    private long readLong(DataSnapshot snapshot, String key) {
        Object value = snapshot.child(key).getValue();
        if (value instanceof Number) return ((Number) value).longValue();
        try {
            return value == null ? 0L : Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return 0L;
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onStart() {
        super.onStart();
        attachListeners();
    }

    @Override
    protected void onStop() {
        if (queueRef != null && queueListener != null) {
            queueRef.removeEventListener(queueListener);
            queueListener = null;
        }
        if (userTokensRef != null && userTokensListener != null) {
            userTokensRef.removeEventListener(userTokensListener);
            userTokensListener = null;
        }
        super.onStop();
    }
}
