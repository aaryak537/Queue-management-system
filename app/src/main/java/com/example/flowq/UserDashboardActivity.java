package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.LinearLayout;

import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

public class UserDashboardActivity extends AppCompatActivity {

    // Profile views
    private TextView tvProfileInitial;
    private CardView cardProfile;
    private LinearLayout navProfile;

    // Notification views
    private ImageButton btnNotifications;
    private CardView cardNotifications;
    private LinearLayout navNotifications;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_dashboard);

        // Initialize profile views
        tvProfileInitial = findViewById(R.id.tvProfileInitial);
        cardProfile = findViewById(R.id.cardProfile);
        navProfile = findViewById(R.id.navProfile);

        // Initialize notification views
        btnNotifications = findViewById(R.id.btnNotifications);
        cardNotifications = findViewById(R.id.cardNotifications);
        navNotifications = findViewById(R.id.navNotifications);

        // Profile click listeners
        tvProfileInitial.setOnClickListener(v -> openProfile());
        cardProfile.setOnClickListener(v -> openProfile());
        navProfile.setOnClickListener(v -> openProfile());

        // Notification click listeners
        btnNotifications.setOnClickListener(v -> openNotifications());
        cardNotifications.setOnClickListener(v -> openNotifications());
        navNotifications.setOnClickListener(v -> openNotifications());
    }

    // Open Profile screen
    private void openProfile() {
        Intent intent = new Intent(
                UserDashboardActivity.this,
                ProfileActivity.class
        );
        startActivity(intent);
    }

    // Open Notifications screen
    private void openNotifications() {
        Intent intent = new Intent(
                UserDashboardActivity.this,
                NotificationsActivity.class
        );
        startActivity(intent);
    }
}
