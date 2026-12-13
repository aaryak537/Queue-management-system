package com.example.flowq;

import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import android.graphics.Color;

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

    private FirebaseAuth auth;
    private DatabaseReference historyRef;
    private ValueEventListener historyListener;

    private ArrayList<QueueHistory> historyList;
    private HistoryAdapter adapter;

    private String currentFilter = "All";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        initializeViews();
        setupRecyclerView();
        setupFilters();

        if (!setupFirebase()) {
            finish();
            return;
        }

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        loadHistory();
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

        historyList = new ArrayList<>();
    }

    private void setupRecyclerView() {

        recyclerHistory.setLayoutManager(
                new LinearLayoutManager(this)
        );

        adapter = new HistoryAdapter();
        recyclerHistory.setAdapter(adapter);
    }

    private boolean setupFirebase() {

        auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() == null) {

            Toast.makeText(
                    this,
                    "Please login again.",
                    Toast.LENGTH_SHORT
            ).show();

            return false;
        }

        String uid = auth.getCurrentUser().getUid();

        historyRef = FirebaseDatabase.getInstance()
                .getReference("UserTokens")
                .child(uid);

        return true;
    }

    private void loadHistory() {

        if (historyRef == null) {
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

                    QueueHistory history =
                            item.getValue(QueueHistory.class);

                    if (history != null) {

                        history.tokenId = item.getKey();
                        historyList.add(history);
                    }
                }

                // Latest records first
                Collections.sort(
                        historyList,
                        new Comparator<QueueHistory>() {
                            @Override
                            public int compare(
                                    QueueHistory a,
                                    QueueHistory b) {

                                return Long.compare(
                                        b.createdAt,
                                        a.createdAt
                                );
                            }
                        }
                );

                // Total queues joined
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
                        error.getMessage()
                );

                Toast.makeText(
                        HistoryActivity.this,
                        "History error: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        historyRef.addValueEventListener(historyListener);
    }

    private void setupFilters() {

        filterAll.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                currentFilter = "All";
                updateFilterUI();
                updateHistory();
            }
        });

        filterCompleted.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                currentFilter = "Completed";
                updateFilterUI();
                updateHistory();
            }
        });

        filterCancelled.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                currentFilter = "Cancelled";
                updateFilterUI();
                updateHistory();
            }
        });

        updateFilterUI();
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

        if (currentFilter.equals("All")) {

            filterAll.setBackgroundResource(R.drawable.bg_selected);
            filterAll.setTextColor(selectedColor);

        } else if (currentFilter.equals("Completed")) {

            filterCompleted.setBackgroundResource(R.drawable.bg_selected);
            filterCompleted.setTextColor(selectedColor);

        } else {

            filterCancelled.setBackgroundResource(R.drawable.bg_selected);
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

            if (currentFilter.equals("All")) {

                filteredList.add(item);

            } else if (currentFilter.equals("Completed")
                    && (status.equalsIgnoreCase("Served")
                    || status.equalsIgnoreCase("Completed"))) {

                filteredList.add(item);

            } else if (currentFilter.equals("Cancelled")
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

    public static class QueueHistory {

        public String tokenId;
        public String serviceId;
        public String tokenNumber;
        public String shopName;
        public String queueName;
        public String status;
        public long createdAt;

        public QueueHistory() {
            // Required Firebase constructor
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (historyRef != null && historyListener != null) {
            historyRef.removeEventListener(historyListener);
        }
    }
}