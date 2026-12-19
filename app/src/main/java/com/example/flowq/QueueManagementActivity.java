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
        btnAddCustomer = findViewById(R.id.btnAddCustomer);
        btnAddCustomerBottom = findViewById(R.id.btnAddCustomerBottom);
    }

    private void showLoadingValues() {
        tvTotalWaiting.setText("—");
        tvTotalServedToday.setText("—");
        tvActiveQueues.setText("—");

        tvCounterOneWaiting.setText("—");
        tvCounterTwoWaiting.setText("—");
        tvCounterThreeWaiting.setText("—");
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
        String name = getQueueName(queue);

        if (name == null) {
            name = "Service Queue";
        }

        view.setText(name);
    }

    // --------------------------------------------------
    // LIVE COUNTS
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

            Long completedAt =
                    token.child("completedAt").getValue(Long.class);

            if (completedAt == null) {
                completedAt =
                        token.child("servedAt").getValue(Long.class);
            }

            if (completedAt == null) {
                completedAt =
                        token.child("createdAt").getValue(Long.class);
            }

            if (completedAt != null && completedAt >= startOfDay) {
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
    // QUEUE PAUSE / RESUME
    // --------------------------------------------------

    private void toggleQueue(final int counter) {

        if (operationInProgress) {
            return;
        }

        String queueId = queueIds.get(counter);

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
                                    showError("Unable to update queue.");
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

    // --------------------------------------------------
    // SERVE NEXT / MARK SERVED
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

        if (latestTokens == null || currentServingTokenId != null) {
            return;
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

            Long time = token.child("servedAt").getValue(Long.class);

            if (time == null) {
                time = 0L;
            }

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

            Long createdAt =
                    token.child("createdAt").getValue(Long.class);

            if (createdAt == null) {
                createdAt = 0L;
            }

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
        btnServe.setEnabled(false);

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
                        btnServe.setEnabled(true);

                        if (error != null || !committed) {
                            showMessage(
                                    "Token changed or could not be served. "
                                            + "Refresh and try again."
                            );
                            return;
                        }

                        setCurrentServingToken(snapshot);

                        syncUserTokenStatus(snapshot, "Serving");

                        if (currentServingQueueId != null) {
                            QueueHelper.updateQueueStatistics(
                                    currentServingQueueId
                            );
                        }

                        QueueHelper.sendNotification(
                                currentServingUid,
                                "It's your turn!",
                                "Please proceed to the service counter. "
                                        + "Token " + currentServingNumber,
                                "Queue"
                        );

                        logAction(
                                "Serving customer",
                                "Now serving token " + currentServingNumber
                        );

                        showMessage(
                                "Now serving " + currentServingNumber
                        );
                    }
                });
    }

    private void setCurrentServingToken(DataSnapshot token) {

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
    }

    private void markCurrentCustomerServed() {

        if (currentServingTokenId == null) {
            return;
        }

        final String tokenId = currentServingTokenId;

        operationInProgress = true;
        btnServe.setEnabled(false);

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
                        btnServe.setEnabled(true);

                        if (error != null || !committed) {
                            showMessage("Unable to complete this token.");
                            return;
                        }

                        String completedNumber = currentServingNumber;
                        String completedQueue = currentServingQueueId;
                        String uid = currentServingUid;

                        syncUserTokenStatus(snapshot, "Served");

                        QueueHelper.sendNotification(
                                uid,
                                "Service completed",
                                "Your service for token " + completedNumber
                                        + " has been completed.",
                                "Queue"
                        );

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

    private void clearCurrentServing() {

        currentServingTokenId = null;
        currentServingQueueId = null;
        currentServingUid = null;
        currentServingNumber = null;

        btnServe.setText("Serve Next Customer");
    }

    // --------------------------------------------------
    // CUSTOMER TOKEN SYNCHRONIZATION
    // --------------------------------------------------

    private void syncUserTokenStatus(
            DataSnapshot token,
            String status) {

        if (token == null) {
            return;
        }

        String uid =
                token.child("userId").getValue(String.class);

        String tokenId = token.getKey();

        if (uid == null
                || uid.trim().isEmpty()
                || tokenId == null
                || "walk-in".equals(uid)) {
            return;
        }

        Map<String, Object> updates = new HashMap<>();

        updates.put(
                "UserTokens/" + uid + "/" + tokenId + "/status",
                status
        );

        if ("Serving".equalsIgnoreCase(status)) {

            Long servedAt =
                    token.child("servedAt").getValue(Long.class);

            if (servedAt == null) {
                servedAt = System.currentTimeMillis();
            }

            updates.put(
                    "UserTokens/" + uid + "/" + tokenId + "/servedAt",
                    servedAt
            );
        }

        if ("Served".equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status)) {

            Long completedAt =
                    token.child("completedAt").getValue(Long.class);

            if (completedAt == null) {
                completedAt = System.currentTimeMillis();
            }

            updates.put(
                    "UserTokens/" + uid + "/" + tokenId + "/completedAt",
                    completedAt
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
                                            "Token history sync failed: "
                                                    + task.getException()
                                    );
                                }
                            }
                        });
    }

    // --------------------------------------------------
    // WALK-IN CUSTOMER
    // --------------------------------------------------

    private void showAddCustomerDialog() {

        if (latestQueues == null
                || latestQueues.getChildrenCount() == 0) {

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

                Long number = currentData.getValue(Long.class);

                if (number == null) {
                    number = 0L;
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

                Long number = snapshot.getValue(Long.class);

                if (number == null) {
                    operationInProgress = false;
                    return;
                }

                saveWalkInToken(queueId, customerName, number);
            }
        });
    }

    private String getFirstActiveQueueId() {

        if (latestQueues == null) {
            return null;
        }

        for (DataSnapshot queue : latestQueues.getChildren()) {

            if (isQueueActive(queue)) {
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

        String service =
                queue.child("service").getValue(String.class);

        if (service == null) {
            service = queueName;
        }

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
                                                    + task.getException()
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
    // MESSAGES
    // --------------------------------------------------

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