package com.example.flowq;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import java.util.ArrayList;
import java.util.List;

public class UserDashboardActivity extends AppCompatActivity {

    // Header
    private TextView tvProfileInitial;
    private TextView tvWelcome;
    private ImageButton btnNotifications;

    // Quick action cards
    private CardView cardPromo;
    private CardView cardJoinQueue;
    private CardView cardNearbyShops;
    private CardView cardAnalytics;

    // Active queue
    private CardView cardActiveQueue;
    private TextView tvActiveShopName;
    private TextView tvActiveToken;
    private TextView tvQueueStatus;
    private ProgressBar progressQueue;
    private TextView tvSeeAllQueues;

    // Premium
    private CardView cardPremium;
    private TextView btnGoPro;

    // Bottom navigation
    private LinearLayout navHome;
    private LinearLayout navQueues;
    private LinearLayout navNotifications;
    private LinearLayout navProfile;

    // Notification badge
    private TextView notificationBadge;
    private int unreadCount = 3;

    // Temporary demo data (Firebase will replace this later)
    private final List<String> queueNames = new ArrayList<>();
    private final List<String> notifications = new ArrayList<>();

    private static final int ACTIVE_COLOR = Color.rgb(99, 56, 216);
    private static final int INACTIVE_COLOR = Color.rgb(119, 113, 135);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Change this if your XML filename is different.
        setContentView(R.layout.activity_user_dashboard);

        initializeViews();
        loadDemoData();
        setupNotificationBadge();
        setupClickListeners();
        setupBottomNavigation();

        setNavigationState(navHome);
        updateNotificationBadge();

