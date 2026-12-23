package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AdminDashboardActivity extends AppCompatActivity {

    private TextView tvAdminInitial;
    private TextView tvAdminName;

    private TextView tvCustomerCount;
    private TextView tvWaitingNow;
    private TextView tvServedToday;

    private TextView tvCounterOneWaiting;
    private TextView tvCounterTwoWaiting;
    private TextView tvCounterThreeWaiting;

    private TextView tvNoRecentActivity;

    private BottomNavigationView adminBottomNavigation;
    private ImageButton btnNotifications;

    private CardView btnQueueManagement;
    private CardView btnAnalytics;
    private CardView btnManageAllQueues;
    private CardView btnRefresh;

    private RecyclerView rvRecentActivity;

    private ArrayList<RecentActivity> recentActivityList;
    private RecentAdapter recentActivityAdapter;

    private FirebaseAuth firebaseAuth;
    private DatabaseReference rootRef;
    private DatabaseReference usersRef;
    private DatabaseReference queuesRef;
    private DatabaseReference tokensRef;
    private DatabaseReference activityLogsRef;

    private ValueEventListener queueListener;
    private ValueEventListener tokenListener;
    private ValueEventListener activityListener;

    private Query activityQueryRef;

    private DataSnapshot latestQueues;
    private DataSnapshot latestTokens;

    private final Map<String, Integer> queueCounterMap =
            new HashMap<String, Integer>();

    private int waitingCount;
    private int servedTodayCount;

    private int counterOneCount;
    private int counterTwoCount;
    private int counterThreeCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        initializeFirebase();

        if (firebaseAuth.getCurrentUser() == null) {
            finish();
            return;
        }

        initializeViews();
        initializeRecentActivity();
        setupBottomNavigation();
        setClickListeners();

        loadAdminName();
    }

    private void initializeFirebase() {

        firebaseAuth = FirebaseAuth.getInstance();

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();

        rootRef = FirebaseDatabase.getInstance().getReference();

        usersRef = rootRef.child("Users");
        queuesRef = rootRef.child("Queues");
        tokensRef = rootRef.child("Tokens");

        if (currentUser != null) {
            activityLogsRef = rootRef
                    .child("ActivityLogs")
                    .child(currentUser.getUid());
        }
    }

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

        tvNoRecentActivity =
                findViewById(R.id.tvNoRecentActivity);

        adminBottomNavigation =
                findViewById(R.id.adminBottomNavigation);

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

        rvRecentActivity =
                findViewById(R.id.rvRecentActivity);
    }

    private void initializeRecentActivity() {

        recentActivityList = new ArrayList<RecentActivity>();

        recentActivityAdapter =
                new RecentAdapter(recentActivityList);

        rvRecentActivity.setLayoutManager(
                new LinearLayoutManager(this)
        );

        rvRecentActivity.setAdapter(recentActivityAdapter);
        rvRecentActivity.setNestedScrollingEnabled(false);
    }

    private void loadAdminName() {

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();

        if (currentUser == null) {
            return;
        }

        usersRef.child(currentUser.getUid())
                .child("name")
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {

                            @Override
                            public void onDataChange(
                                    @NonNull DataSnapshot snapshot) {

                                String name =
                                        snapshot.getValue(String.class);

                                if (name == null ||
                                        name.trim().isEmpty()) {
                                    name = "Admin";
                                }

                                tvAdminName.setText(
                                        "Welcome back, " + name
                                );

                                tvAdminInitial.setText(
                                        name.substring(0, 1)
                                                .toUpperCase(Locale.ROOT)
                                );
                            }

                            @Override
                            public void onCancelled(
                                    @NonNull DatabaseError error) {

                                tvAdminName.setText(
                                        "Welcome back, Admin"
                                );

                                tvAdminInitial.setText("A");
                            }
                        }
                );
    }

    private void loadCustomerCount() {

        usersRef.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(
                            @NonNull DataSnapshot snapshot) {

                        int count = 0;

                        for (DataSnapshot userSnapshot :
                                snapshot.getChildren()) {

                            String role = userSnapshot
                                    .child("role")
                                    .getValue(String.class);

                            if (role != null &&
                                    (role.equalsIgnoreCase("Customer")
                                            || role.equalsIgnoreCase("User"))) {
                                count++;
                            }
                        }

                        tvCustomerCount.setText(
                                String.valueOf(count)
                        );
                    }

                    @Override
                    public void onCancelled(
                            @NonNull DatabaseError error) {

                        tvCustomerCount.setText("--");
                    }
                }
        );
    }

    private void attachQueueListener() {

        detachQueueListener();

        queueListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                latestQueues = snapshot;

                queueCounterMap.clear();

                for (DataSnapshot queue :
                        snapshot.getChildren()) {

                    String queueName = getQueueName(queue);

                    if (queueName == null) {
                        continue;
                    }

                    int counter = getCounterForName(queueName);

                    if (counter != 0 && queue.getKey() != null) {
                        queueCounterMap.put(
                                queue.getKey(),
                                counter
                        );
                    }
                }

                updateTokenStatistics();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                Toast.makeText(
                        AdminDashboardActivity.this,
                        "Queue loading failed.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        };

        queuesRef.addValueEventListener(queueListener);
    }

    private String getQueueName(DataSnapshot queue) {

        String[] fields = {
                "name",
                "queueName",
                "service",
                "serviceName"
        };

        for (String field : fields) {

            String value = queue.child(field)
                    .getValue(String.class);

            if (value != null && !value.trim().isEmpty()) {
                return value;
            }
        }

        return null;
    }

    private void attachTokenListener() {

        detachTokenListener();

        tokenListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                latestTokens = snapshot;
                updateTokenStatistics();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                Toast.makeText(
                        AdminDashboardActivity.this,
                        "Token loading failed.",
                        Toast.LENGTH_SHORT
                ).show();
            }
        };

        tokensRef.addValueEventListener(tokenListener);
    }

    private void updateTokenStatistics() {

        if (latestTokens == null) {
            return;
        }

        waitingCount = 0;
        servedTodayCount = 0;

        counterOneCount = 0;
        counterTwoCount = 0;
        counterThreeCount = 0;

        long startOfDay = getStartOfToday();
        long startOfTomorrow = getStartOfTomorrow();

        for (DataSnapshot token :
                latestTokens.getChildren()) {

            if (!token.hasChild("status")) {
                continue;
            }

            String status = token.child("status")
                    .getValue(String.class);

            if (status == null) {
                continue;
            }

            if (isWaiting(status)) {

                waitingCount++;

                int counter = getTokenCounter(token);

                if (counter == 1) {
                    counterOneCount++;
                } else if (counter == 2) {
                    counterTwoCount++;
                } else if (counter == 3) {
                    counterThreeCount++;
                }

            } else if (isServed(status)) {

                Long servedAt = token.child("servedAt")
                        .getValue(Long.class);

                if (servedAt != null
                        && servedAt >= startOfDay
                        && servedAt < startOfTomorrow) {

                    servedTodayCount++;
                }
            }
        }

        updateDashboardCounts();
    }

    private int getTokenCounter(DataSnapshot token) {

        String queueId = token.child("queueId")
                .getValue(String.class);

        if (queueId != null &&
                queueCounterMap.containsKey(queueId)) {

            return queueCounterMap.get(queueId);
        }

        String serviceName = token.child("serviceName")
                .getValue(String.class);

        if (serviceName == null) {
            serviceName = token.child("queueName")
                    .getValue(String.class);
        }

        return getCounterForName(serviceName);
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

    private boolean isWaiting(String status) {

        return status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next");
    }

    private boolean isServed(String status) {

        return status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Completed");
    }

    private long getStartOfToday() {

        Calendar calendar = Calendar.getInstance();

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        return calendar.getTimeInMillis();
    }

    private long getStartOfTomorrow() {

        Calendar calendar = Calendar.getInstance();

        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);

        calendar.add(Calendar.DAY_OF_YEAR, 1);

        return calendar.getTimeInMillis();
    }

    private void updateDashboardCounts() {

        tvWaitingNow.setText(
                String.valueOf(waitingCount)
        );

        tvServedToday.setText(
                String.valueOf(servedTodayCount)
        );

        tvCounterOneWaiting.setText(
                counterOneCount + " waiting"
        );

        tvCounterTwoWaiting.setText(
                counterTwoCount + " waiting"
        );

        tvCounterThreeWaiting.setText(
                counterThreeCount + " waiting"
        );
    }

    private void attachActivityListener() {

        detachActivityListener();

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();

        if (currentUser == null) {
            return;
        }

        activityLogsRef = rootRef
                .child("ActivityLogs")
                .child(currentUser.getUid());

        activityQueryRef = activityLogsRef
                .orderByChild("timestamp")
                .limitToLast(10);

        activityListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                recentActivityList.clear();

                for (DataSnapshot item :
                        snapshot.getChildren()) {

                    RecentActivity activity =
                            item.getValue(RecentActivity.class);

                    if (activity != null) {
                        recentActivityList.add(activity);
                    }
                }

                Collections.sort(
                        recentActivityList,
                        new Comparator<RecentActivity>() {

                            @Override
                            public int compare(
                                    RecentActivity first,
                                    RecentActivity second) {

                                return Long.compare(
                                        second.getTimestamp(),
                                        first.getTimestamp()
                                );
                            }
                        }
                );

                recentActivityAdapter.notifyDataSetChanged();

                if (recentActivityList.isEmpty()) {

                    tvNoRecentActivity.setText(
                            "No recent activity yet."
                    );

                    tvNoRecentActivity.setVisibility(View.VISIBLE);
                    rvRecentActivity.setVisibility(View.GONE);

                } else {

                    tvNoRecentActivity.setVisibility(View.GONE);
                    rvRecentActivity.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                tvNoRecentActivity.setText(
                        "Unable to load recent activity."
                );

                tvNoRecentActivity.setVisibility(View.VISIBLE);
                rvRecentActivity.setVisibility(View.GONE);
            }
        };

        activityQueryRef.addValueEventListener(activityListener);
    }

    private void setupBottomNavigation() {

        adminBottomNavigation.setSelectedItemId(
                R.id.nav_admin_home
        );

        adminBottomNavigation.setOnItemSelectedListener(
                new BottomNavigationView.OnItemSelectedListener() {

                    @Override
                    public boolean onNavigationItemSelected(
                            @NonNull MenuItem item) {

                        int id = item.getItemId();

                        if (id == R.id.nav_admin_home) {
                            return true;
                        }

                        if (id == R.id.nav_admin_queues) {
                            openQueueManagement();
                            return true;
                        }

                        if (id == R.id.nav_admin_analytics) {
                            startActivity(new Intent(
                                    AdminDashboardActivity.this,
                                    AnalyticsActivity.class
                            ));
                            return true;
                        }

                        if (id == R.id.nav_admin_marketplace) {
                            startActivity(new Intent(
                                    AdminDashboardActivity.this,
                                    MarketplaceActivity.class
                            ));
                            return true;
                        }

                        return false;
                    }
                }
        );
    }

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
                        startActivity(new Intent(
                                AdminDashboardActivity.this,
                                AnalyticsActivity.class
                        ));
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

        tvAdminInitial.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openProfile();
                    }
                }
        );

        btnNotifications.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openNotifications();
                    }
                }
        );
    }

    private void openQueueManagement() {

        startActivity(new Intent(
                AdminDashboardActivity.this,
                QueueManagementActivity.class
        ));
    }

    private void openProfile() {

        startActivity(new Intent(
                AdminDashboardActivity.this,
                ProfileActivity.class
        ));
    }

    private void openNotifications() {
        startActivity(new Intent(
                AdminDashboardActivity.this,
                AdminNotificationActivity.class
        ));
    }
    private void refreshDashboard() {

        loadAdminName();
        loadCustomerCount();

        attachQueueListener();
        attachTokenListener();
        attachActivityListener();

        Toast.makeText(
                this,
                "Dashboard refreshed",
                Toast.LENGTH_SHORT
        ).show();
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

    private void detachActivityListener() {

        if (activityQueryRef != null &&
                activityListener != null) {

            activityQueryRef.removeEventListener(activityListener);

            activityListener = null;
            activityQueryRef = null;
        }
    }

    @Override
    protected void onStart() {
        super.onStart();

        if (firebaseAuth == null ||
                firebaseAuth.getCurrentUser() == null) {
            return;
        }

        loadCustomerCount();

        attachQueueListener();
        attachTokenListener();
        attachActivityListener();
    }

    @Override
    protected void onStop() {
        super.onStop();

        detachQueueListener();
        detachTokenListener();
        detachActivityListener();
    }
}