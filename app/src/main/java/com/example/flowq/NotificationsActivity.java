package com.example.flowq;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.ChildEventListener;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class NotificationsActivity extends AppCompatActivity {

    private TextView btnBack, tabAll, tabUnread;
    private TextView tvEmptyTitle, tvEmptyMessage;

    private RecyclerView rvNotifications;
    private View layoutEmptyNotifications;

    private FirebaseAuth mAuth;
    private DatabaseReference notificationsReference;
    private Query notificationsQuery;

    private ChildEventListener notificationListener;

    private NotificationAdapter notificationAdapter;

    private final ArrayList<NotificationModel> allNotifications =
            new ArrayList<>();

    private final ArrayList<NotificationModel> displayedNotifications =
            new ArrayList<>();

    private boolean showingUnread = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        initializeViews();

        // Stop initialization if the user is not logged in.
        if (!initializeFirebase()) {
            return;
        }

        setupRecyclerView();
        setupTabs();
        setupBackButton();
        loadNotifications();
    }

    private void initializeViews() {

        btnBack = findViewById(R.id.btnBack);
        tabAll = findViewById(R.id.tabAll);
        tabUnread = findViewById(R.id.tabUnread);

        rvNotifications = findViewById(R.id.rvNotifications);

        layoutEmptyNotifications =
                findViewById(R.id.layoutEmptyNotifications);

        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptyMessage = findViewById(R.id.tvEmptyMessage);
    }

    private boolean initializeFirebase() {

        mAuth = FirebaseAuth.getInstance();

        FirebaseUser currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {

            Toast.makeText(
                    this,
                    "Please login to view notifications.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return false;
        }

        String uid = currentUser.getUid();

        // Same Firebase structure for Admin and Customer.
        notificationsReference = FirebaseDatabase.getInstance()
                .getReference("Notifications")
                .child(uid);

        notificationsQuery = notificationsReference
                .orderByChild("timestamp");

        return true;
    }

    private void setupRecyclerView() {

        rvNotifications.setLayoutManager(
                new LinearLayoutManager(this)
        );

        rvNotifications.setHasFixedSize(false);

        notificationAdapter = new NotificationAdapter(
                displayedNotifications,
                notificationsReference
        );

        rvNotifications.setAdapter(notificationAdapter);
    }

    private void setupTabs() {

        tabAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {

                showingUnread = false;

                updateTabAppearance();
                updateNotificationList();
            }
        });

        tabUnread.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {

                showingUnread = true;

                updateTabAppearance();
                updateNotificationList();
            }
        });

        updateTabAppearance();
    }

    private void updateTabAppearance() {

        if (showingUnread) {

            tabUnread.setBackgroundResource(R.drawable.bg_selected);
            tabUnread.setTextColor(
                    getResources().getColor(android.R.color.white)
            );
            tabUnread.setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
            );

            tabAll.setBackground(null);
            tabAll.setTextColor(
                    android.graphics.Color.parseColor("#21165F")
            );
            tabAll.setTypeface(
                    null,
                    android.graphics.Typeface.NORMAL
            );

        } else {

            tabAll.setBackgroundResource(R.drawable.bg_selected);
            tabAll.setTextColor(
                    getResources().getColor(android.R.color.white)
            );
            tabAll.setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
            );

            tabUnread.setBackground(null);
            tabUnread.setTextColor(
                    android.graphics.Color.parseColor("#21165F")
            );
            tabUnread.setTypeface(
                    null,
                    android.graphics.Typeface.NORMAL
            );
        }
    }

    private void setupBackButton() {

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });
    }

    // LIVE FIREBASE NOTIFICATION LISTENER
    private void loadNotifications() {

        if (notificationsQuery == null) {
            return;
        }

        notificationListener = new ChildEventListener() {

            @Override
            public void onChildAdded(
                    @NonNull DataSnapshot snapshot,
                    String previousChildName) {

                addOrUpdateNotification(snapshot);
            }

            @Override
            public void onChildChanged(
                    @NonNull DataSnapshot snapshot,
                    String previousChildName) {

                addOrUpdateNotification(snapshot);
            }

            @Override
            public void onChildRemoved(
                    @NonNull DataSnapshot snapshot) {

                String notificationId = snapshot.getKey();

                if (notificationId != null) {
                    removeNotification(notificationId);
                }
            }

            @Override
            public void onChildMoved(
                    @NonNull DataSnapshot snapshot,
                    String previousChildName) {

                addOrUpdateNotification(snapshot);
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                Toast.makeText(
                        NotificationsActivity.this,
                        "Unable to load notifications: "
                                + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        notificationsQuery.addChildEventListener(notificationListener);
    }

    private void addOrUpdateNotification(DataSnapshot snapshot) {

        NotificationModel notification =
                snapshot.getValue(NotificationModel.class);

        if (notification == null) {
            return;
        }

        String notificationId = snapshot.getKey();

        if (notificationId == null) {
            return;
        }

        // Use Firebase child key as the notification ID.
        notification.setNotificationId(notificationId);

        removeFromList(notificationId);

        allNotifications.add(notification);

        sortNotifications();
        updateNotificationList();
    }

    private void removeFromList(String notificationId) {

        for (int i = allNotifications.size() - 1; i >= 0; i--) {

            NotificationModel item = allNotifications.get(i);

            if (notificationId.equals(item.getNotificationId())) {
                allNotifications.remove(i);
            }
        }
    }

    private void removeNotification(String notificationId) {

        removeFromList(notificationId);
        updateNotificationList();
    }

    private void sortNotifications() {

        Collections.sort(
                allNotifications,
                new Comparator<NotificationModel>() {
                    @Override
                    public int compare(
                            NotificationModel first,
                            NotificationModel second) {

                        return Long.compare(
                                second.getTimestamp(),
                                first.getTimestamp()
                        );
                    }
                }
        );
    }

    // ALL / UNREAD FILTER
    private void updateNotificationList() {

        displayedNotifications.clear();

        for (NotificationModel notification : allNotifications) {

            if (!showingUnread || !notification.isRead()) {
                displayedNotifications.add(notification);
            }
        }

        notificationAdapter.notifyDataSetChanged();

        updateEmptyState();
    }

    private void updateEmptyState() {

        if (displayedNotifications.isEmpty()) {

            rvNotifications.setVisibility(View.GONE);
            layoutEmptyNotifications.setVisibility(View.VISIBLE);

            if (showingUnread) {

                tvEmptyTitle.setText("No unread notifications");

                tvEmptyMessage.setText(
                        "You're all caught up!"
                );

            } else {

                tvEmptyTitle.setText("You're all caught up!");

                tvEmptyMessage.setText(
                        "New notifications will appear here."
                );
            }

        } else {

            rvNotifications.setVisibility(View.VISIBLE);
            layoutEmptyNotifications.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        // Remove Firebase listener to prevent memory leaks.
        if (notificationsQuery != null && notificationListener != null) {

            notificationsQuery.removeEventListener(
                    notificationListener
            );
        }
    }
}