        // Temporary profile data
        tvWelcome.setText("Hi, Aarya! 👋");
        tvProfileInitial.setText("A");
    }

    // -----------------------------------------
    // 1. INITIALIZE XML VIEWS
    // -----------------------------------------

    private void initializeViews() {

        tvProfileInitial = findViewById(R.id.tvProfileInitial);
        tvWelcome = findViewById(R.id.tvWelcome);
        btnNotifications = findViewById(R.id.btnNotifications);

        cardPromo = findViewById(R.id.cardPromo);
        cardJoinQueue = findViewById(R.id.cardJoinQueue);
        cardNearbyShops = findViewById(R.id.cardNearbyShops);
        cardAnalytics = findViewById(R.id.cardAnalytics);

        cardActiveQueue = findViewById(R.id.cardActiveQueue);
        tvActiveShopName = findViewById(R.id.tvActiveShopName);
        tvActiveToken = findViewById(R.id.tvActiveToken);
        tvQueueStatus = findViewById(R.id.tvQueueStatus);
        progressQueue = findViewById(R.id.progressQueue);
        tvSeeAllQueues = findViewById(R.id.tvSeeAllQueues);

        cardPremium = findViewById(R.id.cardPremium);
        btnGoPro = findViewById(R.id.btnGoPro);

        navHome = findViewById(R.id.navHome);
        navQueues = findViewById(R.id.navQueues);
        navNotifications = findViewById(R.id.navNotifications);
        navProfile = findViewById(R.id.navProfile);
    }

    // -----------------------------------------
    // 2. TEMPORARY DEMO DATA
    // -----------------------------------------

    private void loadDemoData() {

        queueNames.clear();

        queueNames.add("Tea Trendz - Token #24");
        queueNames.add("City Salon - Token #12");
        queueNames.add("Fresh Mart - Token #08");
        queueNames.add("Quick Care Clinic - Token #31");

        notifications.clear();

        notifications.add("Your turn is approaching! Tea Trendz.");
        notifications.add("Your queue token #24 is confirmed.");
        notifications.add("Your estimated waiting time is 12 minutes.");
    }

    // -----------------------------------------
    // 3. NOTIFICATION BADGE
    // -----------------------------------------

    private void setupNotificationBadge() {

        ViewGroup parent = (ViewGroup) btnNotifications.getParent();

        if (parent == null) return;

        int index = parent.indexOfChild(btnNotifications);

        ViewGroup.LayoutParams oldParams =
                btnNotifications.getLayoutParams();

        parent.removeView(btnNotifications);

        FrameLayout wrapper = new FrameLayout(this);
        wrapper.setLayoutParams(oldParams);

        FrameLayout.LayoutParams buttonParams =
                new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                );

        wrapper.addView(btnNotifications, buttonParams);

        notificationBadge = new TextView(this);

        notificationBadge.setTextColor(Color.WHITE);
        notificationBadge.setTextSize(9);
        notificationBadge.setTypeface(null, Typeface.BOLD);
        notificationBadge.setGravity(Gravity.CENTER);
        notificationBadge.setPadding(3, 0, 3, 0);

        GradientDrawable badgeBackground = new GradientDrawable();
        badgeBackground.setShape(GradientDrawable.OVAL);

        notificationBadge.setBackground(badgeBackground);

        FrameLayout.LayoutParams badgeParams =
                new FrameLayout.LayoutParams(
                        19,
                        19,
                        Gravity.TOP | Gravity.END
                );

        wrapper.addView(notificationBadge, badgeParams);

        parent.addView(wrapper, index);
    }

    private void updateNotificationBadge() {

        if (notificationBadge == null) return;

        if (unreadCount > 0) {
            notificationBadge.setVisibility(View.VISIBLE);

            notificationBadge.setText(
                    unreadCount > 9 ? "9+" : String.valueOf(unreadCount)
            );
        } else {
            notificationBadge.setVisibility(View.GONE);
        }
    }

    // -----------------------------------------
    // 4. DASHBOARD CLICK LISTENERS
    // -----------------------------------------

    private void setupClickListeners() {

        tvProfileInitial.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                Intent intent = new Intent(
                        UserDashboardActivity.this,
                        ProfileActivity.class
                );
                startActivity(intent);
            }
        });
        // Notification bell
        btnNotifications.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showNotifications();
            }
        });

        // Promotional banner
        cardPromo.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showMessage(
                        "Welcome to FlowQ",
                        "Find queues, join instantly and track your waiting time."
                );
            }
        });

        // Join queue
        cardJoinQueue.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showQueueList();
            }
        });

        // Nearby shops
        cardNearbyShops.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showMessage(
                        "Nearby Shops",
                        "Nearby shops and stalls will appear here."
                );
            }
        });

        // Analytics
        cardAnalytics.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showMessage(
                        "Your Analytics",
                        "Your queue history and waiting-time analytics will appear here."
                );
            }
        });

        // Active queue details
        cardActiveQueue.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showActiveQueueDetails();
            }
        });

        // See all queues
        tvSeeAllQueues.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showAllQueues();
            }
        });

        // Premium card
        cardPremium.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showPremiumDialog();
            }
        });

        // Go Pro
        btnGoPro.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                showPremiumDialog();
            }
        });
    }

    // -----------------------------------------
    // 5. BOTTOM NAVIGATION
    // -----------------------------------------

    private void setupBottomNavigation() {

        navHome.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setNavigationState(navHome);
                showToast("Home");
            }
        });

        navQueues.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setNavigationState(navQueues);
                showQueueList();
            }
        });

        navNotifications.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setNavigationState(navNotifications);
                showNotifications();
            }
        });

        navProfile.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setNavigationState(navProfile);
                showProfile();
            }
        });
    }

    private void setNavigationState(LinearLayout selected) {

        LinearLayout[] navigationItems = {
                navHome,
                navQueues,
                navNotifications,
                navProfile
        };

        for (LinearLayout item : navigationItems) {

            if (item == null) continue;

            int color = item == selected
                    ? ACTIVE_COLOR
                    : INACTIVE_COLOR;

            for (int i = 0; i < item.getChildCount(); i++) {

                View child = item.getChildAt(i);

                if (child instanceof TextView) {
                    ((TextView) child).setTextColor(color);

                    ((TextView) child).setTypeface(
                            null,
                            item == selected
                                    ? Typeface.BOLD
                                    : Typeface.NORMAL
                    );
                }
            }
        }
    }

    // -----------------------------------------
    // 6. QUEUE LIST
    // -----------------------------------------

    private void showQueueList() {

        final String[] items = {
                "Tea Trendz",
                "City Salon",
                "Fresh Mart",
                "Quick Care Clinic"
        };

        AlertDialog.Builder builder =
                new AlertDialog.Builder(this);

        builder.setTitle("Choose a Queue");

        builder.setItems(items, new android.content.DialogInterface.OnClickListener() {
            @Override
            public void onClick(
                    android.content.DialogInterface dialog,
                    int which
            ) {
                showMessage(
                        items[which],
                        "Queue details will be available here. Backend integration will be added later."
                );
            }
        });

        builder.setNegativeButton("Close", null);
        builder.show();
    }

    private void showAllQueues() {

        AlertDialog.Builder builder =
                new AlertDialog.Builder(this);

        builder.setTitle("All Queues");

        builder.setItems(
                queueNames.toArray(new String[0]),
                new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(
                            android.content.DialogInterface dialog,
                            int which
                    ) {
                        showMessage(
                                "Queue Details",
                                queueNames.get(which)
                        );
                    }
                }
        );

        builder.setNegativeButton("Close", null);
        builder.show();
    }

    // -----------------------------------------
    // 7. ACTIVE QUEUE DETAILS
    // -----------------------------------------

    private void showActiveQueueDetails() {

        showMessage(
                "Active Queue - Tea Trendz",
                "Token Number: #24\n" +
                        "Estimated Waiting Time: 12 minutes\n" +
                        "Status: Active\n" +
                        "Progress: 35%"
        );
    }

    // -----------------------------------------
    // 8. NOTIFICATIONS
    // -----------------------------------------

    private void showNotifications() {

        final String[] notificationItems =
                notifications.toArray(new String[0]);

        AlertDialog.Builder builder =
                new AlertDialog.Builder(this);

        builder.setTitle("Notifications (" + unreadCount + " unread)");

        if (notificationItems.length == 0) {

            builder.setMessage("You're all caught up!");
        } else {

            builder.setItems(
                    notificationItems,
                    new android.content.DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(
                                android.content.DialogInterface dialog,
                                int which
                        ) {
                            if (unreadCount > 0) {
                                unreadCount--;
                            }

                            updateNotificationBadge();

                            showMessage(
                                    "Notification",
                                    notificationItems[which] +
                                            "\n\nThis notification has been opened."
                            );
                        }
                    }
            );
        }

        builder.setPositiveButton(
                "Mark all as read",
                new android.content.DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(
                            android.content.DialogInterface dialog,
                            int which
                    ) {
                        unreadCount = 0;
                        updateNotificationBadge();
                        showToast("All notifications marked as read.");
                    }
                }
        );

        builder.setNegativeButton("Close", null);

        builder.show();
    }

    // -----------------------------------------
    // 9. PROFILE
    // -----------------------------------------

    private void showProfile() {

        showMessage(
                "My Profile",
                "Name: Aarya\n" +
                        "Account Type: User\n" +
                        "Application: FlowQ\n\n" +
                        "Profile details and editing will be connected later."
        );
    }

    // -----------------------------------------
    // 10. PREMIUM
    // -----------------------------------------

    private void showPremiumDialog() {

        new AlertDialog.Builder(this)
                .setTitle("FlowQ Premium")
                .setMessage(
                        "Unlock exclusive FlowQ features.\n\n" +
                                "Premium features and payment integration will be added later."
                )
                .setPositiveButton("Explore", null)
                .setNegativeButton("Close", null)
                .show();
    }

    // -----------------------------------------
    // 11. COMMON HELPERS
    // -----------------------------------------

    private void showMessage(String title, String message) {

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showToast(String message) {
        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }
}
