package com.example.flowq;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;

public class AdminNotificationActivity extends AppCompatActivity {

    private EditText etTitle;
    private EditText etMessage;
    private RadioGroup rgAudience;
    private Spinner spinnerCustomers;
    private MaterialButton btnSend;
    private TextView tvResult;
    private TextView tvEmpty;
    private LinearLayout layoutList;

    private FirebaseAuth auth;

    private DatabaseReference rootRef;
    private DatabaseReference usersRef;
    private DatabaseReference notificationsRef;
    private DatabaseReference adminRef;
    private DatabaseReference announcementsRef;

    private ValueEventListener adminListener;
    private ValueEventListener usersListener;
    private ValueEventListener announcementsListener;

    private final ArrayList<CustomerItem> customers =
            new ArrayList<>();

    private final ArrayList<AnnouncementItem> announcements =
            new ArrayList<>();

    private boolean sending = false;
    private boolean adminVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_notification);

        auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        String uid = auth.getCurrentUser().getUid();

        rootRef = FirebaseDatabase.getInstance().getReference();
        usersRef = rootRef.child("Users");
        notificationsRef = rootRef.child("Notifications");
        adminRef = rootRef.child("Admin").child(uid);
        announcementsRef = rootRef.child("AdminAnnouncements");

        initializeViews();
        setupListeners();
    }

    private void initializeViews() {

        etTitle = findViewById(R.id.etAnnouncementTitle);
        etMessage = findViewById(R.id.etAnnouncementMessage);
        rgAudience = findViewById(R.id.rgAnnouncementAudience);
        spinnerCustomers = findViewById(R.id.spinnerCustomers);
        btnSend = findViewById(R.id.btnSendAnnouncement);
        tvResult = findViewById(R.id.tvSendResult);
        tvEmpty = findViewById(R.id.tvAnnouncementEmpty);
        layoutList = findViewById(R.id.layoutAnnouncementList);

        findViewById(R.id.btnBack).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        finish();
                    }
                });
    }

    private void setupListeners() {

        rgAudience.setOnCheckedChangeListener(
                new RadioGroup.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(
                            RadioGroup group,
                            int checkedId) {

                        if (checkedId == R.id.rbSelectedCustomer) {
                            spinnerCustomers.setVisibility(View.VISIBLE);
                        } else {
                            spinnerCustomers.setVisibility(View.GONE);
                        }
                    }
                });

        btnSend.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        sendAnnouncement();
                    }
                });
    }

    // ------------------------------------------------
    // ADMIN VERIFICATION
    // ------------------------------------------------

    private void attachAdminListener() {

        if (adminListener != null) {
            return;
        }

        adminListener = new ValueEventListener() {
            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                Boolean active =
                        snapshot.child("active").getValue(Boolean.class);

                if (active == null || !active) {
                    adminVerified = false;
                    detachScreenListeners();

                    Toast.makeText(
                            AdminNotificationActivity.this,
                            "Admin access is not active.",
                            Toast.LENGTH_LONG
                    ).show();

                    finish();
                    return;
                }

                adminVerified = true;

                attachCustomerListener();
                attachAnnouncementListener();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                adminVerified = false;

                Toast.makeText(
                        AdminNotificationActivity.this,
                        "Admin verification failed: "
                                + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();

                finish();
            }
        };

        adminRef.addValueEventListener(adminListener);
    }

    // ------------------------------------------------
    // CUSTOMER LIST
    // ------------------------------------------------

    private void attachCustomerListener() {

        if (usersListener != null) {
            return;
        }

        usersListener = new ValueEventListener() {
            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                customers.clear();

                for (DataSnapshot child : snapshot.getChildren()) {

                    String role = child.child("role")
                            .getValue(String.class);

                    if (role == null) {
                        continue;
                    }

                    if (!role.equalsIgnoreCase("Customer")
                            && !role.equalsIgnoreCase("User")) {
                        continue;
                    }

                    String uid = child.getKey();

                    String name = child.child("name")
                            .getValue(String.class);

                    if (uid == null) {
                        continue;
                    }

                    if (name == null || name.trim().isEmpty()) {
                        name = "Customer";
                    }

                    customers.add(new CustomerItem(uid, name));
                }

                Collections.sort(
                        customers,
                        new Comparator<CustomerItem>() {
                            @Override
                            public int compare(
                                    CustomerItem first,
                                    CustomerItem second) {
                                return first.name.compareToIgnoreCase(
                                        second.name
                                );
                            }
                        });

                updateCustomerSpinner();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                Toast.makeText(
                        AdminNotificationActivity.this,
                        "Unable to load customers: "
                                + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        usersRef.addValueEventListener(usersListener);
    }

    private void updateCustomerSpinner() {

        ArrayList<String> names = new ArrayList<>();

        for (CustomerItem customer : customers) {
            names.add(customer.name);
        }

        if (names.isEmpty()) {
            names.add("No customers found");
        }

        ArrayAdapter<String> adapter =
                new ArrayAdapter<String>(
                        this,
                        android.R.layout.simple_spinner_item,
                        names
                );

        adapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerCustomers.setAdapter(adapter);
    }

    // ------------------------------------------------
    // SEND ANNOUNCEMENT
    // ------------------------------------------------

    private void sendAnnouncement() {

        if (!adminVerified) {
            showMessage("Admin access is not verified.");
            return;
        }

        if (sending) {
            return;
        }

        final String title =
                etTitle.getText().toString().trim();

        final String message =
                etMessage.getText().toString().trim();

        if (title.isEmpty()) {
            etTitle.setError("Enter announcement title");
            etTitle.requestFocus();
            return;
        }

        if (message.isEmpty()) {
            etMessage.setError("Enter announcement message");
            etMessage.requestFocus();
            return;
        }

        final boolean allCustomers =
                rgAudience.getCheckedRadioButtonId()
                        == R.id.rbAllCustomers;

        final ArrayList<CustomerItem> recipients =
                new ArrayList<>();

        if (allCustomers) {
            recipients.addAll(customers);
        } else {

            int position =
                    spinnerCustomers.getSelectedItemPosition();

            if (position < 0 || position >= customers.size()) {
                showMessage("Select a valid customer.");
                return;
            }

            recipients.add(customers.get(position));
        }

        if (recipients.isEmpty()) {
            showMessage("No customers are available.");
            return;
        }

        sending = true;

        btnSend.setEnabled(false);
        btnSend.setText("Sending...");
        tvResult.setText("");

        final long timestamp = System.currentTimeMillis();

        final HashMap<String, Object> updates =
                new HashMap<>();

        int preparedCount = 0;

        for (CustomerItem customer : recipients) {

            String notificationId =
                    notificationsRef.child(customer.uid)
                            .push().getKey();

            if (notificationId == null) {
                continue;
            }

            HashMap<String, Object> notification =
                    new HashMap<>();

            notification.put("notificationId", notificationId);
            notification.put("title", title);
            notification.put("message", message);
            notification.put("type", "ANNOUNCEMENT");
            notification.put("timestamp", timestamp);
            notification.put("isRead", false);
            notification.put(
                    "senderId",
                    auth.getCurrentUser().getUid()
            );

            updates.put(
                    "Notifications/"
                            + customer.uid
                            + "/"
                            + notificationId,
                    notification
            );

            preparedCount++;
        }

        if (updates.isEmpty()) {
            finishSending(
                    false,
                    "Could not prepare notifications."
            );
            return;
        }

        final int finalPreparedCount = preparedCount;

        rootRef.updateChildren(
                updates,
                new DatabaseReference.CompletionListener() {
                    @Override
                    public void onComplete(
                            DatabaseError error,
                            DatabaseReference reference) {

                        if (error != null) {
                            finishSending(
                                    false,
                                    "Send failed: " + error.getMessage()
                            );
                            return;
                        }

                        saveAnnouncementRecord(
                                title,
                                message,
                                finalPreparedCount,
                                timestamp
                        );
                    }
                });
    }

    // ------------------------------------------------
    // SAVE ANNOUNCEMENT HISTORY
    // ------------------------------------------------

    private void saveAnnouncementRecord(
            String title,
            String message,
            int recipientCount,
            long timestamp) {

        String id = announcementsRef.push().getKey();

        if (id == null) {
            finishSending(
                    true,
                    "Sent to " + recipientCount
                            + " customers. History ID unavailable."
            );
            return;
        }

        HashMap<String, Object> record =
                new HashMap<>();

        record.put("announcementId", id);
        record.put("title", title);
        record.put("message", message);
        record.put("recipientCount", recipientCount);
        record.put("timestamp", timestamp);
        record.put("type", "ANNOUNCEMENT");
        record.put("senderId", auth.getCurrentUser().getUid());

        announcementsRef.child(id).setValue(
                record,
                new DatabaseReference.CompletionListener() {
                    @Override
                    public void onComplete(
                            DatabaseError error,
                            DatabaseReference reference) {

                        if (error != null) {
                            finishSending(
                                    true,
                                    "Sent to " + recipientCount
                                            + " customers. History save failed."
                            );
                            return;
                        }

                        finishSending(
                                true,
                                "Sent successfully to "
                                        + recipientCount
                                        + " customers."
                        );
                    }
                });
    }

    private void finishSending(
            boolean success,
            String message) {

        sending = false;

        btnSend.setEnabled(true);
        btnSend.setText("Send Announcement");

        tvResult.setText(message);

        if (success) {
            etTitle.setText("");
            etMessage.setText("");
        }

        Toast.makeText(
                this,
                message,
                success ? Toast.LENGTH_SHORT : Toast.LENGTH_LONG
        ).show();
    }

    private void showMessage(String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // ------------------------------------------------
    // ANNOUNCEMENT HISTORY
    // ------------------------------------------------

    private void attachAnnouncementListener() {

        if (announcementsListener != null) {
            return;
        }

        announcementsListener =
                new ValueEventListener() {
                    @Override
                    public void onDataChange(
                            @NonNull DataSnapshot snapshot) {

                        announcements.clear();

                        for (DataSnapshot child :
                                snapshot.getChildren()) {

                            String title =
                                    child.child("title")
                                            .getValue(String.class);

                            String message =
                                    child.child("message")
                                            .getValue(String.class);

                            Long timestamp =
                                    child.child("timestamp")
                                            .getValue(Long.class);

                            Long count =
                                    child.child("recipientCount")
                                            .getValue(Long.class);

                            announcements.add(
                                    new AnnouncementItem(
                                            title == null
                                                    ? "Announcement"
                                                    : title,
                                            message == null
                                                    ? ""
                                                    : message,
                                            timestamp == null
                                                    ? 0
                                                    : timestamp,
                                            count == null
                                                    ? 0
                                                    : count
                                    )
                            );
                        }

                        Collections.sort(
                                announcements,
                                new Comparator<AnnouncementItem>() {
                                    @Override
                                    public int compare(
                                            AnnouncementItem first,
                                            AnnouncementItem second) {
                                        return Long.compare(
                                                second.timestamp,
                                                first.timestamp
                                        );
                                    }
                                });

                        renderAnnouncements();
                    }

                    @Override
                    public void onCancelled(
                            @NonNull DatabaseError error) {

                        tvEmpty.setText(
                                "Unable to load announcement history."
                        );

                        tvEmpty.setVisibility(View.VISIBLE);
                    }
                };

        announcementsRef
                .orderByChild("timestamp")
                .limitToLast(20)
                .addValueEventListener(announcementsListener);
    }

    private void renderAnnouncements() {

        layoutList.removeAllViews();

        if (announcements.isEmpty()) {
            tvEmpty.setText("No announcements sent yet.");
            tvEmpty.setVisibility(View.VISIBLE);
            return;
        }

        tvEmpty.setVisibility(View.GONE);

        for (AnnouncementItem item : announcements) {

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(
                    dp(15),
                    dp(13),
                    dp(15),
                    dp(13)
            );

            card.setBackgroundResource(R.drawable.bg_glass_card);

            LinearLayout.LayoutParams cardParams =
                    new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT,
                            LinearLayout.LayoutParams.WRAP_CONTENT
                    );

            cardParams.bottomMargin = dp(10);
            card.setLayoutParams(cardParams);

            TextView title = new TextView(this);
            title.setText(item.title);
            title.setTextColor(0xFF17136F);
            title.setTextSize(15);
            title.setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
            );

            TextView message = new TextView(this);
            message.setText(item.message);
            message.setTextColor(0xFF514A91);
            message.setTextSize(13);
            message.setPadding(0, dp(5), 0, dp(5));

            TextView meta = new TextView(this);
            meta.setText(
                    "Sent to " + item.recipientCount
                            + " customers · "
                            + formatDate(item.timestamp)
            );
            meta.setTextColor(0xFF77709D);
            meta.setTextSize(11);

            card.addView(title);
            card.addView(message);
            card.addView(meta);

            layoutList.addView(card);
        }
    }

    // ------------------------------------------------
    // LISTENER CLEANUP
    // ------------------------------------------------

    private void detachScreenListeners() {

        if (usersListener != null) {
            usersRef.removeEventListener(usersListener);
            usersListener = null;
        }

        if (announcementsListener != null) {
            announcementsRef.removeEventListener(
                    announcementsListener
            );
            announcementsListener = null;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (auth.getCurrentUser() == null) {
            finish();
            return;
        }

        attachAdminListener();
    }

    @Override
    protected void onStop() {

        detachScreenListeners();

        if (adminListener != null) {
            adminRef.removeEventListener(adminListener);
            adminListener = null;
        }

        adminVerified = false;

        super.onStop();
    }

    // ------------------------------------------------
    // UTILITIES AND MODELS
    // ------------------------------------------------

    private int dp(int value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics().density + 0.5f
        );
    }

    private String formatDate(long timestamp) {

        if (timestamp <= 0) {
            return "Unknown date";
        }

        return android.text.format.DateFormat.format(
                "dd MMM yyyy, hh:mm a",
                timestamp
        ).toString();
    }

    private static class CustomerItem {

        final String uid;
        final String name;

        CustomerItem(String uid, String name) {
            this.uid = uid;
            this.name = name;
        }
    }

    private static class AnnouncementItem {

        final String title;
        final String message;
        final long timestamp;
        final long recipientCount;

        AnnouncementItem(
                String title,
                String message,
                long timestamp,
                long recipientCount) {

            this.title = title;
            this.message = message;
            this.timestamp = timestamp;
            this.recipientCount = recipientCount;
        }
    }
}