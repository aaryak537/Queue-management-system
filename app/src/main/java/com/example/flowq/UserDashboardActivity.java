package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashSet;
import java.util.Set;

public class UserDashboardActivity extends AppCompatActivity {

    private TextView tvProfileInitial;
    private TextView tvWelcome;
    private TextView tvCurrentPosition;
    private TextView tvQueueCategory;
    private TextView tvEstimatedWait;
    private TextView tvNotificationDot;
    private TextView tvMyQueuesSubtitle;
    private TextView tvMyTokensSubtitle;

    private ImageButton btnNotifications;
    private Button btnJoinQueue;

    private NestedScrollView dashboardScroll;

    private CardView cardCurrentPosition;
    private CardView cardMyTokens;
    private CardView cardMyQueues;
    private CardView cardNearbyShops;

    private BottomNavigationView bottomNavigation;

    private FirebaseAuth auth;

    private DatabaseReference userRef;
    private DatabaseReference userTokensRef;
    private DatabaseReference notificationsRef;

    private ValueEventListener profileListener;
    private ValueEventListener tokensListener;
    private ValueEventListener notificationsListener;

    private String latestTokenId;
    private String latestQueueId;

    private int activeTokenCount;
    private int activeQueueCount;

    // Explore views
    private CardView cardNearbyShops;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_dashboard);

        auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() == null) {
            showMessage("Please login again.");
            finish();
            return;
        }

        initializeFirebase();
        initializeViews();
        setupHeaderNavigation();
        setupDashboardCards();
        setupBottomNavigation();
        startLiveListeners();
        if (navNotifications != null) navNotifications.setOnClickListener(v -> openNotifications());

        // Explore click listener
        if (cardNearbyShops != null) {
            cardNearbyShops.setOnClickListener(v -> openExplore());
        }
