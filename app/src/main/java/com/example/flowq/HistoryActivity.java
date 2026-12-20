package com.example.flowq;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class HistoryActivity extends AppCompatActivity {

    private RecyclerView recyclerHistory;
    private ProgressBar progressHistory;
    private LinearLayout layoutEmpty;

    private TextView txtTotalQueues;
    private TextView filterAll;
    private TextView filterCompleted;
    private TextView filterCancelled;
    private TextView txtEmptyTitle;
    private TextView txtEmptySubtitle;

    private ImageView btnBack;

    private DatabaseReference historyRef;
    private ValueEventListener historyListener;

    private final ArrayList<QueueHistory> historyList =
            new ArrayList<>();

    private HistoryAdapter adapter;

    private String currentFilter = "All";
    private boolean listenerAttached = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        initializeViews();
        setupRecyclerView();
        setupFilters();
        setupBackButton();
        setupFirebase();
    }

    private void initializeViews() {
        recyclerHistory = findViewById(R.id.recyclerHistory);
        progressHistory = findViewById(R.id.progressHistory);
        layoutEmpty = findViewById(R.id.Empty);

        txtTotalQueues = findViewById(R.id.txtTotalQueues);

        filterAll = findViewById(R.id.filterAll);
        filterCompleted = findViewById(R.id.filterCompleted);
        filterCancelled = findViewById(R.id.filterCancelled);

        txtEmptyTitle = findViewById(R.id.txtEmptyTitle);
        txtEmptySubtitle = findViewById(R.id.txtEmptySubtitle);

        btnBack = findViewById(R.id.btnBack);
    }

    private void setupRecyclerView() {
        recyclerHistory.setLayoutManager(
                new LinearLayoutManager(this)
        );

        adapter = new HistoryAdapter();
        recyclerHistory.setAdapter(adapter);
    }

    private void setupFirebase() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please login again.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        historyRef = FirebaseDatabase.getInstance()
                .getReference("UserTokens")
                .child(uid);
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

    private void setupFilters() {
        filterAll.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        changeFilter("All");
                    }
                }
        );

        filterCompleted.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        changeFilter("Completed");
                    }
                }
        );

        filterCancelled.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        changeFilter("Cancelled");
                    }
                }
        );

        updateFilterUI();
    }

    private void changeFilter(String filter) {
        currentFilter = filter;
        updateFilterUI();
        updateHistory();
    }

    private void attachHistoryListener() {
        if (historyRef == null || listenerAttached) {
            return;
        }

        progressHistory.setVisibility(View.VISIBLE);
        recyclerHistory.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.GONE);

        historyListener = new ValueEventListener() {
            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                historyList.clear();

                for (DataSnapshot item : snapshot.getChildren()) {

                    QueueHistory history = new QueueHistory();

                    history.tokenId = item.getKey();
                    history.userId = getString(item, "userId");

                    history.queueId = getString(item, "queueId");
                    history.serviceId = getString(item, "serviceId");

                    history.tokenNumber =
                            getString(item, "tokenNumber");

                    history.queueName =
                            getFirstString(item,
                                    "queueName",
                                    "serviceName");

                    history.serviceName =
                            getString(item, "serviceName");

                    history.shopName =
                            getFirstString(item,
                                    "shopName",
                                    "organizationName");

                    history.organizationName =
                            getString(item, "organizationName");

                    history.status = getString(item, "status");

                    history.createdAt =
                            getLong(item, "createdAt");

                    history.timestamp =
                            getLong(item, "timestamp");

                    if (history.createdAt <= 0) {
                        history.createdAt = history.timestamp;
                    }

                    if (history.status == null) {
                        history.status = "Unknown";
                    }

                    historyList.add(history);
                }

                Collections.sort(
                        historyList,
                        new Comparator<QueueHistory>() {
                            @Override
                            public int compare(
                                    QueueHistory first,
                                    QueueHistory second) {

                                return Long.compare(
                                        second.createdAt,
                                        first.createdAt
                                );
                            }
                        }
                );

                txtTotalQueues.setText(
                        String.valueOf(historyList.size())
                );

                progressHistory.setVisibility(View.GONE);

                updateHistory();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                progressHistory.setVisibility(View.GONE);
                recyclerHistory.setVisibility(View.GONE);
                layoutEmpty.setVisibility(View.VISIBLE);

                txtEmptyTitle.setText("Unable to load history");
                txtEmptySubtitle.setText(
                        "Please check your connection and try again."
                );

                Toast.makeText(
                        HistoryActivity.this,
                        "History error: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        historyRef.addValueEventListener(historyListener);
        listenerAttached = true;
    }

    private String getString(
            DataSnapshot snapshot,
            String key) {

        Object value = snapshot.child(key).getValue();

        if (value == null) {
            return "";
        }

        return String.valueOf(value);
    }

    private String getFirstString(
            DataSnapshot snapshot,
            String firstKey,
            String secondKey) {

        String first = getString(snapshot, firstKey);

        if (!first.trim().isEmpty()) {
            return first;
        }

        return getString(snapshot, secondKey);
    }

    private long getLong(
            DataSnapshot snapshot,
            String key) {

        Object value = snapshot.child(key).getValue();

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException ignored) {
                return 0;
            }
        }

        return 0;
    }

    private void detachHistoryListener() {
        if (historyRef != null
                && historyListener != null
                && listenerAttached) {

            historyRef.removeEventListener(historyListener);
        }

        historyListener = null;
        listenerAttached = false;
    }

    private void updateFilterUI() {
        filterAll.setBackgroundResource(R.drawable.bg_filter);
        filterCompleted.setBackgroundResource(R.drawable.bg_filter);
        filterCancelled.setBackgroundResource(R.drawable.bg_filter);

        int normalColor = Color.parseColor("#183B56");
        int selectedColor = Color.WHITE;

        filterAll.setTextColor(normalColor);
        filterCompleted.setTextColor(normalColor);
        filterCancelled.setTextColor(normalColor);

        if ("All".equals(currentFilter)) {
            filterAll.setBackgroundResource(R.drawable.bg_selected);
            filterAll.setTextColor(selectedColor);

        } else if ("Completed".equals(currentFilter)) {
            filterCompleted.setBackgroundResource(
                    R.drawable.bg_selected
            );
            filterCompleted.setTextColor(selectedColor);

        } else {
            filterCancelled.setBackgroundResource(
                    R.drawable.bg_selected
            );
            filterCancelled.setTextColor(selectedColor);
        }
    }

    private void updateHistory() {
        ArrayList<QueueHistory> filteredList =
                new ArrayList<>();

        for (QueueHistory item : historyList) {
            String status = item.status == null
                    ? ""
                    : item.status.trim();

            if ("All".equals(currentFilter)) {
                filteredList.add(item);

            } else if ("Completed".equals(currentFilter)
                    && isCompleted(status)) {
                filteredList.add(item);

            } else if ("Cancelled".equals(currentFilter)
                    && status.equalsIgnoreCase("Cancelled")) {
                filteredList.add(item);
            }
        }

        adapter.setData(filteredList);

        if (filteredList.isEmpty()) {
            recyclerHistory.setVisibility(View.GONE);
            layoutEmpty.setVisibility(View.VISIBLE);

            if (historyList.isEmpty()) {
                txtEmptyTitle.setText("No queue history yet");
                txtEmptySubtitle.setText(
                        "Your joined queues will appear here."
                );
            } else {
                txtEmptyTitle.setText("No matching queues");
                txtEmptySubtitle.setText(
                        "Try selecting another filter."
                );
            }

        } else {
            layoutEmpty.setVisibility(View.GONE);
            recyclerHistory.setVisibility(View.VISIBLE);
        }
    }

    private boolean isCompleted(String status) {
        return "Served".equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status);
    }

    public static class QueueHistory {

        public String tokenId;
        public String userId;
        public String serviceId;
        public String queueId;
        public String tokenNumber;

        public String shopName;
        public String organizationName;
        public String queueName;
        public String serviceName;

        public String status;

        public long createdAt;
        public long timestamp;

        public QueueHistory() {
            // Required empty constructor.
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        attachHistoryListener();
    }

    @Override
    protected void onStop() {
        detachHistoryListener();
        super.onStop();
    }
}