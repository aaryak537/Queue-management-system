package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.bottomnavigation.BottomNavigationView;

public class UserDashboardActivity extends AppCompatActivity {

    private TextView tvProfileInitial;
    private ImageButton btnNotifications;

    private NestedScrollView dashboardScroll;
    private CardView cardCurrentPosition;
    private CardView cardMyTokens;
    private CardView cardMyQueues;
    private CardView cardNearbyShops;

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

    private void initializeViews() {
        tvProfileInitial = findViewById(R.id.tvProfileInitial);
        btnNotifications = findViewById(R.id.btnNotifications);

        dashboardScroll = findViewById(R.id.dashboardScroll);
        cardCurrentPosition = findViewById(R.id.cardCurrentPosition);
        cardMyTokens = findViewById(R.id.cardMyTokens);
        cardMyQueues = findViewById(R.id.cardMyQueues);
        cardNearbyShops = findViewById(R.id.cardNearbyShops);

        bottomNavigation = findViewById(R.id.bottomNavigation);
    }

    private void setupHeaderNavigation() {
        tvProfileInitial.setOnClickListener(v -> openProfile());
        btnNotifications.setOnClickListener(v -> openNotifications());
    }

    private void setupDashboardCards() {
        cardMyTokens.setOnClickListener(v -> openToken());

        cardMyQueues.setOnClickListener(v ->
                showPendingScreen("My Queues"));

        cardNearbyShops.setOnClickListener(v -> openExplore());

        cardCurrentPosition.setOnClickListener(v -> openQueueDetails());
    }

    private void setupBottomNavigation() {
        bottomNavigation.setSelectedItemId(R.id.navHome);

        bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();

            if (itemId == R.id.navHome) {
                dashboardScroll.smoothScrollTo(0, 0);
                return true;

            } else if (itemId == R.id.navQueues) {
                showPendingScreen("My Queues");
                return true;

            } else if (itemId == R.id.navExplore) {
                openExplore();
                return true;

            } else if (itemId == R.id.navHistory) {
                openHistory();
                return true;
            }

            return false;
        });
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

    private void openToken() {
        startActivity(new Intent(
                UserDashboardActivity.this,
                TokenActivity.class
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

    private void openQueueDetails() {
        startActivity(new Intent(
                UserDashboardActivity.this,
                QueueDetailsActivity.class
        ));
    }

    private void showPendingScreen(String screenName) {
        Toast.makeText(
                UserDashboardActivity.this,
                screenName + " screen is not connected yet.",
                Toast.LENGTH_SHORT
        ).show();
    }
}