package com.example.flowq;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class FindQueueActivity extends AppCompatActivity {

    private ImageView btnBack;
    private TextView btnSearchQueue;
    private TextView btnUseLocation;
    private TextView btnSortQueues;

    private TextView chipAll;
    private TextView chipHospital;
    private TextView chipBank;
    private TextView chipOther;

    private EditText etSearchQueue;
    private LinearLayout containerQueueList;

    private TextView tvNoQueues;
    private TextView tvQueueResultsSubtitle;

    private DatabaseReference queuesRef;
    private ValueEventListener queuesListener;

    private final List<QueueItem> allQueues = new ArrayList<>();
    private final List<QueueItem> filteredQueues = new ArrayList<>();

    private String selectedCategory = "All";
    private boolean sortByWaitTime = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_find_queue);

        initializeViews();

        if (!initializeFirebase()) {
            finish();
            return;
        }

        setupListeners();
        selectCategory("All");
        loadQueues();
    }

    private void initializeViews() {

        btnBack = findViewById(R.id.btnBack);
        btnSearchQueue = findViewById(R.id.btnSearchQueue);
        btnUseLocation = findViewById(R.id.btnUseLocation);
        btnSortQueues = findViewById(R.id.btnSortQueues);

        chipAll = findViewById(R.id.chipAll);
        chipHospital = findViewById(R.id.chipHospital);
        chipBank = findViewById(R.id.chipBank);
        chipOther = findViewById(R.id.chipOther);

        etSearchQueue = findViewById(R.id.etSearchQueue);
        containerQueueList = findViewById(R.id.containerQueueList);

        tvNoQueues = findViewById(R.id.tvNoQueues);
        tvQueueResultsSubtitle =
                findViewById(R.id.tvQueueResultsSubtitle);
    }

    private boolean initializeFirebase() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {

            Toast.makeText(
                    this,
                    "Please login to explore queues.",
                    Toast.LENGTH_LONG
            ).show();

            return false;
        }

        queuesRef = FirebaseDatabase.getInstance()
                .getReference("Queues");

        return true;
    }

    private void setupListeners() {

        btnBack.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        finish();
                    }
                }
        );

        btnSearchQueue.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        filterQueues();
                    }
                }
        );

        etSearchQueue.addTextChangedListener(new TextWatcher() {

            @Override
            public void beforeTextChanged(
                    CharSequence s,
                    int start,
                    int count,
                    int after) {
            }

            @Override
            public void onTextChanged(
                    CharSequence s,
                    int start,
                    int before,
                    int count) {
                filterQueues();
            }

            @Override
            public void afterTextChanged(Editable editable) {
            }
        });

        chipAll.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        selectCategory("All");
                    }
                }
        );

        chipHospital.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        selectCategory("Hospital");
                    }
                }
        );

        chipBank.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        selectCategory("Bank");
                    }
                }
        );

        chipOther.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        selectCategory("Other");
                    }
                }
        );

        btnSortQueues.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        sortByWaitTime = !sortByWaitTime;

                        btnSortQueues.setText(
                                sortByWaitTime
                                        ? "⇅  Wait Time"
                                        : "⇅  Sort"
                        );

                        filterQueues();
                    }
                }
        );

        btnUseLocation.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        Intent intent = new Intent(
                                FindQueueActivity.this,
                                LocationActivity.class
                        );

                        startActivity(intent);
                    }
                }
        );
    }

    private void loadQueues() {

        tvQueueResultsSubtitle.setText(
                "Loading available queues..."
        );

        tvNoQueues.setVisibility(View.GONE);

        queuesListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                allQueues.clear();

                for (DataSnapshot queueSnapshot :
                        snapshot.getChildren()) {

                    QueueItem item = new QueueItem();

                    item.id = queueSnapshot.getKey();

                    item.name = getStringValue(
                            queueSnapshot,
                            "name",
                            "queueName",
                            "shopName",
                            "hospitalName",
                            "organizationName"
                    );

                    item.category = getStringValue(
                            queueSnapshot,
                            "category",
                            "type"
                    );

                    item.service = getStringValue(
                            queueSnapshot,
                            "service",
                            "serviceName"
                    );

                    item.location = getStringValue(
                            queueSnapshot,
                            "location",
                            "address"
                    );

                    item.status = getStringValue(
                            queueSnapshot,
                            "status"
                    );

                    item.waitTime = getIntValue(
                            queueSnapshot,
                            "estimatedWait",
                            "estimatedWaitMinutes",
                            "waitTime",
                            "estimatedWaitTime"
                    );

                    item.peopleWaiting = getIntValue(
                            queueSnapshot,
                            "peopleWaiting",
                            "waitingCount",
                            "currentWaiting"
                    );

                    item.open = isQueueOpen(
                            queueSnapshot,
                            item.status
                    );

                    if (item.name == null
                            || item.name.trim().isEmpty()) {
                        continue;
                    }

                    if (item.category == null) {
                        item.category = "Other";
                    }

                    if (item.service == null) {
                        item.service = "General Service";
                    }

                    if (item.location == null) {
                        item.location = "Location not provided";
                    }

                    allQueues.add(item);
                }

                filterQueues();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                tvQueueResultsSubtitle.setText(
                        "Unable to load queues"
                );

                tvNoQueues.setText(
                        "Unable to load queues. Please try again."
                );

                tvNoQueues.setVisibility(View.VISIBLE);

                Toast.makeText(
                        FindQueueActivity.this,
                        "Firebase error: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        queuesRef.addValueEventListener(queuesListener);
    }

    private String getStringValue(
            DataSnapshot snapshot,
            String... keys) {

        for (String key : keys) {

            Object value = snapshot.child(key).getValue();

            if (value instanceof String) {

                String result = ((String) value).trim();

                if (!result.isEmpty()) {
                    return result;
                }
            }
        }

        return null;
    }

    private int getIntValue(
            DataSnapshot snapshot,
            String... keys) {

        for (String key : keys) {

            Object value = snapshot.child(key).getValue();

            if (value instanceof Number) {
                return ((Number) value).intValue();
            }

            if (value instanceof String) {

                try {
                    return Integer.parseInt((String) value);
                } catch (NumberFormatException ignored) {
                    // Continue checking other field names.
                }
            }
        }

        return 0;
    }

    private boolean isQueueOpen(
            DataSnapshot snapshot,
            String status) {

        Object active = snapshot.child("isActive").getValue();

        if (active instanceof Boolean) {
            return (Boolean) active;
        }

        return status != null
                && (status.equalsIgnoreCase("open")
                || status.equalsIgnoreCase("active"));
    }

    private void selectCategory(String category) {

        selectedCategory = category;

        updateChip(chipAll, category.equals("All"));
        updateChip(chipHospital, category.equals("Hospital"));
        updateChip(chipBank, category.equals("Bank"));
        updateChip(chipOther, category.equals("Other"));

        filterQueues();
    }

    private void updateChip(
            TextView chip,
            boolean selected) {

        chip.setBackgroundResource(
                selected
                        ? R.drawable.bg_selected
                        : R.drawable.bg_chip
        );

        chip.setTextColor(
                selected
                        ? Color.WHITE
                        : Color.rgb(81, 65, 138)
        );
    }

    private void filterQueues() {

        String query = etSearchQueue.getText()
                .toString()
                .trim()
                .toLowerCase(Locale.getDefault());

        filteredQueues.clear();

        for (QueueItem item : allQueues) {

            boolean categoryMatches;

            if (selectedCategory.equals("All")) {
                categoryMatches = true;

            } else if (selectedCategory.equals("Other")) {

                categoryMatches =
                        !item.category.equalsIgnoreCase("Hospital")
                                && !item.category.equalsIgnoreCase("Bank");

            } else {

                categoryMatches =
                        item.category.equalsIgnoreCase(selectedCategory);
            }

            String searchable =
                    item.name + " "
                            + item.category + " "
                            + item.service + " "
                            + item.location;

            boolean searchMatches = searchable
                    .toLowerCase(Locale.getDefault())
                    .contains(query);

            if (categoryMatches && searchMatches) {
                filteredQueues.add(item);
            }
        }

        if (sortByWaitTime) {

            Collections.sort(
                    filteredQueues,
                    new Comparator<QueueItem>() {
                        @Override
                        public int compare(
                                QueueItem first,
                                QueueItem second) {

                            return Integer.compare(
                                    first.waitTime,
                                    second.waitTime
                            );
                        }
                    }
            );
        }

        displayQueues();
    }

    private void displayQueues() {

        containerQueueList.removeAllViews();

        if (filteredQueues.isEmpty()) {

            tvNoQueues.setVisibility(View.VISIBLE);

            if (allQueues.isEmpty()) {
                tvNoQueues.setText(
                        "No queues have been added yet."
                );
                tvQueueResultsSubtitle.setText(
                        "No queues available"
                );

            } else {
                tvNoQueues.setText(
                        "No matching queues found.\nTry another search or category."
                );
                tvQueueResultsSubtitle.setText(
                        "No matching queues"
                );
            }

            return;
        }

        tvNoQueues.setVisibility(View.GONE);

        tvQueueResultsSubtitle.setText(
                filteredQueues.size() + " queue(s) found"
        );

        for (QueueItem item : filteredQueues) {
            containerQueueList.addView(createQueueCard(item));
        }
    }

    private View createQueueCard(final QueueItem item) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));

        GradientDrawable cardBackground = new GradientDrawable();
        cardBackground.setColor(Color.WHITE);
        cardBackground.setCornerRadius(dp(19));
        cardBackground.setStroke(
                dp(1),
                Color.rgb(238, 234, 247)
        );

        card.setBackground(cardBackground);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(14);
        card.setLayoutParams(cardParams);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);

        TextView icon = new TextView(this);
        icon.setText(getCategoryIcon(item.category));
        icon.setTextSize(22);
        icon.setGravity(Gravity.CENTER);
        icon.setBackground(roundBackground("#F0ECFF", 14));

        header.addView(
                icon,
                new LinearLayout.LayoutParams(dp(45), dp(45))
        );

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams detailParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        detailParams.leftMargin = dp(12);
        details.setLayoutParams(detailParams);

        TextView name = new TextView(this);
        name.setText(item.name);
        name.setTextColor(Color.rgb(41, 35, 68));
        name.setTextSize(15);
        name.setTypeface(null, Typeface.BOLD);

        TextView service = new TextView(this);
        service.setText(item.service);
        service.setTextColor(Color.rgb(137, 131, 158));
        service.setTextSize(12);

        TextView location = new TextView(this);
        location.setText(item.location);
        location.setTextColor(Color.rgb(137, 131, 158));
        location.setTextSize(11);

        details.addView(name);
        details.addView(service);
        details.addView(location);

        header.addView(details);

        TextView status = new TextView(this);
        status.setText(item.open ? "Open" : "Closed");
        status.setTextSize(11);
        status.setTypeface(null, Typeface.BOLD);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(10), dp(6), dp(10), dp(6));

        status.setTextColor(
                item.open
                        ? Color.rgb(24, 134, 109)
                        : Color.rgb(190, 75, 75)
        );

        status.setBackground(
                roundBackground(
                        item.open ? "#E5F7F0" : "#FCEAEA",
                        20
                )
        );

        header.addView(status);
        card.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(238, 234, 247));

        LinearLayout.LayoutParams dividerParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(1)
                );

        dividerParams.topMargin = dp(15);
        dividerParams.bottomMargin = dp(13);

        divider.setLayoutParams(dividerParams);
        card.addView(divider);

        LinearLayout stats = new LinearLayout(this);
        stats.setOrientation(LinearLayout.HORIZONTAL);

        stats.addView(
                createStat(
                        "WAIT TIME",
                        item.waitTime > 0
                                ? "~" + item.waitTime + " min"
                                : "Not available"
                )
        );

        stats.addView(
                createStat(
                        "PEOPLE WAITING",
                        item.peopleWaiting + " people"
                )
        );

        card.addView(stats);

        TextView viewButton = new TextView(this);
        viewButton.setText(
                item.open ? "View Queue  →" : "Queue Closed"
        );

        viewButton.setTextColor(Color.WHITE);
        viewButton.setTextSize(13);
        viewButton.setTypeface(null, Typeface.BOLD);
        viewButton.setGravity(Gravity.CENTER);

        viewButton.setBackground(
                roundBackground(
                        item.open ? "#6653B5" : "#A9A4B8",
                        12
                )
        );

        LinearLayout.LayoutParams buttonParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(44)
                );

        buttonParams.topMargin = dp(15);
        viewButton.setLayoutParams(buttonParams);
        viewButton.setEnabled(item.open);

        viewButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openQueue(item);
                    }
                }
        );

        card.addView(viewButton);

        return card;
    }

    private LinearLayout createStat(
            String heading,
            String value) {

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        layout.setLayoutParams(params);

        TextView title = new TextView(this);
        title.setText(heading);
        title.setTextColor(Color.rgb(160, 154, 175));
        title.setTextSize(10);
        title.setTypeface(null, Typeface.BOLD);

        TextView data = new TextView(this);
        data.setText(value);
        data.setTextColor(Color.rgb(81, 65, 138));
        data.setTextSize(15);
        data.setTypeface(null, Typeface.BOLD);

        layout.addView(title);
        layout.addView(data);

        return layout;
    }

    private GradientDrawable roundBackground(
            String color,
            int radius) {

        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(Color.parseColor(color));
        drawable.setCornerRadius(dp(radius));

        return drawable;
    }

    private String getCategoryIcon(String category) {

        if (category.equalsIgnoreCase("Hospital")) {
            return "🏥";
        }

        if (category.equalsIgnoreCase("Bank")) {
            return "🏦";
        }

        return "✦";
    }

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    private void openQueue(QueueItem item) {

        if (item.id == null || item.id.trim().isEmpty()) {
            Toast.makeText(
                    this,
                    "Queue ID is missing.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                FindQueueActivity.this,
                QueueDetailsActivity.class
        );

        intent.putExtra("queueId", item.id);
        intent.putExtra("queueName", item.name);
        intent.putExtra("category", item.category);
        intent.putExtra("service", item.service);
        intent.putExtra("location", item.location);
        intent.putExtra("waitTime", item.waitTime);
        intent.putExtra("peopleWaiting", item.peopleWaiting);

        startActivity(intent);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (queuesRef != null && queuesListener != null) {
            queuesRef.removeEventListener(queuesListener);
        }
    }

    private static class QueueItem {

        String id;
        String name;
        String category;
        String service;
        String location;
        String status;

        int waitTime;
        int peopleWaiting;

        boolean open;
    }
}