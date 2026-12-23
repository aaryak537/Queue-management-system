package com.example.flowq;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.DataSnapshot;

import java.util.HashMap;
import java.util.Map;

public class CreateQueueActivity extends AppCompatActivity {

    private EditText etQueueName, etCategory, etService;
    private EditText etDescription, etLocation;
    private EditText etMaxCapacity, etEstimatedWait;
    private EditText etOpeningTime, etClosingTime;

    private Button btnSaveQueue;
    private TextView tvQueueMessage;

    private DatabaseReference queuesRef;
    private DatabaseReference adminRef;

    private FirebaseUser currentUser;
    private boolean adminVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_queue);

        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        if (currentUser == null) {
            finish();
            return;
        }

        DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        queuesRef = root.child("Queues");
        adminRef = root.child("Admin").child(currentUser.getUid());

        initializeViews();
        verifyAdmin();
    }

    private void initializeViews() {

        etQueueName = findViewById(R.id.etQueueName);
        etCategory = findViewById(R.id.etCategory);
        etService = findViewById(R.id.etService);
        etDescription = findViewById(R.id.etDescription);
        etLocation = findViewById(R.id.etLocation);

        etMaxCapacity = findViewById(R.id.etMaxCapacity);
        etEstimatedWait = findViewById(R.id.etEstimatedWait);

        etOpeningTime = findViewById(R.id.etOpeningTime);
        etClosingTime = findViewById(R.id.etClosingTime);

        btnSaveQueue = findViewById(R.id.btnSaveQueue);
        tvQueueMessage = findViewById(R.id.tvQueueMessage);

        btnSaveQueue.setEnabled(false);

        findViewById(R.id.btnBack).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        finish();
                    }
                }
        );

        btnSaveQueue.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        validateAndSave();
                    }
                }
        );
    }

    private void verifyAdmin() {

        adminRef.child("active").get()
                .addOnSuccessListener(
                        new OnSuccessListener<DataSnapshot>() {
                            @Override
                            public void onSuccess(DataSnapshot snapshot) {

                                Boolean active =
                                        snapshot.getValue(Boolean.class);

                                if (active == null || !active) {
                                    Toast.makeText(
                                            CreateQueueActivity.this,
                                            "Admin access is not active.",
                                            Toast.LENGTH_LONG
                                    ).show();

                                    finish();
                                    return;
                                }

                                adminVerified = true;
                                btnSaveQueue.setEnabled(true);
                            }
                        }
                )
                .addOnFailureListener(
                        new OnFailureListener() {
                            @Override
                            public void onFailure(
                                    @NonNull Exception error) {

                                tvQueueMessage.setText(
                                        "Admin verification failed: "
                                                + error.getMessage()
                                );
                            }
                        }
                );
    }

    private void validateAndSave() {

        if (!adminVerified) {
            return;
        }

        String name = getValue(etQueueName);
        String category = getValue(etCategory);
        String service = getValue(etService);
        String description = getValue(etDescription);
        String location = getValue(etLocation);

        String capacityText = getValue(etMaxCapacity);
        String waitText = getValue(etEstimatedWait);

        String opening = getValue(etOpeningTime);
        String closing = getValue(etClosingTime);

        if (TextUtils.isEmpty(name)
                || TextUtils.isEmpty(service)) {

            Toast.makeText(
                    this,
                    "Queue name and service are required.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        int capacity = 0;
        int estimatedWait = 5;

        try {
            if (!capacityText.isEmpty()) {
                capacity = Integer.parseInt(capacityText);
            }

            if (!waitText.isEmpty()) {
                estimatedWait = Integer.parseInt(waitText);
            }

            if (capacity < 0 || estimatedWait < 0) {
                throw new NumberFormatException();
            }

        } catch (NumberFormatException error) {

            Toast.makeText(
                    this,
                    "Enter valid positive numbers.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        saveQueue(
                name,
                category,
                service,
                description,
                location,
                capacity,
                estimatedWait,
                opening,
                closing
        );
    }

    private void saveQueue(
            String name,
            String category,
            String service,
            String description,
            String location,
            int capacity,
            int estimatedWait,
            String opening,
            String closing) {

        btnSaveQueue.setEnabled(false);
        btnSaveQueue.setText("Creating...");

        final DatabaseReference newQueue = queuesRef.push();
        final String queueId = newQueue.getKey();

        if (queueId == null) {
            showSaveError("Could not generate queue ID.");
            return;
        }

        long now = System.currentTimeMillis();

        Map<String, Object> queue = new HashMap<>();

        queue.put("queueId", queueId);

        queue.put("name", name);
        queue.put("queueName", name);

        queue.put("category", category);
        queue.put("service", service);
        queue.put("serviceName", service);

        queue.put("description", description);

        queue.put("location", location);
        queue.put("address", location);

        queue.put("maxCapacity", capacity);
        queue.put("capacity", capacity);

        queue.put("estimatedWait", estimatedWait);
        queue.put("estimatedWaitTime", estimatedWait);

        queue.put("openingTime", opening);
        queue.put("closingTime", closing);

        queue.put("status", "Open");
        queue.put("isActive", true);

        queue.put("lastTokenNumber", 0);
        queue.put("peopleWaiting", 0);
        queue.put("waitingCount", 0);
        queue.put("currentWaiting", 0);
        queue.put("currentlyServing", 0);
        queue.put("completedCount", 0);
        queue.put("cancelledCount", 0);

        queue.put("createdBy", currentUser.getUid());
        queue.put("createdAt", now);
        queue.put("updatedAt", now);

        newQueue.setValue(queue)
                .addOnSuccessListener(
                        new OnSuccessListener<Void>() {
                            @Override
                            public void onSuccess(Void unused) {

                                QueueHelper.logAdminAction(
                                        currentUser.getUid(),
                                        "Queue created",
                                        name + " queue was created."
                                );

                                Toast.makeText(
                                        CreateQueueActivity.this,
                                        "Queue created successfully!",
                                        Toast.LENGTH_LONG
                                ).show();

                                finish();
                            }
                        }
                )
                .addOnFailureListener(
                        new OnFailureListener() {
                            @Override
                            public void onFailure(
                                    @NonNull Exception error) {

                                showSaveError(error.getMessage());
                            }
                        }
                );
    }

    private String getValue(EditText input) {
        return input.getText().toString().trim();
    }

    private void showSaveError(String message) {

        btnSaveQueue.setEnabled(true);
        btnSaveQueue.setText("Create Queue");

        tvQueueMessage.setText(
                "Unable to create queue: " + message
        );
    }
}