>>>>>>> 0e7c9a1 (Fix login layout clipping, replace background red dot, and redesign Explore screen)
    }

    private void initializeFirebase() {

        String uid = auth.getCurrentUser().getUid();

        DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        userRef = root.child("Users").child(uid);

        userTokensRef = root.child("UserTokens").child(uid);

        notificationsRef = root.child("Notifications").child(uid);
    }

    private void initializeViews() {

        tvProfileInitial = findViewById(R.id.tvProfileInitial);
        tvWelcome = findViewById(R.id.tvWelcome);

        tvCurrentPosition = findViewById(R.id.tvCurrentPosition);
        tvQueueCategory = findViewById(R.id.tvQueueCategory);
        tvEstimatedWait = findViewById(R.id.tvEstimatedWait);

        tvNotificationDot = findViewById(R.id.tvNotificationDot);

        tvMyQueuesSubtitle = findViewById(R.id.tvMyQueuesSubtitle);
        tvMyTokensSubtitle = findViewById(R.id.tvMyTokensSubtitle);

        btnNotifications = findViewById(R.id.btnNotifications);
        btnJoinQueue = findViewById(R.id.btnJoinQueue);

        dashboardScroll = findViewById(R.id.dashboardScroll);

        cardCurrentPosition = findViewById(R.id.cardCurrentPosition);
        cardMyTokens = findViewById(R.id.cardMyTokens);
        cardMyQueues = findViewById(R.id.cardMyQueues);
        cardNearbyShops = findViewById(R.id.cardNearbyShops);

        bottomNavigation = findViewById(R.id.bottomNavigation);

        showNoActiveToken();
    }

    private void setupHeaderNavigation() {

        tvProfileInitial.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openProfile();
            }
        });

        btnNotifications.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openNotifications();
            }
        });
    }

    private void setupDashboardCards() {

        // Main quick action: Find and join a queue.
        btnJoinQueue.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openFindQueues();
            }
        });

        // My Tokens.
        cardMyTokens.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openLatestActiveToken();
            }
        });

        // My Queues.
        cardMyQueues.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openMyQueues();
            }
        });

        // Explore shops.
        cardNearbyShops.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openExplore();
            }
        });

        // Current position.
        cardCurrentPosition.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {

                if (latestTokenId != null) {
                    openLatestActiveToken();
                } else {
                    openFindQueues();
                }
            }
        });
    }

    private void setupBottomNavigation() {

        bottomNavigation.setSelectedItemId(R.id.navHome);

        bottomNavigation.setOnItemSelectedListener(
                new BottomNavigationView.OnItemSelectedListener() {

                    @Override
                    public boolean onNavigationItemSelected(
                            @NonNull android.view.MenuItem item) {

                        int itemId = item.getItemId();

                        if (itemId == R.id.navHome) {
                            dashboardScroll.smoothScrollTo(0, 0);
                            return true;
                        }

                        if (itemId == R.id.navQueues) {
                            openMyQueues();
                            return true;
                        }

                        if (itemId == R.id.navExplore) {
                            openExplore();
                            return true;
                        }

                        if (itemId == R.id.navHistory) {
                            openHistory();
                            return true;
                        }

                        return false;
                    }
                }
        );
    }

    private void startLiveListeners() {

        listenToProfile();
        listenToUserTokens();
        listenToNotifications();
    }

    private void listenToProfile() {

        profileListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                String name = getFirstAvailable(
                        snapshot,
                        "name",
                        "fullName",
                        "username"
                );

                if (name == null || name.trim().isEmpty()) {

                    if (auth.getCurrentUser() != null
                            && auth.getCurrentUser().getDisplayName() != null) {

                        name = auth.getCurrentUser().getDisplayName();
                    }
                }

                if (name == null || name.trim().isEmpty()) {
                    name = "Customer";
                }

                tvWelcome.setText("Hello, " + name + "!");

                tvProfileInitial.setText(
                        name.substring(0, 1).toUpperCase()
                );
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showMessage("Unable to load profile.");
            }
        };

        userRef.addValueEventListener(profileListener);
    }

    private void listenToUserTokens() {

        tokensListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                activeTokenCount = 0;
                activeQueueCount = 0;

                latestTokenId = null;
                latestQueueId = null;

                long latestTimestamp = Long.MIN_VALUE;

                Set<String> queueIds = new HashSet<>();

                DataSnapshot latestToken = null;

                for (DataSnapshot item : snapshot.getChildren()) {

                    String status = item.child("status")
                            .getValue(String.class);

                    if (!isActiveStatus(status)) {
                        continue;
                    }

                    activeTokenCount++;

                    String queueId = item.child("queueId")
                            .getValue(String.class);

                    if (queueId != null && !queueId.trim().isEmpty()) {
                        queueIds.add(queueId);
                    }

                    long timestamp = getTimestamp(item);

                    if (latestToken == null
                            || timestamp > latestTimestamp) {

                        latestToken = item;
                        latestTimestamp = timestamp;
                    }
                }

                activeQueueCount = queueIds.size();

                tvMyQueuesSubtitle.setText(
                        activeQueueCount + " active queue(s)"
                );

                tvMyTokensSubtitle.setText(
                        activeTokenCount + " active token(s)"
                );

                if (latestToken == null) {
                    showNoActiveToken();
                    return;
                }

                latestTokenId = latestToken.getKey();

                latestQueueId = latestToken.child("queueId")
                        .getValue(String.class);

                String tokenNumber = latestToken.child("tokenNumber")
                        .getValue(String.class);

                String queueName = getFirstAvailable(
                        latestToken,
                        "queueName",
                        "shopName",
                        "organizationName"
                );

                String serviceName = getFirstAvailable(
                        latestToken,
                        "serviceName",
                        "service"
                );

                if (tokenNumber == null || tokenNumber.trim().isEmpty()) {
                    tokenNumber = "—";
                }

                tvCurrentPosition.setText(tokenNumber);

                if (queueName == null) {
                    queueName = "Your active queue";
                }

                if (serviceName != null) {
                    tvQueueCategory.setText(
                            queueName + " • " + serviceName
                    );
                } else {
                    tvQueueCategory.setText(queueName);
                }

                Object waitValue = latestToken
                        .child("estimatedWaitMinutes").getValue();

                if (!(waitValue instanceof Number)) {
                    waitValue = latestToken
                            .child("estimatedWait").getValue();
                }

                if (waitValue instanceof Number) {
                    tvEstimatedWait.setText(
                            "~ " + ((Number) waitValue).intValue() + " min"
                    );
                } else {
                    tvEstimatedWait.setText("Wait time updating");
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showMessage("Unable to load your tokens.");
            }
        };

        userTokensRef.addValueEventListener(tokensListener);
    }

    private void listenToNotifications() {

        notificationsListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                boolean hasUnread = false;

                for (DataSnapshot item : snapshot.getChildren()) {

                    Boolean isRead = item.child("isRead")
                            .getValue(Boolean.class);

                    if (isRead == null || !isRead) {
                        hasUnread = true;
                        break;
                    }
                }

                tvNotificationDot.setVisibility(
                        hasUnread ? View.VISIBLE : View.GONE
                );
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                tvNotificationDot.setVisibility(View.GONE);
            }
        };

        notificationsRef.addValueEventListener(notificationsListener);
    }

    private void showNoActiveToken() {

        latestTokenId = null;
        latestQueueId = null;

        tvCurrentPosition.setText("—");
        tvQueueCategory.setText("You have no active queue");
        tvEstimatedWait.setText("Join a queue to get started");
    }

    private boolean isActiveStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next")
                || status.equalsIgnoreCase("Serving"));
    }

    private long getTimestamp(DataSnapshot item) {

        Object value = item.child("createdAt").getValue();

        if (!(value instanceof Number)) {
            value = item.child("timestamp").getValue();
        }

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        return 0;
    }

    private String getFirstAvailable(
            DataSnapshot snapshot,
            String... keys) {

        for (String key : keys) {

            String value = snapshot.child(key)
                    .getValue(String.class);

            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }

        return null;
    }

    private void openLatestActiveToken() {

        if (latestTokenId == null) {
            showMessage("You don't have an active token. Join a queue first.");
            openFindQueues();
            return;
        }

        Intent intent = new Intent(
                UserDashboardActivity.this,
                TokenActivity.class
        );

        intent.putExtra("tokenId", latestTokenId);
        intent.putExtra("queueId", latestQueueId);

        startActivity(intent);
    }

    private void openFindQueues() {
        startActivity(new Intent(
                UserDashboardActivity.this,
                FindQueueActivity.class
        ));
    }

    private void openProfile() {
        startActivity(new Intent(
                UserDashboardActivity.this,
                ProfileActivity.class
        ));
    }

    private void openHistory() {
        startActivity(new Intent(
                UserDashboardActivity.this,
                HistoryActivity.class
        ));
    }

    private void openMyQueues() {
        startActivity(new Intent(
                UserDashboardActivity.this,
                MyQueueActivity.class
        ));
    }

    private void openNotifications() {
        startActivity(new Intent(
                UserDashboardActivity.this,
                NotificationsActivity.class
        ));
    }

    private void openExplore() {
        startActivity(new Intent(
                UserDashboardActivity.this,
                ExploreActivity.class
        ));
    }

    private void showMessage(String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (userRef != null && profileListener != null) {
            userRef.removeEventListener(profileListener);
        }

        if (userTokensRef != null && tokensListener != null) {
            userTokensRef.removeEventListener(tokensListener);
        }

        if (notificationsRef != null && notificationsListener != null) {
            notificationsRef.removeEventListener(notificationsListener);
        }
    }
}
