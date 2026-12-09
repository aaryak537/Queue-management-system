package com.example.flowq;

import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.LinkedHashMap;
import java.util.Map;

public class NotificationsActivity extends AppCompatActivity {

    private TextView btnBack, tabAll, tabUnread;

    private LinearLayout notification1;
    private LinearLayout notification2;
    private LinearLayout notification3;
    private LinearLayout notification4;

    private final Map<Integer, Boolean> readStatus =
            new LinkedHashMap<>();

    private boolean showingUnread = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        initializeViews();
        initializeReadStatus();
        setupClickListeners();

        showAllNotifications();
    }

    // Initialize XML views
    private void initializeViews() {

        btnBack = findViewById(R.id.btnBack);
        tabAll = findViewById(R.id.tabAll);
        tabUnread = findViewById(R.id.tabUnread);

        notification1 = findViewById(R.id.notification1);
        notification2 = findViewById(R.id.notification2);
        notification3 = findViewById(R.id.notification3);
        notification4 = findViewById(R.id.notification4);
    }

    // Initially all four notifications are unread
    private void initializeReadStatus() {

        readStatus.put(R.id.notification1, false);
        readStatus.put(R.id.notification2, false);
        readStatus.put(R.id.notification3, false);
        readStatus.put(R.id.notification4, false);
    }

    // Setup all click listeners
    private void setupClickListeners() {

        btnBack.setOnClickListener(v -> finish());

        tabAll.setOnClickListener(v -> showAllNotifications());

        tabUnread.setOnClickListener(v -> showUnreadNotifications());

        setupNotificationClick(notification1);
        setupNotificationClick(notification2);
        setupNotificationClick(notification3);
        setupNotificationClick(notification4);
    }

    // Handle notification clicks
    private void setupNotificationClick(LinearLayout notification) {

        notification.setOnClickListener(v -> {

            int notificationId = notification.getId();

            // Mark notification as read
            readStatus.put(notificationId, true);

            // Visually distinguish read notifications
            notification.setAlpha(0.65f);

            // Refresh current filter
            if (showingUnread) {
                showUnreadNotifications();
            } else {
                showAllNotifications();
            }
        });
    }

    // Display all notifications
    private void showAllNotifications() {

        showingUnread = false;

        updateTabAppearance();

        notification1.setVisibility(View.VISIBLE);
        notification2.setVisibility(View.VISIBLE);
        notification3.setVisibility(View.VISIBLE);
        notification4.setVisibility(View.VISIBLE);
    }

    // Display only unread notifications
    private void showUnreadNotifications() {

        showingUnread = true;

        updateTabAppearance();

        filterNotification(notification1);
        filterNotification(notification2);
        filterNotification(notification3);
        filterNotification(notification4);
    }

    // Apply unread filter
    private void filterNotification(LinearLayout notification) {

        boolean isRead = Boolean.TRUE.equals(
                readStatus.get(notification.getId())
        );

        notification.setVisibility(
                isRead ? View.GONE : View.VISIBLE
        );
    }

    // Update All / Unread tab styling
    private void updateTabAppearance() {

        if (showingUnread) {

            tabUnread.setBackgroundResource(
                    R.drawable.bg_selected
            );

            tabUnread.setTextColor(
                    android.graphics.Color.WHITE
            );

            tabUnread.setTypeface(null,
                    android.graphics.Typeface.BOLD);

            tabAll.setBackgroundResource(0);

            tabAll.setTextColor(
                    android.graphics.Color.rgb(33, 22, 95)
            );

            tabAll.setTypeface(null,
                    android.graphics.Typeface.NORMAL);

        } else {

            tabAll.setBackgroundResource(
                    R.drawable.bg_selected
            );

            tabAll.setTextColor(
                    android.graphics.Color.WHITE
            );

            tabAll.setTypeface(null,
                    android.graphics.Typeface.BOLD);

            tabUnread.setBackgroundResource(0);

            tabUnread.setTextColor(
                    android.graphics.Color.rgb(33, 22, 95)
            );

            tabUnread.setTypeface(null,
                    android.graphics.Typeface.NORMAL);
        }
    }
}
