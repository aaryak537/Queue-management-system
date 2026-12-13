package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class UserDashboardActivity extends AppCompatActivity {

    // Header
    private TextView tvProfileInitial;
    private ImageButton btnNotifications;

    // Dashboard views
    private NestedScrollView dashboardScroll;
    private CardView cardCurrentPosition;
    private CardView cardMyTokens;
    private CardView cardMyQueues;
    private CardView cardNearbyShops;

    // Bottom navigation
    private BottomNavigationView bottomNavigation;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_dashboard);

        initializeViews();
        setupHeaderNavigation();
        setupDashboardCards();
        setupBottomNavigation();
    }

    // =====================================
    // INITIALIZE VIEWS
    // =====================================

    private void initializeViews() {

        // Header
        tvProfileInitial = findViewById(R.id.tvProfileInitial);
        btnNotifications = findViewById(R.id.btnNotifications);

        // Dashboard
        dashboardScroll = findViewById(R.id.dashboardScroll);
        cardCurrentPosition = findViewById(R.id.cardCurrentPosition);

        cardMyTokens = findViewById(R.id.cardMyTokens);
        cardMyQueues = findViewById(R.id.cardMyQueues);
        cardNearbyShops = findViewById(R.id.cardNearbyShops);

        // Bottom navigation
        bottomNavigation = findViewById(R.id.bottomNavigation);
    }

    private void setupHeaderNavigation() {

        // Open Profile
        tvProfileInitial.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openProfile();
                    }
                }
        );

        // Open Notifications
        btnNotifications.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openNotifications();
                    }
                }
        );
    }
    private void setupDashboardCards() {

        // My Tokens
        cardMyTokens.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openToken();
                    }
                }
        );

        // My Queues
        cardMyQueues.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showPendingScreen("My Queues");
                    }
                }
        );


        // Nearby Shops
        cardNearbyShops.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        showPendingScreen("Nearby Shops");
                    }
                }
        );

        // Current Queue Position
        cardCurrentPosition.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        openQueueDetails();
                    }
                }
        );
    }

    // =====================================
    // BOTTOM NAVIGATION
    // =====================================

    private void setupBottomNavigation() {

        // Set Home as selected initially
        bottomNavigation.setSelectedItemId(R.id.navHome);

        bottomNavigation.setOnItemSelectedListener(
                item -> {

                    int itemId = item.getItemId();

                    if (itemId == R.id.navHome) {

                        dashboardScroll.smoothScrollTo(0, 0);
                        return true;

                    } else if (itemId == R.id.navQueues) {

                        showPendingScreen("My Queues");
                        return true;

                    } else if (itemId == R.id.navExplore) {

                        openExploreQueues();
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

        Intent intent = new Intent(
                UserDashboardActivity.this,
                ProfileActivity.class
        );

        startActivity(intent);
    }
    private void openHistory() {

        Intent intent = new Intent(
                UserDashboardActivity.this,
                HistoryActivity.class
        );
        startActivity(intent);
    }
    private void openToken() {

        Intent intent = new Intent(
                UserDashboardActivity.this,
                TokenActivity.class
        );
        startActivity(intent);
    }
    private void openNotifications() {

        Intent intent = new Intent(
                UserDashboardActivity.this,
                NotificationsActivity.class
        );

        startActivity(intent);
    }

    // =====================================
    // EXPLORE QUEUES
    // =====================================

    private void openExploreQueues() {

        Intent intent = new Intent(
                UserDashboardActivity.this,
                FindQueueActivity.class
        );

        startActivity(intent);
    }

    // =====================================
    // QUEUE DETAILS
    // =====================================

    private void openQueueDetails() {

        Intent intent = new Intent(
                UserDashboardActivity.this,
                QueueDetailsActivity.class
        );

        startActivity(intent);
    }

    // =====================================
    // PENDING SCREENS
    // =====================================

    private void showPendingScreen(String screenName) {

        Toast.makeText(
                UserDashboardActivity.this,
                screenName + " screen is not connected yet.",
                Toast.LENGTH_SHORT
        ).show();
    }
}