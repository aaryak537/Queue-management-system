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
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class UserDashboardActivity extends AppCompatActivity {

    private TextView tvProfileInitial;
    private ImageButton btnNotifications;

    private NestedScrollView dashboardScroll;

    private CardView cardCurrentPosition;
    private CardView cardMyTokens;
    private CardView cardMyQueues;
    private CardView cardNearbyShops;

    private BottomNavigationView bottomNavigation;

    private DatabaseReference userTokensRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_dashboard);

        if (!initializeFirebase()) {
            finish();
            return;
        }

        initializeViews();
        setupHeaderNavigation();
        setupDashboardCards();
        setupBottomNavigation();
    }

    private boolean initializeFirebase() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {

            Toast.makeText(
                    this,
                    "Please login again.",
                    Toast.LENGTH_SHORT
            ).show();

            return false;
        }

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        userTokensRef = FirebaseDatabase.getInstance()
                .getReference("UserTokens")
                .child(uid);

        return true;
    }

    private void initializeViews() {

        tvProfileInitial =
                findViewById(R.id.tvProfileInitial);

        btnNotifications =
                findViewById(R.id.btnNotifications);

        dashboardScroll =
                findViewById(R.id.dashboardScroll);

        cardCurrentPosition =
                findViewById(R.id.cardCurrentPosition);

        cardMyTokens =
                findViewById(R.id.cardMyTokens);

        cardMyQueues =
                findViewById(R.id.cardMyQueues);

        cardNearbyShops =
                findViewById(R.id.cardNearbyShops);

        bottomNavigation =
                findViewById(R.id.bottomNavigation);
    }

    private void setupHeaderNavigation() {

        tvProfileInitial.setOnClickListener(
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

    private void setupDashboardCards() {

        cardMyTokens.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openLatestActiveToken();
                    }
                }
        );

        cardMyQueues.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openMyQueues();
                    }
                }
        );

        cardNearbyShops.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openExplore();
                    }
                }
        );

        cardCurrentPosition.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openLatestActiveToken();
                    }
                }
        );
    }

    private void setupBottomNavigation() {

        bottomNavigation.setSelectedItemId(R.id.navHome);

        bottomNavigation.setOnItemSelectedListener(
                item -> {

                    int itemId = item.getItemId();

                    if (itemId == R.id.navHome) {

                        dashboardScroll.smoothScrollTo(0, 0);
                        return true;

                    } else if (itemId == R.id.navQueues) {

                        openMyQueues();
                        return true;

                    } else if (itemId == R.id.navExplore) {

                        openExplore();
                        return true;

                    } else if (itemId == R.id.navHistory) {

                        openHistory();
                        return true;
                    }

                    return false;
                }
        );
    }

    private void openProfile() {

        startActivity(
                new Intent(
                        UserDashboardActivity.this,
                        ProfileActivity.class
                )
        );
    }

    private void openHistory() {

        startActivity(
                new Intent(
                        UserDashboardActivity.this,
                        HistoryActivity.class
                )
        );
    }

    private void openMyQueues() {

        startActivity(
                new Intent(
                        UserDashboardActivity.this,
                        MyQueueActivity.class
                )
        );
    }

    private void openNotifications() {

        startActivity(
                new Intent(
                        UserDashboardActivity.this,
                        NotificationsActivity.class
                )
        );
    }

    private void openExplore() {

        startActivity(
                new Intent(
                        UserDashboardActivity.this,
                        ExploreActivity.class
                )
        );
    }

    private void openLatestActiveToken() {

        if (userTokensRef == null) {
            showMessage("Please login again.");
            return;
        }

        userTokensRef.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(
                            @NonNull DataSnapshot snapshot) {

                        DataSnapshot latestToken = null;
                        long latestCreatedAt = Long.MIN_VALUE;

                        for (DataSnapshot item :
                                snapshot.getChildren()) {

                            String status = item.child("status")
                                    .getValue(String.class);

                            if (!isActiveStatus(status)) {
                                continue;
                            }

                            long createdAt = getTimestamp(item);

                            if (latestToken == null
                                    || createdAt > latestCreatedAt) {

                                latestToken = item;
                                latestCreatedAt = createdAt;
                            }
                        }

                        if (latestToken == null) {

                            showMessage(
                                    "You don't have an active token."
                            );

                            return;
                        }

                        String tokenId = latestToken.getKey();

                        String queueId = latestToken
                                .child("queueId")
                                .getValue(String.class);

                        if (tokenId == null
                                || tokenId.trim().isEmpty()) {

                            showMessage(
                                    "Token information unavailable."
                            );

                            return;
                        }

                        Intent intent = new Intent(
                                UserDashboardActivity.this,
                                TokenActivity.class
                        );

                        intent.putExtra("tokenId", tokenId);
                        intent.putExtra("queueId", queueId);

                        startActivity(intent);
                    }

                    @Override
                    public void onCancelled(
                            @NonNull DatabaseError error) {

                        showMessage(
                                "Unable to load your token: "
                                        + error.getMessage()
                        );
                    }
                }
        );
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

    private void showMessage(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}