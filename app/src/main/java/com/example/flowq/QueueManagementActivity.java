package com.example.flowq;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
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
import com.google.firebase.database.Transaction;
import com.google.firebase.database.ValueEventListener;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class QueueManagementActivity extends AppCompatActivity {

    private DatabaseReference rootRef;
    private DatabaseReference queuesRef;
    private DatabaseReference tokensRef;

    private TextView tvTotalWaiting;
    private TextView tvTotalServedToday;
    private TextView tvActiveQueues;
    private TextView tvQueueLiveStatus;

    private TextView tvCounterOneName;
    private TextView tvCounterTwoName;
    private TextView tvCounterThreeName;

    private TextView tvCounterOneWaiting;
    private TextView tvCounterTwoWaiting;
    private TextView tvCounterThreeWaiting;

    private TextView tvCounterOneStatus;
    private TextView tvCounterTwoStatus;
    private TextView tvCounterThreeStatus;

    private Button btnCounterOnePause;
    private Button btnCounterTwoPause;
    private Button btnCounterThreePause;

    private Button btnServe;
    private Button btnSkipCurrent;
    private Button btnAddCustomer;
    private Button btnAddCustomerBottom;

    private final Map<Integer, String> queueIds = new HashMap<>();
    private final Map<Integer, Boolean> queuePaused = new HashMap<>();

    private ValueEventListener queueListener;
    private ValueEventListener tokenListener;

    private DataSnapshot latestQueues;
    private DataSnapshot latestTokens;

    private String currentServingTokenId;
    private String currentServingQueueId;
    private String currentServingUid;
    private String currentServingNumber;

    private boolean operationInProgress = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_management);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            finish();
            return;
        }

        rootRef = FirebaseDatabase.getInstance().getReference();
        queuesRef = rootRef.child("Queues");
        tokensRef = rootRef.child("Tokens");

        initializeViews();
        setupListeners();
        showLoadingValues();
    }

    private void initializeViews() {

        tvTotalWaiting = findViewById(R.id.tvTotalWaiting);
        tvTotalServedToday = findViewById(R.id.tvTotalServedToday);
        tvActiveQueues = findViewById(R.id.tvActiveQueues);
        tvQueueLiveStatus = findViewById(R.id.tvQueueLiveStatus);

        tvCounterOneName = findViewById(R.id.tvCounterOneName);
        tvCounterTwoName = findViewById(R.id.tvCounterTwoName);
        tvCounterThreeName = findViewById(R.id.tvCounterThreeName);

        tvCounterOneWaiting = findViewById(R.id.tvCounterOneWaiting);
        tvCounterTwoWaiting = findViewById(R.id.tvCounterTwoWaiting);
        tvCounterThreeWaiting = findViewById(R.id.tvCounterThreeWaiting);

        tvCounterOneStatus = findViewById(R.id.tvCounterOneStatus);
        tvCounterTwoStatus = findViewById(R.id.tvCounterTwoStatus);
        tvCounterThreeStatus = findViewById(R.id.tvCounterThreeStatus);

        btnCounterOnePause = findViewById(R.id.btnCounterOnePause);
        btnCounterTwoPause = findViewById(R.id.btnCounterTwoPause);
        btnCounterThreePause = findViewById(R.id.btnCounterThreePause);

        btnServe = findViewById(R.id.btnServe);
        btnSkipCurrent = findViewById(R.id.btnSkipCurrent);
        btnAddCustomer = findViewById(R.id.btnAddCustomer);
        btnAddCustomerBottom = findViewById(R.id.btnAddCustomerBottom);

        btnSkipCurrent.setEnabled(false);
    }

    private void showLoadingValues() {

        tvTotalWaiting.setText("—");
        tvTotalServedToday.setText("—");
        tvActiveQueues.setText("—");

        tvCounterOneWaiting.setText("—");
        tvCounterTwoWaiting.setText("—");
        tvCounterThreeWaiting.setText("—");

        tvQueueLiveStatus.setText("● Connecting");
    }

    private void setupListeners() {

        btnCounterOnePause.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        toggleQueue(1);
                    }
                });

        btnCounterTwoPause.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        toggleQueue(2);
                    }
                });

        btnCounterThreePause.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        toggleQueue(3);
                    }
                });

        btnServe.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        handleServeButton();
                    }
                });

        btnSkipCurrent.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        confirmSkipCurrentCustomer();
                    }
                });

        btnAddCustomer.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showAddCustomerDialog();
                    }
                });

        btnAddCustomerBottom.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showAddCustomerDialog();
                    }
                });
    }

    // --------------------------------------------------
    // FIREBASE LISTENERS
    // --------------------------------------------------

    private void attachQueueListener() {

        detachQueueListener();

        queueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                latestQueues = snapshot;

                queueIds.clear();
                queuePaused.clear();

                for (DataSnapshot queue : snapshot.getChildren()) {

                    String name = getQueueName(queue);

                    if (name == null || queue.getKey() == null) {
                        continue;
                    }

                    int counter = getCounterForName(name);

                    if (counter == 0 || queueIds.containsKey(counter)) {
                        continue;
                    }

                    queueIds.put(counter, queue.getKey());

                    Boolean active =
                            queue.child("isActive").getValue(Boolean.class);

                    String status =
                            queue.child("status").getValue(String.class);

                    boolean paused = active != null
                            ? !active
                            : isPausedStatus(status);

                    queuePaused.put(counter, paused);
                }

                updateCounterNames();
                updateAllCounterStatuses();
                updateWaitingCounts();
                updateOverview();
                updateLiveConnectionStatus();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showError("Queue loading failed: " + error.getMessage());
            }
        };

        queuesRef.addValueEventListener(queueListener);
    }

    private void attachTokenListener() {

        detachTokenListener();

        tokenListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                latestTokens = snapshot;

                updateWaitingCounts();
                updateOverview();
                restoreServingToken();
                updateLiveConnectionStatus();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showError("Token loading failed: " + error.getMessage());
            }
        };

        tokensRef.addValueEventListener(tokenListener);
    }

    private void detachQueueListener() {

        if (queuesRef != null && queueListener != null) {
            queuesRef.removeEventListener(queueListener);
            queueListener = null;
        }
    }

    private void detachTokenListener() {

        if (tokensRef != null && tokenListener != null) {
            tokensRef.removeEventListener(tokenListener);
            tokenListener = null;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        attachQueueListener();
        attachTokenListener();
    }

    @Override
    protected void onStop() {
        super.onStop();

        detachQueueListener();
        detachTokenListener();
    }

    // --------------------------------------------------
    // QUEUE HELPERS
    // --------------------------------------------------

    private String getQueueName(DataSnapshot queue) {

        String[] fields = {
                "name",
                "queueName",
                "service",
                "serviceName"
        };

        for (String field : fields) {

            String value = queue.child(field).getValue(String.class);

            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }

        return null;
    }

    private String getString(
            DataSnapshot snapshot,
            String child,
            String fallback) {

        String value = snapshot.child(child).getValue(String.class);

        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }

        return value.trim();
    }

    private long getLong(
            DataSnapshot snapshot,
            String child,
            long fallback) {

        Object value = snapshot.child(child).getValue();

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        return fallback;
    }

    private int getCounterForName(String name) {

        if (name == null) {
            return 0;
        }

        String value = name.toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace("_", "")
                .replace("-", "");

        if (value.contains("general")
                || value.contains("counter1")
                || value.contains("counterone")) {
            return 1;
        }

        if (value.contains("document")
                || value.contains("verification")
                || value.contains("counter2")
                || value.contains("countertwo")) {
            return 2;
        }

        if (value.contains("support")
                || value.contains("counter3")
                || value.contains("counterthree")) {
            return 3;
        }

        return 0;
    }

    private boolean isPausedStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("paused")
                || status.equalsIgnoreCase("closed")
                || status.equalsIgnoreCase("inactive"));
    }

    private boolean isWaiting(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private void updateCounterNames() {

        setCounterName(tvCounterOneName, 1);
        setCounterName(tvCounterTwoName, 2);
        setCounterName(tvCounterThreeName, 3);
    }

    private void setCounterName(TextView view, int counter) {

        String queueId = queueIds.get(counter);

        if (queueId == null || latestQueues == null) {
            view.setText("No queue assigned");
            return;
        }

        DataSnapshot queue = latestQueues.child(queueId);
        view.setText(getQueueName(queue));
    }

    private int getCounterFromQueueId(String queueId) {

        if (queueId == null) {
            return 0;
        }

        for (Map.Entry<Integer, String> entry : queueIds.entrySet()) {

            if (queueId.equals(entry.getValue())) {
                return entry.getKey();
            }
        }

        return 0;
    }

    private boolean isQueueActive(DataSnapshot queue) {

        Boolean active =
                queue.child("isActive").getValue(Boolean.class);

        if (active != null) {
            return active;
        }

        String status =
                queue.child("status").getValue(String.class);

        return status == null
                || (!status.equalsIgnoreCase("paused")
                && !status.equalsIgnoreCase("closed")
                && !status.equalsIgnoreCase("inactive"));
    }

    private void updateLiveConnectionStatus() {

        if (latestQueues != null && latestTokens != null) {
            tvQueueLiveStatus.setText("● Live");
        }
    }

    // --------------------------------------------------
    // LIVE COUNTS AND OVERVIEW
    // --------------------------------------------------

    private void updateWaitingCounts() {

        int general = 0;
        int verification = 0;
        int support = 0;

        if (latestTokens != null) {

            for (DataSnapshot token : latestTokens.getChildren()) {

                String status =
                        token.child("status").getValue(String.class);

                if (!isWaiting(status)) {
                    continue;
                }

                String queueId =
                        token.child("queueId").getValue(String.class);

                int counter = getCounterFromQueueId(queueId);

                if (counter == 0) {
                    String serviceName =
                            token.child("serviceName").getValue(String.class);

                    counter = getCounterForName(serviceName);
                }

                if (counter == 1) {
                    general++;
                } else if (counter == 2) {
                    verification++;
                } else if (counter == 3) {
                    support++;
                }
            }
        }

        tvCounterOneWaiting.setText(String.valueOf(general));
        tvCounterTwoWaiting.setText(String.valueOf(verification));
        tvCounterThreeWaiting.setText(String.valueOf(support));

        tvTotalWaiting.setText(
                String.valueOf(general + verification + support)
        );
    }

    private void updateOverview() {

        if (latestQueues == null || latestTokens == null) {
            return;
        }

        int active = 0;
        int servedToday = 0;

        for (DataSnapshot queue : latestQueues.getChildren()) {
            if (isQueueActive(queue)) {
                active++;
            }
        }

        long startOfDay = getStartOfToday();

        for (DataSnapshot token : latestTokens.getChildren()) {

            String status =
                    token.child("status").getValue(String.class);

            if (status == null
                    || !(status.equalsIgnoreCase("Served")
                    || status.equalsIgnoreCase("Completed"))) {
                continue;
            }

            long completedAt = getLong(
                    token,
                    "completedAt",
                    getLong(token, "servedAt", 0L)
            );

            if (completedAt >= startOfDay) {
                servedToday++;
            }
        }

        tvActiveQueues.setText(String.valueOf(active));
        tvTotalServedToday.setText(String.valueOf(servedToday));
    }

    private long getStartOfToday() {

        Calendar calendar = Calendar.getInstance();

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        return calendar.getTimeInMillis();
    }

    // --------------------------------------------------
    // PAUSE / RESUME QUEUE
    // --------------------------------------------------

    private void toggleQueue(final int counter) {

        if (operationInProgress) {
            return;
        }

        final String queueId = queueIds.get(counter);

        if (queueId == null) {
            showMessage("No queue assigned to this counter.");
            return;
        }

        boolean paused = Boolean.TRUE.equals(queuePaused.get(counter));
        final boolean newPaused = !paused;

        operationInProgress = true;

        Map<String, Object> updates = new HashMap<>();
        updates.put("isActive", !newPaused);
        updates.put("status", newPaused ? "Paused" : "Active");
        updates.put("updatedAt", System.currentTimeMillis());

        queuesRef.child(queueId)
                .updateChildren(updates)
                .addOnCompleteListener(
                        new OnCompleteListener<Void>() {
                            @Override
                            public void onComplete(
                                    @NonNull Task<Void> task) {

                                operationInProgress = false;

                                if (!task.isSuccessful()) {
                                    showError("Unable to update queue: "
                                            + getTaskError(task));
                                    return;
                                }

                                queuePaused.put(counter, newPaused);
                                updateCounterStatus(counter);

                                String title = newPaused
                                        ? "Queue paused"
                                        : "Queue resumed";

                                logAction(
                                        title,
                                        "Counter " + counter + " was updated."
                                );

                                showMessage(title);
                            }
                        });
    }

    private void updateAllCounterStatuses() {

        updateCounterStatus(1);
        updateCounterStatus(2);
        updateCounterStatus(3);
    }

    private void updateCounterStatus(int counter) {

        TextView statusView;
        Button actionButton;

        if (counter == 1) {
            statusView = tvCounterOneStatus;
            actionButton = btnCounterOnePause;
        } else if (counter == 2) {
            statusView = tvCounterTwoStatus;
            actionButton = btnCounterTwoPause;
        } else {
            statusView = tvCounterThreeStatus;
            actionButton = btnCounterThreePause;
        }

        if (!queueIds.containsKey(counter)) {

            statusView.setText("● No Queue");
            statusView.setTextColor(0xFF777777);
            statusView.setBackgroundResource(R.drawable.bg_outline_button);

            actionButton.setText("Unavailable");
            actionButton.setEnabled(false);
            return;
        }

        actionButton.setEnabled(true);

        boolean paused = Boolean.TRUE.equals(queuePaused.get(counter));

        if (paused) {

            statusView.setText("● Paused");
            statusView.setTextColor(0xFFD98225);
            statusView.setBackgroundResource(R.drawable.bg_stat_pink);
            actionButton.setText("Resume");

        } else {

            statusView.setText("● Active");
            statusView.setTextColor(0xFF0AA77A);
            statusView.setBackgroundResource(R.drawable.bg_stat_green);
            actionButton.setText("Pause");
        }
    }

    // --------------------------------------------------
    // SERVE NEXT CUSTOMER
    // --------------------------------------------------

    private void handleServeButton() {

        if (operationInProgress) {
            return;
        }

        if (currentServingTokenId != null) {
            markCurrentCustomerServed();
        } else {
            serveNextCustomer();
        }
    }

    private void restoreServingToken() {

        if (latestTokens == null) {
            return;
        }

        if (currentServingTokenId != null) {
            DataSnapshot current = latestTokens.child(currentServingTokenId);

            if (current.exists()
                    && "Serving".equalsIgnoreCase(
                    getString(current, "status", ""))) {
                setCurrentServingToken(current);
                return;
            }

            clearCurrentServing();
        }

        long oldestTime = Long.MAX_VALUE;
        DataSnapshot selected = null;

        for (DataSnapshot token : latestTokens.getChildren()) {

            String status =
                    token.child("status").getValue(String.class);

            if (status == null
                    || !status.equalsIgnoreCase("Serving")) {
                continue;
            }

            long time = getLong(token, "servedAt", 0L);

            if (time < oldestTime) {
                oldestTime = time;
                selected = token;
            }
        }

        if (selected != null) {
            setCurrentServingToken(selected);
        }
    }

    private void serveNextCustomer() {

        if (latestTokens == null || latestQueues == null) {
            showMessage("Queue data is loading.");
            return;
        }

        DataSnapshot selected = null;
        long oldestTime = Long.MAX_VALUE;

        for (DataSnapshot token : latestTokens.getChildren()) {

            String status =
                    token.child("status").getValue(String.class);

            if (!isWaiting(status)) {
                continue;
            }

            String queueId =
                    token.child("queueId").getValue(String.class);

            if (queueId == null) {
                continue;
            }

            DataSnapshot queue = latestQueues.child(queueId);

            if (!queue.exists() || !isQueueActive(queue)) {
                continue;
            }

            long createdAt = getLong(token, "createdAt", 0L);

            if (createdAt < oldestTime) {
                oldestTime = createdAt;
                selected = token;
            }
        }

        if (selected == null) {
            showMessage("No waiting customers in active queues.");
            return;
        }

        final String tokenId = selected.getKey();

        if (tokenId == null) {
            return;
        }

        operationInProgress = true;
        setActionButtonsEnabled(false);

        tokensRef.child(tokenId)
                .runTransaction(new Transaction.Handler() {

                    @NonNull
                    @Override
                    public Transaction.Result doTransaction(
                            @NonNull MutableData currentData) {

                        String status =
                                currentData.child("status")
                                        .getValue(String.class);

                        if (!isWaiting(status)) {
                            return Transaction.abort();
                        }

                        String queueId =
                                currentData.child("queueId")
                                        .getValue(String.class);

                        if (queueId == null) {
                            return Transaction.abort();
                        }

                        currentData.child("status").setValue("Serving");
                        currentData.child("servedAt")
                                .setValue(System.currentTimeMillis());

                        return Transaction.success(currentData);
                    }

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            boolean committed,
                            DataSnapshot snapshot) {

                        operationInProgress = false;
                        setActionButtonsEnabled(true);

                        if (error != null || !committed) {
                            showMessage(
                                    "Token changed or could not be served. "
                                            + "Refresh and try again."
                            );
                            return;
                        }

                        setCurrentServingToken(snapshot);

                        syncUserTokenStatus(
                                snapshot,
                                "Serving",
                                true
                        );

                        String number = currentServingNumber;

                        logAction(
                                "Serving customer",
                                "Now serving token " + number
                        );

                        showMessage("Now serving " + number);
                    }
                });
    }

    private void setCurrentServingToken(DataSnapshot token) {

        if (token == null || !token.exists()) {
            return;
        }

        currentServingTokenId = token.getKey();

        currentServingQueueId =
                token.child("queueId").getValue(String.class);

        currentServingUid =
                token.child("userId").getValue(String.class);

        currentServingNumber =
                token.child("tokenNumber").getValue(String.class);

        if (currentServingNumber == null) {
            currentServingNumber = "Current token";
        }

        btnServe.setText(
                "Mark " + currentServingNumber + " Served"
        );

        btnSkipCurrent.setEnabled(true);
    }

    // --------------------------------------------------
    // MARK SERVED
    // --------------------------------------------------

    private void markCurrentCustomerServed() {

        if (currentServingTokenId == null || operationInProgress) {
            return;
        }

        final String tokenId = currentServingTokenId;

        operationInProgress = true;
        setActionButtonsEnabled(false);

        tokensRef.child(tokenId)
                .runTransaction(new Transaction.Handler() {

                    @NonNull
                    @Override
                    public Transaction.Result doTransaction(
                            @NonNull MutableData currentData) {

                        String status =
                                currentData.child("status")
                                        .getValue(String.class);

                        if (status == null
                                || !status.equalsIgnoreCase("Serving")) {
                            return Transaction.abort();
                        }

                        currentData.child("status").setValue("Served");
                        currentData.child("completedAt")
                                .setValue(System.currentTimeMillis());

                        return Transaction.success(currentData);
                    }

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            boolean committed,
                            DataSnapshot snapshot) {

                        operationInProgress = false;
                        setActionButtonsEnabled(true);

                        if (error != null || !committed) {
                            showMessage("Unable to complete this token.");
                            return;
                        }

                        String completedNumber = currentServingNumber;
                        String completedQueue = currentServingQueueId;
                        String uid = currentServingUid;

                        syncUserTokenStatus(
                                snapshot,
                                "Served",
                                true
                        );

                        if (uid != null && !"walk-in".equals(uid)) {
                            QueueHelper.sendNotification(
                                    uid,
                                    "Service completed",
                                    "Your service for token "
                                            + completedNumber
                                            + " has been completed.",
                                    "Queue"
                            );
                        }

                        logAction(
                                "Customer served",
                                "Completed token " + completedNumber
                        );

                        clearCurrentServing();

                        if (completedQueue != null) {
                            QueueHelper.updateQueueStatistics(
                                    completedQueue
                            );
                        }

                        showMessage(
                                "Token " + completedNumber + " completed."
                        );
                    }
                });
    }

    // --------------------------------------------------
    // SKIP CURRENT CUSTOMER
    // --------------------------------------------------

    private void confirmSkipCurrentCustomer() {

        if (currentServingTokenId == null) {
            showMessage("There is no customer currently being served.");
            return;
        }

        new AlertDialog.Builder(this)
                .setTitle("Skip customer?")
                .setMessage(
                        "Token " + currentServingNumber
                                + " will be marked as Skipped."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Skip",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(
                                    DialogInterface dialog,
                                    int which) {
                                skipCurrentCustomer();
                            }
                        })
                .show();
    }

    private void skipCurrentCustomer() {

        if (currentServingTokenId == null || operationInProgress) {
            return;
        }

        final String tokenId = currentServingTokenId;

        operationInProgress = true;
        setActionButtonsEnabled(false);

        tokensRef.child(tokenId)
                .runTransaction(new Transaction.Handler() {

                    @NonNull
                    @Override
                    public Transaction.Result doTransaction(
                            @NonNull MutableData currentData) {

                        String status =
                                currentData.child("status")
                                        .getValue(String.class);

                        if (status == null
                                || !status.equalsIgnoreCase("Serving")) {
                            return Transaction.abort();
                        }

                        currentData.child("status").setValue("Skipped");
                        currentData.child("skippedAt")
                                .setValue(System.currentTimeMillis());

                        return Transaction.success(currentData);
                    }

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            boolean committed,
                            DataSnapshot snapshot) {

                        operationInProgress = false;
                        setActionButtonsEnabled(true);

                        if (error != null || !committed) {
                            showMessage("Unable to skip this token.");
                            return;
                        }

                        String skippedNumber = currentServingNumber;
                        String skippedQueue = currentServingQueueId;
                        String uid = currentServingUid;

                        syncUserTokenStatus(
                                snapshot,
                                "Skipped",
                                true
                        );

                        if (uid != null && !"walk-in".equals(uid)) {
                            QueueHelper.sendNotification(
                                    uid,
                                    "Token skipped",
                                    "Your token " + skippedNumber
                                            + " was marked as skipped. "
                                            + "Please contact the service counter.",
                                    "Queue"
                            );
                        }

                        logAction(
                                "Customer skipped",
                                "Skipped token " + skippedNumber
                        );

                        clearCurrentServing();

                        if (skippedQueue != null) {
                            QueueHelper.updateQueueStatistics(
                                    skippedQueue
                            );
                        }

                        showMessage("Token " + skippedNumber + " skipped.");
                    }
                });
    }

    private void clearCurrentServing() {

        currentServingTokenId = null;
        currentServingQueueId = null;
        currentServingUid = null;
        currentServingNumber = null;

        btnServe.setText("Serve Next Customer");
        btnSkipCurrent.setEnabled(false);
    }

    private void setActionButtonsEnabled(boolean enabled) {

        btnServe.setEnabled(enabled);

        if (currentServingTokenId != null) {
            btnSkipCurrent.setEnabled(enabled);
        } else {
            btnSkipCurrent.setEnabled(false);
        }
    }

    // --------------------------------------------------
    // CUSTOMER TOKEN SYNCHRONIZATION
    // --------------------------------------------------

    private void syncUserTokenStatus(
            DataSnapshot token,
            String status,
            boolean sendStatusNotification) {

        if (token == null) {
            return;
        }

        String uid =
                token.child("userId").getValue(String.class);

        String tokenId = token.getKey();

        if (uid == null
                || uid.trim().isEmpty()
                || tokenId == null
                || "walk-in".equalsIgnoreCase(uid)) {
            return;
        }

        Map<String, Object> updates = new HashMap<>();

        String userTokenPath = "UserTokens/" + uid + "/" + tokenId;

        updates.put(userTokenPath + "/status", status);

        if ("Serving".equalsIgnoreCase(status)) {
            updates.put(
                    userTokenPath + "/servedAt",
                    getLong(token, "servedAt", System.currentTimeMillis())
            );
        }

        if ("Served".equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status)) {
            updates.put(
                    userTokenPath + "/completedAt",
                    getLong(token, "completedAt", System.currentTimeMillis())
            );
        }

        if ("Skipped".equalsIgnoreCase(status)) {
            updates.put(
                    userTokenPath + "/skippedAt",
                    getLong(token, "skippedAt", System.currentTimeMillis())
            );
        }

        rootRef.updateChildren(updates)
                .addOnCompleteListener(
                        new OnCompleteListener<Void>() {
                            @Override
                            public void onComplete(
                                    @NonNull Task<Void> task) {

                                if (!task.isSuccessful()) {
                                    showError(
                                            "Customer token sync failed: "
                                                    + getTaskError(task)
                                    );
                                    return;
                                }

                                if (sendStatusNotification) {
                                    sendStatusNotification(uid, status, token);
                                }

                                String queueId =
                                        token.child("queueId")
                                                .getValue(String.class);

                                if (queueId != null) {
                                    QueueHelper.updateQueueStatistics(queueId);
                                }
                            }
                        });
    }

    private void sendStatusNotification(
            String uid,
            String status,
            DataSnapshot token) {

        String tokenNumber =
                getString(token, "tokenNumber", "your token");

        if ("Serving".equalsIgnoreCase(status)) {

            QueueHelper.sendNotification(
                    uid,
                    "It's your turn!",
                    "Please proceed to the service counter. Token "
                            + tokenNumber,
                    "Queue"
            );

        } else if ("Served".equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status)) {

            QueueHelper.sendNotification(
                    uid,
                    "Service completed",
                    "Your service for token " + tokenNumber
                            + " has been completed.",
                    "Queue"
            );

        } else if ("Skipped".equalsIgnoreCase(status)) {

            QueueHelper.sendNotification(
                    uid,
                    "Token skipped",
                    "Your token " + tokenNumber
                            + " was marked as skipped. Please contact the counter.",
                    "Queue"
            );
        }
    }

    // --------------------------------------------------
    // WALK-IN CUSTOMER
    // --------------------------------------------------

    private void showAddCustomerDialog() {

        if (latestQueues == null || latestQueues.getChildrenCount() == 0) {
            showMessage("No queues available.");
            return;
        }

        final EditText input = new EditText(this);

        input.setHint("Customer name");
        input.setSingleLine(true);
        input.setInputType(
                InputType.TYPE_CLASS_TEXT
                        | InputType.TYPE_TEXT_FLAG_CAP_WORDS
        );

        new AlertDialog.Builder(this)
                .setTitle("Add Walk-in Customer")
                .setMessage("Enter the customer's name.")
                .setView(input)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Create Token",
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(
                                    DialogInterface dialog,
                                    int which) {

                                String name =
                                        input.getText().toString().trim();

                                if (name.isEmpty()) {
                                    showMessage("Enter customer name.");
                                    return;
                                }

                                createWalkInToken(name);
                            }
                        })
                .show();
    }

    private void createWalkInToken(String customerName) {

        if (operationInProgress) {
            return;
        }

        final String queueId = getFirstActiveQueueId();

        if (queueId == null) {
            showMessage("No active queue available.");
            return;
        }

        operationInProgress = true;

        DatabaseReference numberRef = queuesRef
                .child(queueId)
                .child("lastTokenNumber");

        numberRef.runTransaction(new Transaction.Handler() {

            @NonNull
            @Override
            public Transaction.Result doTransaction(
                    @NonNull MutableData currentData) {

                Object rawValue = currentData.getValue();
                long number = 0L;

                if (rawValue instanceof Number) {
                    number = ((Number) rawValue).longValue();
                }

                currentData.setValue(number + 1L);

                return Transaction.success(currentData);
            }

            @Override
            public void onComplete(
                    DatabaseError error,
                    boolean committed,
                    DataSnapshot snapshot) {

                if (error != null || !committed) {
                    operationInProgress = false;
                    showError("Unable to generate token number.");
                    return;
                }

                Object value = snapshot.getValue();

                if (!(value instanceof Number)) {
                    operationInProgress = false;
                    showError("Invalid token number.");
                    return;
                }

                long number = ((Number) value).longValue();

                saveWalkInToken(queueId, customerName, number);
            }
        });
    }

    private String getFirstActiveQueueId() {

        if (latestQueues == null) {
            return null;
        }

        for (DataSnapshot queue : latestQueues.getChildren()) {

            if (isQueueActive(queue) && queue.getKey() != null) {
                return queue.getKey();
            }
        }

        return null;
    }

    private void saveWalkInToken(
            String queueId,
            String customerName,
            long number) {

        String tokenId = tokensRef.push().getKey();

        if (tokenId == null) {
            operationInProgress = false;
            showError("Unable to generate token ID.");
            return;
        }

        DataSnapshot queue = latestQueues.child(queueId);

        String queueName = getQueueName(queue);

        if (queueName == null) {
            queueName = "Service Queue";
        }

        String service = getString(queue, "service", queueName);

        long now = System.currentTimeMillis();
        String tokenNumber = "A" + number;

        Map<String, Object> token = new HashMap<>();

        token.put("tokenId", tokenId);
        token.put("queueId", queueId);
        token.put("userId", "walk-in");
        token.put("customerName", customerName);
        token.put("tokenNumber", tokenNumber);
        token.put("serviceName", service);
        token.put("organizationName", queueName);
        token.put("status", "Waiting");
        token.put("createdAt", now);
        token.put("timestamp", now);
        token.put("peopleAhead", 0);
        token.put("estimatedWaitMinutes", 0);
        token.put("progress", 0);
        token.put("isWalkIn", true);

        tokensRef.child(tokenId)
                .setValue(token)
                .addOnCompleteListener(
                        new OnCompleteListener<Void>() {
                            @Override
                            public void onComplete(
                                    @NonNull Task<Void> task) {

                                operationInProgress = false;

                                if (!task.isSuccessful()) {
                                    showError(
                                            "Unable to create walk-in token: "
                                                    + getTaskError(task)
                                    );
                                    return;
                                }

                                QueueHelper.updateQueueStatistics(queueId);

                                logAction(
                                        "Walk-in customer added",
                                        customerName + " received token "
                                                + tokenNumber
                                );

                                showMessage(
                                        "Created token " + tokenNumber
                                );
                            }
                        });
    }

    // --------------------------------------------------
    // ADMIN ACTIVITY LOG
    // --------------------------------------------------

    private void logAction(
            String title,
            String description) {

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            return;
        }

        QueueHelper.logAdminAction(
                user.getUid(),
                title,
                description
        );
    }

    // --------------------------------------------------
    // ERROR AND MESSAGE HELPERS
    // --------------------------------------------------

    private String getTaskError(Task<Void> task) {

        if (task.getException() != null) {
            return task.getException().getMessage();
        }

        return "Unknown error";
    }

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    private void showError(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }
}