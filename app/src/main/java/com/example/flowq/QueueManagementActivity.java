package com.example.flowq;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class QueueManagementActivity extends AppCompatActivity {

    private DatabaseReference tokensRef;
    private DatabaseReference queuesRef;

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

    private ValueEventListener tokenListener;
    private ValueEventListener queueListener;

    private DataSnapshot latestTokens;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_management);

        tokensRef = FirebaseDatabase.getInstance()
                .getReference("Tokens");

        queuesRef = FirebaseDatabase.getInstance()
                .getReference("Queues");

        initializeViews();
        setupListeners();

        loadQueueData();
        loadTokenData();
    }

    // --------------------------------
    // INITIALIZE VIEWS
    // --------------------------------

    private void initializeViews() {

        tvCounterOneWaiting =
                findViewById(R.id.tvCounterOneWaiting);

        tvCounterTwoWaiting =
                findViewById(R.id.tvCounterTwoWaiting);

        tvCounterThreeWaiting =
                findViewById(R.id.tvCounterThreeWaiting);

        tvCounterOneStatus =
                findViewById(R.id.tvCounterOneStatus);

        tvCounterTwoStatus =
                findViewById(R.id.tvCounterTwoStatus);

        tvCounterThreeStatus =
                findViewById(R.id.tvCounterThreeStatus);

        btnCounterOnePause =
                findViewById(R.id.btnCounterOnePause);

        btnCounterTwoPause =
                findViewById(R.id.btnCounterTwoPause);

        btnCounterThreePause =
                findViewById(R.id.btnCounterThreePause);

        btnServe = findViewById(R.id.btnServe);

        btnAddCustomer =
                findViewById(R.id.btnAddCustomer);

        btnAddCustomerBottom =
                findViewById(R.id.btnAddCustomerBottom);
    }

    // --------------------------------
    // BUTTON LISTENERS
    // --------------------------------

    private void setupListeners() {

        btnCounterOnePause.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        toggleQueue(1);
                    }
                });

        btnCounterTwoPause.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        toggleQueue(2);
                    }
                });

        btnCounterThreePause.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        toggleQueue(3);
                    }
                });

        btnServe.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        serveNextCustomer();
                    }
                });

        btnAddCustomer.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showAddCustomerInfo();
                    }
                });

        btnAddCustomerBottom.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showAddCustomerInfo();
                    }
                });
    }

    // --------------------------------
    // LOAD QUEUE RECORDS
    // --------------------------------

    private void loadQueueData() {

        queueListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                queueIds.clear();

                for (DataSnapshot queue : snapshot.getChildren()) {

                    String name = getQueueName(queue);

                    if (name == null) continue;

                    String lowerName = name.toLowerCase();

                    if (lowerName.contains("general")) {
                        saveQueueState(1, queue);

                    } else if (lowerName.contains("document")
                            || lowerName.contains("verification")) {
                        saveQueueState(2, queue);

                    } else if (lowerName.contains("support")) {
                        saveQueueState(3, queue);
                    }
                }

                updateCounterStatus(1);
                updateCounterStatus(2);
                updateCounterStatus(3);
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                Toast.makeText(
                        QueueManagementActivity.this,
                        "Unable to load queues: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        queuesRef.addValueEventListener(queueListener);
    }

    private String getQueueName(DataSnapshot queue) {

        String name = queue.child("name")
                .getValue(String.class);

        if (name == null) {
            name = queue.child("queueName")
                    .getValue(String.class);
        }

        if (name == null) {
            name = queue.child("service")
                    .getValue(String.class);
        }

        if (name == null) {
            name = queue.child("serviceName")
                    .getValue(String.class);
        }

        return name;
    }

    private void saveQueueState(
            int counter,
            DataSnapshot queue) {

        String queueId = queue.getKey();

        Boolean active = queue.child("isActive")
                .getValue(Boolean.class);

        String status = queue.child("status")
                .getValue(String.class);

        boolean paused = false;

        if (active != null) {
            paused = !active;
        }

        if (status != null) {
            if (status.equalsIgnoreCase("paused")
                    || status.equalsIgnoreCase("closed")
                    || status.equalsIgnoreCase("inactive")) {
                paused = true;
            }
        }

        queueIds.put(counter, queueId);
        queuePaused.put(counter, paused);
    }

    // --------------------------------
    // PAUSE / RESUME QUEUES
    // --------------------------------

    private void toggleQueue(int counter) {

        String queueId = queueIds.get(counter);

        if (queueId == null) {
            Toast.makeText(
                    this,
                    "No matching queue record found.",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        boolean currentlyPaused =
                Boolean.TRUE.equals(queuePaused.get(counter));

        boolean newPaused = !currentlyPaused;

        Map<String, Object> updates = new HashMap<>();

        updates.put("isActive", !newPaused);
        updates.put("status", newPaused ? "Paused" : "Active");

        queuesRef.child(queueId)
                .updateChildren(updates)
                .addOnSuccessListener(unused -> {

                    queuePaused.put(counter, newPaused);
                    updateCounterStatus(counter);

                    Toast.makeText(
                            QueueManagementActivity.this,
                            newPaused
                                    ? "Queue paused."
                                    : "Queue resumed.",
                            Toast.LENGTH_SHORT
                    ).show();
                })
                .addOnFailureListener(error -> {

                    Toast.makeText(
                            QueueManagementActivity.this,
                            "Unable to update queue: "
                                    + error.getMessage(),
                            Toast.LENGTH_LONG
                    ).show();
                });
    }

    private void updateCounterStatus(int counter) {

        boolean paused =
                Boolean.TRUE.equals(queuePaused.get(counter));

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

        if (paused) {

            statusView.setText("● Paused");
            statusView.setTextColor(0xFFD98225);
            statusView.setBackgroundResource(
                    R.drawable.bg_stat_pink
            );

            actionButton.setText("Resume");

        } else {

            statusView.setText("● Active");
            statusView.setTextColor(0xFF0AA77A);
            statusView.setBackgroundResource(
                    R.drawable.bg_stat_green
            );

            actionButton.setText("Pause");
        }
    }

    // --------------------------------
    // LOAD TOKENS
    // --------------------------------

    private void loadTokenData() {

        tokenListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                latestTokens = snapshot;

                int general = 0;
                int document = 0;
                int support = 0;

                for (DataSnapshot token : snapshot.getChildren()) {

                    String status = token.child("status")
                            .getValue(String.class);

                    if (status == null
                            || !status.equalsIgnoreCase("Waiting")) {
                        continue;
                    }

                    String serviceName = token.child("serviceName")
                            .getValue(String.class);

                    if (serviceName == null) {
                        continue;
                    }

                    String service = serviceName.toLowerCase();

                    if (service.contains("general")) {
                        general++;

                    } else if (service.contains("document")
                            || service.contains("verification")) {
                        document++;

                    } else if (service.contains("support")) {
                        support++;
                    }
                }

                tvCounterOneWaiting.setText(
                        String.valueOf(general)
                );

                tvCounterTwoWaiting.setText(
                        String.valueOf(document)
                );

                tvCounterThreeWaiting.setText(
                        String.valueOf(support)
                );
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                Toast.makeText(
                        QueueManagementActivity.this,
                        "Unable to load tokens: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        tokensRef.addValueEventListener(tokenListener);
    }

    private void serveNextCustomer() {

        if (latestTokens == null) {
            Toast.makeText(this,
                    "Please wait for queue data.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        DataSnapshot nextToken = null;

        for (DataSnapshot token : latestTokens.getChildren()) {

            String status = token.child("status").getValue(String.class);

            if (status != null && status.equalsIgnoreCase("Waiting")) {
                nextToken = token;
                break;
            }
        }

        if (nextToken == null) {
            Toast.makeText(this,
                    "No waiting customers.",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        final DataSnapshot selectedToken = nextToken;
        final String tokenId = selectedToken.getKey();

        if (tokenId == null) {
            return;
        }

        tokensRef.child(tokenId)
                .child("status")
                .setValue("Serving")
                .addOnSuccessListener(new com.google.android.gms.tasks.OnSuccessListener<Void>() {
                    @Override
                    public void onSuccess(Void unused) {

                        String tokenNumber = selectedToken.child("tokenNumber")
                                .getValue(String.class);

                        Toast.makeText(
                                QueueManagementActivity.this,
                                "Now serving token " +
                                        (tokenNumber == null ? "" : tokenNumber),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                })
                .addOnFailureListener(new com.google.android.gms.tasks.OnFailureListener() {
                    @Override
                    public void onFailure(Exception error) {

                        Toast.makeText(
                                QueueManagementActivity.this,
                                "Unable to serve token: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }
    private void showAddCustomerInfo() {

        new AlertDialog.Builder(this)
                .setTitle("Add Customer")
                .setMessage(
                        "Customers currently join queues through "
                                + "the customer app. Direct admin "
                                + "token creation needs the customer "
                                + "and queue details."
                )
                .setPositiveButton("OK", null)
                .show();
    }

    // --------------------------------
    // CLEANUP
    // --------------------------------

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (tokensRef != null && tokenListener != null) {
            tokensRef.removeEventListener(tokenListener);
        }

        if (queuesRef != null && queueListener != null) {
            queuesRef.removeEventListener(queueListener);
        }
    }
}