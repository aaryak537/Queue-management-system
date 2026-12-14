package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;

public class AdminDashboardActivity extends AppCompatActivity {

    // Dashboard views
    private TextView tvAdminInitial, tvAdminName;
    private TextView tvCustomerCount, tvWaitingNow, tvServedToday;
    private TextView tvCounterOneWaiting, tvCounterTwoWaiting;
    private TextView tvCounterThreeWaiting;

    private ImageButton btnNotifications;

    private CardView btnQueueManagement, btnAnalytics;
    private CardView btnManageAllQueues, btnRefresh;

    // Recent Activity views
    private RecyclerView rvRecentActivity;
    private TextView tvNoRecentActivity;

    // Recent Activity adapter and list
    private ArrayList<RecentActivity> recentActivityList;
    private RecentAdapter recentActivityAdapter;

    // Firebase
    private FirebaseAuth firebaseAuth;
    private DatabaseReference databaseReference;
    private DatabaseReference usersReference;
    private DatabaseReference tokensReference;
    private DatabaseReference activityLogsRef;

    private Query activityQueryRef;
    private ValueEventListener activityListener;

    private int waitingCount = 0;
    private int servedCount = 0;

    private int counterOneCount = 0;
    private int counterTwoCount = 0;
    private int counterThreeCount = 0;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        initializeFirebase();
        initializeViews();
        initializeRecentActivity();

        setClickListeners();

