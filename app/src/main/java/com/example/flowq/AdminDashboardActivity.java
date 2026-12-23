package com.example.flowq;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.material.bottomnavigation.BottomNavigationView;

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
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AdminDashboardActivity extends AppCompatActivity {

    private TextView tvAdminInitial;
    private TextView tvAdminName;
    private TextView tvCustomerCount;
    private TextView tvWaitingNow;
    private TextView tvServedToday;
    private TextView tvNoRecentActivity;

    private ImageButton btnNotifications;
    private BottomNavigationView adminBottomNavigation;
    private CardView btnQueueManagement;
    private CardView btnAnalytics;
    private CardView btnManageAllQueues;
    private CardView btnRefresh;

    private LinearLayout layoutDashboardQueues;
    private RecyclerView rvRecentActivity;

    private ArrayList<RecentActivity> recentActivityList;
    private RecentAdapter recentActivityAdapter;

    private FirebaseAuth firebaseAuth;
    private DatabaseReference databaseReference;
    private DatabaseReference usersReference;
    private DatabaseReference queuesReference;
    private DatabaseReference tokensReference;
    private DatabaseReference activityLogsRef;

    private Query activityQueryRef;
    private ValueEventListener activityListener;
    private ValueEventListener tokenStatisticsListener;
    private ValueEventListener dashboardQueueListener;

    private DataSnapshot latestQueues;
    private DataSnapshot latestTokens;

    private int waitingCount;
    private int servedCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);

        initializeFirebase();
        initializeViews();
        initializeRecentActivity();
        setupBottomNavigation();
        setClickListeners();

        loadAdminName();
        loadCustomerCount();
        loadTokenStatistics();
        loadDashboardQueues();
    }

    private void initializeFirebase() {
        firebaseAuth = FirebaseAuth.getInstance();
        databaseReference = FirebaseDatabase.getInstance().getReference();
        usersReference = databaseReference.child("Users");
        queuesReference = databaseReference.child("Queues");
        tokensReference = databaseReference.child("Tokens");
    }

    private void initializeViews() {
        tvAdminInitial = findViewById(R.id.tvAdminInitial);
        tvAdminName = findViewById(R.id.tvAdminName);
        tvCustomerCount = findViewById(R.id.tvCustomerCount);
        tvWaitingNow = findViewById(R.id.tvWaitingNow);
        tvServedToday = findViewById(R.id.tvServedToday);
        tvNoRecentActivity = findViewById(R.id.tvNoRecentActivity);

        btnNotifications = findViewById(R.id.btnNotifications);
        adminBottomNavigation = findViewById(R.id.adminBottomNavigation);
        btnQueueManagement = findViewById(R.id.btnQueueManagement);
        btnAnalytics = findViewById(R.id.btnAnalytics);
        btnManageAllQueues = findViewById(R.id.btnManageAllQueues);
        btnRefresh = findViewById(R.id.btnRefresh);

        layoutDashboardQueues = findViewById(R.id.layoutDashboardQueues);
        findViewById(R.id.btnCreateQueue).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showCreateQueueDialog();
            }
        });
    }

    private void initializeRecentActivity() {
        rvRecentActivity = findViewById(R.id.rvRecentActivity);
        recentActivityList = new ArrayList<>();
        recentActivityAdapter = new RecentAdapter(recentActivityList);
        rvRecentActivity.setLayoutManager(new LinearLayoutManager(this));
        rvRecentActivity.setAdapter(recentActivityAdapter);
        rvRecentActivity.setNestedScrollingEnabled(false);

        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) {
            tvNoRecentActivity.setText("Please log in to view activity.");
            tvNoRecentActivity.setVisibility(View.VISIBLE);
            rvRecentActivity.setVisibility(View.GONE);
            return;
        }

        activityLogsRef = databaseReference.child("ActivityLogs")
                .child(currentUser.getUid());
        loadRecentActivities();
    }

    private void loadRecentActivities() {
        activityQueryRef = activityLogsRef.orderByChild("timestamp").limitToLast(10);
        activityListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                recentActivityList.clear();
                for (DataSnapshot data : snapshot.getChildren()) {
                    RecentActivity activity = data.getValue(RecentActivity.class);
                    if (activity != null) {
                        recentActivityList.add(activity);
                    }
                }
                Collections.reverse(recentActivityList);
                recentActivityAdapter.notifyDataSetChanged();

                boolean empty = recentActivityList.isEmpty();
                tvNoRecentActivity.setText(empty
                        ? "No recent activity yet."
                        : "");
                tvNoRecentActivity.setVisibility(empty ? View.VISIBLE : View.GONE);
                rvRecentActivity.setVisibility(empty ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                tvNoRecentActivity.setText("Unable to load recent activity: "
                        + error.getMessage());
                tvNoRecentActivity.setVisibility(View.VISIBLE);
                rvRecentActivity.setVisibility(View.GONE);
            }
        };
        activityQueryRef.addValueEventListener(activityListener);
    }

    private void setClickListeners() {
        btnQueueManagement.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openQueueManagement();
            }
        });

        btnManageAllQueues.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openQueueManagement();
            }
        });

        btnAnalytics.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(AdminDashboardActivity.this,
                        AnalyticsActivity.class));
            }
        });

        btnRefresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                loadAdminName();
                loadCustomerCount();
                loadTokenStatistics();
                Toast.makeText(AdminDashboardActivity.this,
                        "Dashboard refreshed", Toast.LENGTH_SHORT).show();
            }
        });

        tvAdminInitial.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(AdminDashboardActivity.this,
                        ProfileActivity.class));
            }
        });

        btnNotifications.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                startActivity(new Intent(AdminDashboardActivity.this,
                        NotificationsActivity.class));
            }
        });
    }

    private void loadAdminName() {
        FirebaseUser currentUser = firebaseAuth.getCurrentUser();
        if (currentUser == null) return;

        usersReference.child(currentUser.getUid()).child("name")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        String name = snapshot.getValue(String.class);
                        if (name != null && !name.trim().isEmpty()) {
                            tvAdminName.setText("Welcome back, " + name);
                            tvAdminInitial.setText(name.substring(0, 1)
                                    .toUpperCase(Locale.ROOT));
                        } else {
                            tvAdminName.setText("Welcome back, Admin");
                            tvAdminInitial.setText("A");
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        tvAdminName.setText("Welcome back, Admin");
                    }
                });
    }

    private void loadCustomerCount() {
        usersReference.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                int count = 0;
                for (DataSnapshot user : snapshot.getChildren()) {
                    String role = user.child("role").getValue(String.class);
                    if ("Customer".equalsIgnoreCase(role)
                            || "User".equalsIgnoreCase(role)) {
                        count++;
                    }
                }
                tvCustomerCount.setText(String.valueOf(count));
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                tvCustomerCount.setText("--");
                Toast.makeText(AdminDashboardActivity.this,
                        "Customer count unavailable: " + error.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void loadTokenStatistics() {
        if (tokenStatisticsListener != null) {
            tokensReference.removeEventListener(tokenStatisticsListener);
        }

        tokenStatisticsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                latestTokens = snapshot;
                waitingCount = 0;
                servedCount = 0;

                for (DataSnapshot token : snapshot.getChildren()) {
                    String status = token.child("status").getValue(String.class);
                    if (status == null) continue;

                    if (isWaiting(status)) {
                        waitingCount++;
                    } else if (isServed(status)) {
                        servedCount++;
                    }
                }

                tvWaitingNow.setText(String.valueOf(waitingCount));
                tvServedToday.setText(String.valueOf(servedCount));
                renderDashboardQueues();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(AdminDashboardActivity.this,
                        "Unable to load token statistics: " + error.getMessage(),
                        Toast.LENGTH_SHORT).show();
            }
        };
        tokensReference.addValueEventListener(tokenStatisticsListener);
    }

    private void loadDashboardQueues() {
        dashboardQueueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                latestQueues = snapshot;
                renderDashboardQueues();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                layoutDashboardQueues.removeAllViews();
                addDashboardMessage("Unable to load queues: " + error.getMessage());
            }
        };
        queuesReference.addValueEventListener(dashboardQueueListener);
    }

    private void renderDashboardQueues() {
        if (layoutDashboardQueues == null || latestQueues == null) return;
        layoutDashboardQueues.removeAllViews();

        if (!latestQueues.exists() || latestQueues.getChildrenCount() == 0) {
            addDashboardMessage("No queues created yet. Select Create Queue to add your first queue.");
            return;
        }

        for (DataSnapshot queue : latestQueues.getChildren()) {
            String queueId = queue.getKey();
            String name = getQueueName(queue);
            if (name == null || name.trim().isEmpty()) name = "Unnamed queue";

            String category = readString(queue, "category", "type");
            String service = readString(queue, "service", "serviceName");
            boolean active = isQueueActive(queue);
            int waiting = getWaitingCount(queueId);

            CardView card = new CardView(this);
            card.setRadius(dp(18));
            card.setCardElevation(dp(3));
            card.setUseCompatPadding(true);
            card.setCardBackgroundColor(0xFFFFFFFF);

            LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(16), dp(14), dp(16), dp(14));

            LinearLayout top = new LinearLayout(this);
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.setOrientation(LinearLayout.HORIZONTAL);

            LinearLayout labels = new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.setLayoutParams(new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1));

            TextView title = new TextView(this);
            title.setText(name);
            title.setTextColor(0xFF17136F);
            title.setTextSize(16);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            labels.addView(title);

            String subtitle = "";
            if (category != null) subtitle = category;
            if (service != null && !service.trim().isEmpty()) {
                subtitle += subtitle.isEmpty() ? service : " • " + service;
            }
            TextView detail = new TextView(this);
            detail.setText(subtitle.isEmpty() ? "Queue service" : subtitle);
            detail.setTextColor(0xFF77718F);
            detail.setTextSize(12);
            LinearLayout.LayoutParams detailParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            detailParams.topMargin = dp(4);
            labels.addView(detail, detailParams);
            top.addView(labels);

            TextView status = new TextView(this);
            status.setText(active ? "● Open" : "● Paused");
            status.setTextColor(active ? 0xFF07966C : 0xFFD98225);
            status.setTextSize(11);
            status.setTypeface(null, android.graphics.Typeface.BOLD);
            top.addView(status);
            body.addView(top);

            TextView count = new TextView(this);
            count.setText(waiting + " customers waiting");
            count.setTextColor(0xFF514A91);
            count.setTextSize(13);
            LinearLayout.LayoutParams countParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            countParams.topMargin = dp(12);
            body.addView(count, countParams);

            TextView manage = new TextView(this);
            manage.setText("Manage queue  →");
            manage.setTextColor(0xFF6138D8);
            manage.setTextSize(12);
            manage.setTypeface(null, android.graphics.Typeface.BOLD);
            LinearLayout.LayoutParams manageParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            manageParams.topMargin = dp(9);
            body.addView(manage, manageParams);

            card.addView(body);
            LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            cardParams.bottomMargin = dp(10);
            layoutDashboardQueues.addView(card, cardParams);

            final String selectedQueueId = queueId;
            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Intent intent = new Intent(AdminDashboardActivity.this,
                            QueueManagementActivity.class);
                    intent.putExtra("queueId", selectedQueueId);
                    startActivity(intent);
                }
            });
        }
    }

    private int getWaitingCount(String queueId) {
        int count = 0;
        if (latestTokens == null || queueId == null) return count;
        for (DataSnapshot token : latestTokens.getChildren()) {
            String tokenQueueId = token.child("queueId").getValue(String.class);
            String status = token.child("status").getValue(String.class);
            if (queueId.equals(tokenQueueId) && isWaiting(status)) count++;
        }
        return count;
    }

    private void addDashboardMessage(String message) {
        TextView empty = new TextView(this);
        empty.setText(message);
        empty.setTextColor(0xFF77718F);
        empty.setTextSize(13);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(16), dp(24), dp(16), dp(24));
        layoutDashboardQueues.addView(empty);
    }

    private void showCreateQueueDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);

        final EditText nameInput = createInput("Queue name");
        final EditText categoryInput = createInput("Category (e.g. Healthcare, Retail)");
        final EditText serviceInput = createInput("Service name");
        final EditText locationInput = createInput("Location / address");

        form.addView(nameInput);
        form.addView(categoryInput);
        form.addView(serviceInput);
        form.addView(locationInput);

        new AlertDialog.Builder(this)
                .setTitle("Create New Queue")
                .setView(form)
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Create", (dialog, which) -> {
                    String name = nameInput.getText().toString().trim();
                    String category = categoryInput.getText().toString().trim();
                    String service = serviceInput.getText().toString().trim();
                    String location = locationInput.getText().toString().trim();

                    if (name.isEmpty() || service.isEmpty()) {
                        Toast.makeText(this, "Queue name and service are required.",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    saveNewQueue(name, category, service, location);
                })
                .show();
    }

    private EditText createInput(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setTextSize(14);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        return input;
    }

    private void saveNewQueue(String name, String category,
                              String service, String location) {
        FirebaseUser user = firebaseAuth.getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Please log in again.", Toast.LENGTH_SHORT).show();
            return;
        }

        DatabaseReference newQueueRef = queuesReference.push();
        Map<String, Object> queue = new HashMap<>();
        queue.put("queueId", newQueueRef.getKey());
        queue.put("name", name);
        queue.put("queueName", name);
        queue.put("category", category);
        queue.put("service", service);
        queue.put("serviceName", service);
        queue.put("location", location);
        queue.put("address", location);
        queue.put("status", "Open");
        queue.put("isActive", true);
        queue.put("lastTokenNumber", 0);
        queue.put("peopleWaiting", 0);
        queue.put("waitingCount", 0);
        queue.put("currentlyServing", 0);
        queue.put("estimatedWait", 0);
        queue.put("createdAt", System.currentTimeMillis());
        queue.put("createdBy", user.getUid());

        newQueueRef.setValue(queue)
                .addOnSuccessListener(unused -> {
                    Toast.makeText(this, "Queue created successfully.",
                            Toast.LENGTH_SHORT).show();
                    QueueHelper.logAdminAction(user.getUid(),
                            "Queue created", name + " queue was created.");
                })
                .addOnFailureListener(error ->
                        Toast.makeText(this, "Could not create queue: "
                                + error.getMessage(), Toast.LENGTH_LONG).show());
    }

    private String getQueueName(DataSnapshot queue) {
        return readString(queue, "name", "queueName", "shopName", "hospitalName");
    }

    private String readString(DataSnapshot snapshot, String... keys) {
        for (String key : keys) {
            String value = snapshot.child(key).getValue(String.class);
            if (value != null && !value.trim().isEmpty()) return value.trim();
        }
        return null;
    }

    private boolean isQueueActive(DataSnapshot queue) {
        Boolean active = queue.child("isActive").getValue(Boolean.class);
        if (active != null) return active;
        String status = queue.child("status").getValue(String.class);
        return status != null && (status.equalsIgnoreCase("open")
                || status.equalsIgnoreCase("active"));
    }

    private boolean isWaiting(String status) {
        return status != null && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next"));
    }

    private boolean isServed(String status) {
        return status != null && (status.equalsIgnoreCase("Served")
                || status.equalsIgnoreCase("Completed"));
    }

    private void setupBottomNavigation() {
        adminBottomNavigation.setSelectedItemId(R.id.nav_admin_home);
        adminBottomNavigation.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_admin_home) return true;

            if (id == R.id.nav_admin_queues) {
                startActivity(new Intent(this, QueueManagementActivity.class));
                return true;
            }
            if (id == R.id.nav_admin_analytics) {
                startActivity(new Intent(this, AnalyticsActivity.class));
                return true;
            }
            if (id == R.id.nav_admin_marketplace) {
                startActivity(new Intent(this, MarketplaceActivity.class));
                return true;
            }
            return false;
        });
    }

    private void openQueueManagement() {
        startActivity(new Intent(this, QueueManagementActivity.class));
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firebaseAuth != null && firebaseAuth.getCurrentUser() != null) {
            loadCustomerCount();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (activityQueryRef != null && activityListener != null) {
            activityQueryRef.removeEventListener(activityListener);
        }
        if (tokensReference != null && tokenStatisticsListener != null) {
            tokensReference.removeEventListener(tokenStatisticsListener);
        }
        if (queuesReference != null && dashboardQueueListener != null) {
            queuesReference.removeEventListener(dashboardQueueListener);
        }
    }
}
