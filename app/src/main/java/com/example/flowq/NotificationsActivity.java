package com.example.flowq;

import android.graphics.Typeface;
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

    private TextView btnBack;
    private TextView tabAll;
    private TextView tabUnread;

    private TextView tvEmptyTitle;
    private TextView tvEmptyMessage;

    private RecyclerView rvNotifications;
    private View layoutEmptyNotifications;

    private DatabaseReference notificationsReference;
    private Query notificationsQuery;

    private ChildEventListener notificationListener;
    private NotificationAdapter notificationAdapter;

    private final ArrayList<NotificationModel> allNotifications =
            new ArrayList<>();

    private final ArrayList<NotificationModel> displayedNotifications =
            new ArrayList<>();

    private boolean showingUnread = false;
    private boolean listenerAttached = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_notifications);

        initializeViews();

        if (!initializeFirebase()) {
            finish();
            return;
        }

        setupRecyclerView();
        setupTabs();
        setupBackButton();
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

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {

            Toast.makeText(
                    this,
                    "Please login to view notifications.",
                    Toast.LENGTH_SHORT
            ).show();

            return false;
        }

        notificationsReference = FirebaseDatabase.getInstance()
                .getReference("Notifications")
                .child(user.getUid());

        notificationsQuery = notificationsReference
                .orderByChild("timestamp");

        return true;
    }

    private void setupRecyclerView() {

        rvNotifications.setLayoutManager(
                new LinearLayoutManager(this)
        );

        notificationAdapter = new NotificationAdapter(
                displayedNotifications,
                notificationsReference
        );

        rvNotifications.setAdapter(notificationAdapter);
    }

    private void setupBackButton() {

        btnBack.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        finish();
                    }
                }
        );
    }

    private void setupTabs() {

        tabAll.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        showingUnread = false;

                        updateTabAppearance();
                        updateNotificationList();
                    }
                }
        );

        tabUnread.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        showingUnread = true;

                        updateTabAppearance();
                        updateNotificationList();
                    }
                }
        );

        updateTabAppearance();
    }

    private void updateTabAppearance() {

        if (showingUnread) {

            tabUnread.setBackgroundResource(
                    R.drawable.bg_selected
            );

            tabUnread.setTextColor(
                    getResources().getColor(
                            android.R.color.white
                    )
            );

            tabUnread.setTypeface(
                    null,
                    Typeface.BOLD
            );

            tabAll.setBackground(null);

            tabAll.setTextColor(
                    android.graphics.Color.parseColor("#21165F")
            );

            tabAll.setTypeface(
                    null,
                    Typeface.NORMAL
            );

        } else {

            tabAll.setBackgroundResource(
                    R.drawable.bg_selected
            );

            tabAll.setTextColor(
                    getResources().getColor(
                            android.R.color.white
                    )
            );

            tabAll.setTypeface(
                    null,
                    Typeface.BOLD
            );

            tabUnread.setBackground(null);

            tabUnread.setTextColor(
                    android.graphics.Color.parseColor("#21165F")
            );

            tabUnread.setTypeface(
                    null,
                    Typeface.NORMAL
            );
        }
    }

    private void attachNotificationListener() {

        if (notificationsQuery == null || listenerAttached) {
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

                String id = snapshot.getKey();

                if (id != null) {
                    removeNotification(id);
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

        notificationsQuery.addChildEventListener(
                notificationListener
        );

        listenerAttached = true;
    }

    private void detachNotificationListener() {

        if (notificationsQuery != null
                && notificationListener != null
                && listenerAttached) {

            notificationsQuery.removeEventListener(
                    notificationListener
            );
        }

        notificationListener = null;
        listenerAttached = false;
    }

    private void addOrUpdateNotification(
            DataSnapshot snapshot) {

        NotificationModel notification =
                snapshot.getValue(NotificationModel.class);

        String notificationId = snapshot.getKey();

        if (notification == null || notificationId == null) {
            return;
        }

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

    private void updateNotificationList() {

        displayedNotifications.clear();

        for (NotificationModel notification : allNotifications) {

            if (!showingUnread || !notification.isRead()) {
                displayedNotifications.add(notification);
            }
        }

        if (notificationAdapter != null) {
            notificationAdapter.notifyDataSetChanged();
        }

        updateEmptyState();
    }

    private void updateEmptyState() {

        if (displayedNotifications.isEmpty()) {

            rvNotifications.setVisibility(View.GONE);
            layoutEmptyNotifications.setVisibility(View.VISIBLE);

            if (showingUnread) {

                tvEmptyTitle.setText(
                        "No unread notifications"
                );

                tvEmptyMessage.setText(
                        "You're all caught up!"
                );

            } else {

                tvEmptyTitle.setText(
                        "You're all caught up!"
                );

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
    protected void onStart() {
        super.onStart();
        attachNotificationListener();
    }

    @Override
    protected void onStop() {
        detachNotificationListener();
        super.onStop();
    }
}