        loadAdminName();
        loadCustomerCount();
        loadTokenStatistics();
    }


    // ---------------- FIREBASE INITIALIZATION ----------------

    private void initializeFirebase() {

        firebaseAuth = FirebaseAuth.getInstance();

        databaseReference = FirebaseDatabase.getInstance()
                .getReference();

        usersReference = databaseReference.child("Users");

        tokensReference = databaseReference.child("Tokens");
    }


    // ---------------- INITIALIZE DASHBOARD VIEWS ----------------

    private void initializeViews() {

        tvAdminInitial = findViewById(R.id.tvAdminInitial);
        tvAdminName = findViewById(R.id.tvAdminName);

        tvCustomerCount = findViewById(R.id.tvCustomerCount);
        tvWaitingNow = findViewById(R.id.tvWaitingNow);
        tvServedToday = findViewById(R.id.tvServedToday);

        tvCounterOneWaiting =
                findViewById(R.id.tvCounterOneWaiting);

        tvCounterTwoWaiting =
                findViewById(R.id.tvCounterTwoWaiting);

        tvCounterThreeWaiting =
                findViewById(R.id.tvCounterThreeWaiting);

        btnNotifications =
                findViewById(R.id.btnNotifications);

        btnQueueManagement =
                findViewById(R.id.btnQueueManagement);

        btnAnalytics =
                findViewById(R.id.btnAnalytics);

        btnManageAllQueues =
                findViewById(R.id.btnManageAllQueues);

        btnRefresh =
                findViewById(R.id.btnRefresh);
    }


    // ---------------- RECENT ACTIVITY INITIALIZATION ----------------

    private void initializeRecentActivity() {

        rvRecentActivity =
                findViewById(R.id.rvRecentActivity);

        tvNoRecentActivity =
                findViewById(R.id.tvNoRecentActivity);

        recentActivityList = new ArrayList<>();

        recentActivityAdapter =
                new RecentAdapter(recentActivityList);

        rvRecentActivity.setLayoutManager(
                new LinearLayoutManager(this)
        );

        rvRecentActivity.setAdapter(recentActivityAdapter);

        rvRecentActivity.setNestedScrollingEnabled(false);

        FirebaseUser currentUser =
                firebaseAuth.getCurrentUser();

        if (currentUser == null) {

            tvNoRecentActivity.setText(
                    "Please log in to view activity."
            );

            tvNoRecentActivity.setVisibility(View.VISIBLE);
            rvRecentActivity.setVisibility(View.GONE);

            return;
        }

        String adminUid = currentUser.getUid();

        activityLogsRef = FirebaseDatabase.getInstance()
                .getReference("ActivityLogs")
                .child(adminUid);

        loadRecentActivities();
    }


    // ---------------- LOAD LIVE RECENT ACTIVITIES ----------------

    private void loadRecentActivities() {

        activityQueryRef = activityLogsRef
                .orderByChild("timestamp")
                .limitToLast(10);

        activityListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                recentActivityList.clear();

                for (DataSnapshot data :
                        snapshot.getChildren()) {

                    RecentActivity activity =
                            data.getValue(RecentActivity.class);

                    if (activity != null) {
                        recentActivityList.add(activity);
                    }
                }

                // Show newest activity first
                Collections.reverse(recentActivityList);

                recentActivityAdapter.notifyDataSetChanged();

                if (recentActivityList.isEmpty()) {

                    tvNoRecentActivity.setText(
                            "No recent activity yet."
                    );

                    tvNoRecentActivity.setVisibility(
                            View.VISIBLE
                    );

                    rvRecentActivity.setVisibility(
                            View.GONE
                    );

                } else {

                    tvNoRecentActivity.setVisibility(
                            View.GONE
                    );

                    rvRecentActivity.setVisibility(
                            View.VISIBLE
                    );
                }
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                tvNoRecentActivity.setText(
                        "Unable to load recent activity."
                );

                tvNoRecentActivity.setVisibility(
                        View.VISIBLE
                );

                rvRecentActivity.setVisibility(
                        View.GONE
                );
            }
        };

        activityQueryRef.addValueEventListener(activityListener);
    }


    // ---------------- LOG ADMIN ACTIVITY ----------------

    private void logAdminActivity(
            String title,
            String description,
            String type) {

        if (activityLogsRef == null) {
            return;
        }

        String activityId =
                activityLogsRef.push().getKey();

        if (activityId == null) {
            return;
        }

        RecentActivity activity = new RecentActivity(
                title,
                description,
                type,
                System.currentTimeMillis()
        );

        activityLogsRef.child(activityId)
                .setValue(activity);
    }


    // ---------------- CLICK LISTENERS ----------------

    private void setClickListeners() {

        btnQueueManagement.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openQueueManagement();
                    }
                }
        );

        btnManageAllQueues.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openQueueManagement();
                    }
                }
        );

        btnAnalytics.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        Intent intent = new Intent(
                                AdminDashboardActivity.this,
                                AnalyticsActivity.class
                        );

                        startActivity(intent);
                    }
                }
        );

        btnRefresh.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        refreshDashboard();
                    }
                }
        );

        // Open Profile
        tvAdminInitial.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openProfile();
                    }
                }
        );

        // Open Notifications
        btnNotifications.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openNotifications();
                    }
                }
        );
    }


    // ---------------- LOAD ADMIN NAME ----------------

    private void loadAdminName() {

        FirebaseUser currentUser =
                firebaseAuth.getCurrentUser();

        if (currentUser == null) {
            return;
        }

        String uid = currentUser.getUid();

        usersReference.child(uid)
                .child("name")
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {

                            @Override
                            public void onDataChange(
                                    @NonNull DataSnapshot snapshot) {

                                String name =
                                        snapshot.getValue(String.class);

                                if (name != null &&
                                        !name.trim().isEmpty()) {

                                    tvAdminName.setText(
                                            "Welcome back, " + name
                                    );

                                    tvAdminInitial.setText(
                                            name.substring(0, 1)
                                                    .toUpperCase(Locale.ROOT)
                                    );

                                } else {

                                    tvAdminName.setText(
                                            "Welcome back, Admin"
                                    );

                                    tvAdminInitial.setText("A");
                                }
                            }

                            @Override
                            public void onCancelled(
                                    @NonNull DatabaseError error) {

                                tvAdminName.setText(
                                        "Welcome back, Admin"
                                );
                            }
                        }
                );
    }


    // ---------------- LOAD CUSTOMER COUNT ----------------

    private void loadCustomerCount() {

        usersReference.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(
                            @NonNull DataSnapshot snapshot) {

                        int customerCount = 0;

                        for (DataSnapshot userSnapshot :
                                snapshot.getChildren()) {

                            String role = userSnapshot
                                    .child("role")
                                    .getValue(String.class);

                            if (role != null) {

                                if (role.equalsIgnoreCase("Customer")
                                        || role.equalsIgnoreCase("User")) {

                                    customerCount++;
                                }
                            }
                        }

                        tvCustomerCount.setText(
                                String.valueOf(customerCount)
                        );
                    }

                    @Override
                    public void onCancelled(
                            @NonNull DatabaseError error) {

                        tvCustomerCount.setText("0");
                    }
                }
        );
    }


    // ---------------- LOAD TOKEN STATISTICS ----------------

    private void loadTokenStatistics() {

        tokensReference.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(
                            @NonNull DataSnapshot snapshot) {

                        waitingCount = 0;
                        servedCount = 0;

                        counterOneCount = 0;
                        counterTwoCount = 0;
                        counterThreeCount = 0;

                        /*
                         * Expected structure:
                         *
                         * Tokens
                         *    serviceId
                         *       tokenId
                         *          status
                         *          serviceName / service / category
                         */

                        for (DataSnapshot serviceSnapshot :
                                snapshot.getChildren()) {

                            String serviceId =
                                    serviceSnapshot.getKey();

                            for (DataSnapshot tokenSnapshot :
                                    serviceSnapshot.getChildren()) {

                                String status = tokenSnapshot
                                        .child("status")
                                        .getValue(String.class);

                                String serviceName = getServiceName(
                                        tokenSnapshot,
                                        serviceId
                                );

                                if (status == null) {
                                    continue;
                                }

                                if (isWaiting(status)) {

                                    waitingCount++;

                                    updateCounterCount(serviceName);

                                } else if (isServed(status)) {

                                    servedCount++;
                                }
                            }
                        }

                        updateDashboardCounts();
                    }

                    @Override
                    public void onCancelled(
                            @NonNull DatabaseError error) {

                        Toast.makeText(
                                AdminDashboardActivity.this,
                                "Unable to load queue statistics.",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }


    // ---------------- GET SERVICE NAME ----------------

    private String getServiceName(
            DataSnapshot tokenSnapshot,
            String serviceId) {

        String serviceName = tokenSnapshot
                .child("serviceName")
                .getValue(String.class);

        if (serviceName == null) {

            serviceName = tokenSnapshot
                    .child("service")
                    .getValue(String.class);
        }

        if (serviceName == null) {

            serviceName = tokenSnapshot
                    .child("category")
                    .getValue(String.class);
        }

        if (serviceName == null) {

            serviceName = tokenSnapshot
                    .child("serviceId")
                    .getValue(String.class);
        }

        if (serviceName == null) {
            serviceName = serviceId;
        }

        return serviceName == null ? "" : serviceName;
    }


    // ---------------- TOKEN STATUS ----------------

    private boolean isWaiting(String status) {

        return status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending");
    }


    private boolean isServed(String status) {

        return status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Completed");
    }


    // ---------------- UPDATE COUNTER COUNTS ----------------

    private void updateCounterCount(String serviceName) {

        String value = serviceName
                .toLowerCase(Locale.ROOT)
                .replace(" ", "")
                .replace("_", "")
                .replace("-", "");

        if (value.contains("counter1")
                || value.contains("counterone")
                || value.equals("1")) {

            counterOneCount++;

        } else if (value.contains("counter2")
                || value.contains("countertwo")
                || value.equals("2")) {

            counterTwoCount++;

        } else if (value.contains("counter3")
                || value.contains("counterthree")
                || value.equals("3")) {

            counterThreeCount++;
        }
    }


    // ---------------- UPDATE DASHBOARD ----------------

    private void updateDashboardCounts() {

        tvWaitingNow.setText(
                String.valueOf(waitingCount)
        );

        tvServedToday.setText(
                String.valueOf(servedCount)
        );

        tvCounterOneWaiting.setText(
                String.valueOf(counterOneCount)
        );

        tvCounterTwoWaiting.setText(
                String.valueOf(counterTwoCount)
        );

        tvCounterThreeWaiting.setText(
                String.valueOf(counterThreeCount)
        );
    }


    // ---------------- NAVIGATION ----------------

    private void openQueueManagement() {

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                QueueManagementActivity.class
        );

        startActivity(intent);
    }


    private void openProfile() {

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                ProfileActivity.class
        );

        startActivity(intent);
    }


    private void openNotifications() {

        Intent intent = new Intent(
                AdminDashboardActivity.this,
                NotificationsActivity.class
        );

        startActivity(intent);
    }


    // ---------------- REFRESH DASHBOARD ----------------

    private void refreshDashboard() {

        loadAdminName();
        loadCustomerCount();
        loadTokenStatistics();

        // Recent Activity updates automatically
        // through its Firebase ValueEventListener.

        Toast.makeText(
                this,
                "Dashboard refreshed",
                Toast.LENGTH_SHORT
        ).show();
    }


    // ---------------- ACTIVITY LIFECYCLE ----------------

    @Override
    protected void onResume() {
        super.onResume();

        if (firebaseAuth != null
                && firebaseAuth.getCurrentUser() != null) {

            loadCustomerCount();
            loadTokenStatistics();
        }
    }


    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (activityQueryRef != null
                && activityListener != null) {

            activityQueryRef.removeEventListener(
                    activityListener
            );
        }
    }
}