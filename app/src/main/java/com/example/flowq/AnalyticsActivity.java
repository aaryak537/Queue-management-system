package com.example.flowq;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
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

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AnalyticsActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private DatabaseReference adminRef;
    private DatabaseReference tokensRef;
    private DatabaseReference queuesRef;

    private ValueEventListener adminListener;
    private ValueEventListener tokenListener;
    private ValueEventListener queueListener;

    private boolean authorized = false;
    private boolean listenersAttached = false;

    private DataSnapshot latestTokens;
    private DataSnapshot latestQueues;

    private final Map<String, Integer> queueCounterMap =
            new HashMap<String, Integer>();

    private TextView tvTotalTokens;
    private TextView tvTotalServed;
    private TextView tvWaitingTokens;
    private TextView tvCompletionRate;
    private TextView tvAverageWait;
    private TextView tvPeriodLabel;
    private TextView tvSmartInsight;
    private TextView tvLastUpdated;

    private TextView btnDaily;
    private TextView btnWeekly;
    private TextView btnMonthly;

    private TextView tvGeneralRate;
    private TextView tvVerificationRate;
    private TextView tvSupportRate;

    private ProgressBar progressGeneral;
    private ProgressBar progressVerification;
    private ProgressBar progressSupport;

    private View[] chartBars;

    private final int[] barIds = {
            R.id.barMonday,
            R.id.barTuesday,
            R.id.barWednesday,
            R.id.barThursday,
            R.id.barFriday,
            R.id.barSaturday,
            R.id.barSunday
    };

    private final String[] dayNames = {
            "Monday", "Tuesday", "Wednesday", "Thursday",
            "Friday", "Saturday", "Sunday"
    };

    private String selectedPeriod = "Daily";

    private long periodStart;
    private long periodEnd;
    private long weekStart;
    private long nextWeekStart;

    private int totalTokens;
    private int completedServices;
    private int waitingNow;
    private int cancelledTokens;
    private int completionRate;

    private long totalWaitMillis;
    private int validWaitCount;

    private final int[] counterTotal = new int[3];
    private final int[] counterCompleted = new int[3];
    private final int[] weeklyCreated = new int[7];
    private final int[] weeklyWaiting = new int[7];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analytics);

        auth = FirebaseAuth.getInstance();

        if (auth.getCurrentUser() == null) {
            goToLogin();
            return;
        }

        DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        String uid = auth.getCurrentUser().getUid();

        adminRef = root.child("Admin").child(uid);
        tokensRef = root.child("Tokens");
        queuesRef = root.child("Queues");

        initializeViews();
        setupPeriodButtons();
        setupRefreshButton();
        updatePeriodSelection();
        calculatePeriodDates();

        tvSmartInsight.setText("Checking administrator access...");
        tvLastUpdated.setText("Connecting to live Firebase data...");
    }

    private void initializeViews() {
        tvTotalTokens = findViewById(R.id.tvTotalTokens);
        tvTotalServed = findViewById(R.id.tvTotalServed);
        tvWaitingTokens = findViewById(R.id.tvWaitingTokens);
        tvCompletionRate = findViewById(R.id.tvCompletionRate);
        tvAverageWait = findViewById(R.id.tvAverageWait);
        tvPeriodLabel = findViewById(R.id.tvPeriodLabel);
        tvSmartInsight = findViewById(R.id.tvSmartInsight);
        tvLastUpdated = findViewById(R.id.tvLastUpdated);

        btnDaily = findViewById(R.id.btnDaily);
        btnWeekly = findViewById(R.id.btnWeekly);
        btnMonthly = findViewById(R.id.btnMonthly);

        tvGeneralRate = findViewById(R.id.tvGeneralRate);
        tvVerificationRate = findViewById(R.id.tvVerificationRate);
        tvSupportRate = findViewById(R.id.tvSupportRate);

        progressGeneral = findViewById(R.id.progressGeneral);
        progressVerification = findViewById(R.id.progressVerification);
        progressSupport = findViewById(R.id.progressSupport);

        chartBars = new View[barIds.length];
        for (int i = 0; i < barIds.length; i++) {
            chartBars[i] = findViewById(barIds[i]);
        }
    }

    private void setupPeriodButtons() {
        btnDaily.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                changePeriod("Daily");
            }
        });
        btnWeekly.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                changePeriod("Weekly");
            }
        });
        btnMonthly.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                changePeriod("Monthly");
            }
        });
    }

    private void setupRefreshButton() {
        findViewById(R.id.btnRefreshAnalytics).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        if (!authorized) {
                            Toast.makeText(AnalyticsActivity.this,
                                    "Analytics is not connected yet.",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                        calculateAndDisplay();
                        Toast.makeText(AnalyticsActivity.this,
                                "Analytics refreshed.",
                                Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void changePeriod(String period) {
        if (period.equals(selectedPeriod)) return;

        selectedPeriod = period;
        updatePeriodSelection();
        calculatePeriodDates();

        if (latestTokens != null && latestQueues != null && authorized) {
            calculateAndDisplay();
        }
    }

    private void updatePeriodSelection() {
        stylePeriodButton(btnDaily, "Daily".equals(selectedPeriod));
        stylePeriodButton(btnWeekly, "Weekly".equals(selectedPeriod));
        stylePeriodButton(btnMonthly, "Monthly".equals(selectedPeriod));

        tvPeriodLabel.setText(
                "Showing " + selectedPeriod.toLowerCase(Locale.ROOT)
                        + " performance");
    }

    private void stylePeriodButton(TextView button, boolean selected) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dpToPx(12));
        background.setColor(selected ? 0xFF6138D8 : 0x00FFFFFF);
        button.setBackground(background);
        button.setTextColor(selected ? 0xFFFFFFFF : 0xFF514A91);
        button.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    private void verifyAdmin() {
        if (adminListener != null) return;

        adminListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Boolean active = snapshot.child("active").getValue(Boolean.class);

                if (active == null || !active) {
                    authorized = false;
                    detachDataListeners();
                    Toast.makeText(AnalyticsActivity.this,
                            "Admin access is not active.", Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }

                authorized = true;
                attachDataListeners();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                authorized = false;
                Toast.makeText(AnalyticsActivity.this,
                        "Admin verification failed: " + error.getMessage(),
                        Toast.LENGTH_LONG).show();
                finish();
            }
        };

        adminRef.addValueEventListener(adminListener);
    }

    private void attachDataListeners() {
        if (!authorized || listenersAttached) return;

        listenersAttached = true;
        tvSmartInsight.setText("Loading live queue and token information...");

        queueListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                latestQueues = snapshot;
                buildQueueCounterMap();
                calculateAndDisplay();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showLoadError("Queues", error);
            }
        };

        tokenListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                latestTokens = snapshot;
                calculateAndDisplay();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                showLoadError("Tokens", error);
            }
        };

        queuesRef.addValueEventListener(queueListener);
        tokensRef.addValueEventListener(tokenListener);
    }

    private void detachDataListeners() {
        if (queueListener != null) {
            queuesRef.removeEventListener(queueListener);
            queueListener = null;
        }

        if (tokenListener != null) {
            tokensRef.removeEventListener(tokenListener);
            tokenListener = null;
        }

        listenersAttached = false;
    }

    private void showLoadError(String source, DatabaseError error) {
        tvLastUpdated.setText("Live data connection error");
        tvSmartInsight.setText("Unable to read " + source
                + ". Check Firebase Database Rules and connection.");
        Toast.makeText(this, source + " analytics error: "
                + error.getMessage(), Toast.LENGTH_LONG).show();
    }

    private void calculateAndDisplay() {
        if (!authorized || latestTokens == null || latestQueues == null) return;

        calculatePeriodDates();
        buildQueueCounterMap();
        calculateStatistics();

        displayStatistics();
        displayWeeklyChart();
        displayCounterPerformance();
        displaySmartInsight();

        SimpleDateFormat formatter = new SimpleDateFormat(
                "dd MMM yyyy, hh:mm:ss a", Locale.getDefault());
        tvLastUpdated.setText(
                "● LIVE  •  Updated " + formatter.format(new Date()));
    }

    private void calculatePeriodDates() {
        Calendar now = Calendar.getInstance();
        Calendar start = (Calendar) now.clone();

        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        if ("Weekly".equals(selectedPeriod)) {
            start.setFirstDayOfWeek(Calendar.MONDAY);
            start.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        } else if ("Monthly".equals(selectedPeriod)) {
            start.set(Calendar.DAY_OF_MONTH, 1);
        }

        Calendar end = (Calendar) start.clone();
        if ("Daily".equals(selectedPeriod)) {
            end.add(Calendar.DAY_OF_MONTH, 1);
        } else if ("Weekly".equals(selectedPeriod)) {
            end.add(Calendar.WEEK_OF_YEAR, 1);
        } else {
            end.add(Calendar.MONTH, 1);
        }

        periodStart = start.getTimeInMillis();
        periodEnd = end.getTimeInMillis();

        Calendar monday = (Calendar) now.clone();
        monday.setFirstDayOfWeek(Calendar.MONDAY);
        monday.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);
        monday.set(Calendar.HOUR_OF_DAY, 0);
        monday.set(Calendar.MINUTE, 0);
        monday.set(Calendar.SECOND, 0);
        monday.set(Calendar.MILLISECOND, 0);

        weekStart = monday.getTimeInMillis();
        Calendar nextMonday = (Calendar) monday.clone();
        nextMonday.add(Calendar.WEEK_OF_YEAR, 1);
        nextWeekStart = nextMonday.getTimeInMillis();
    }

    private void buildQueueCounterMap() {
        queueCounterMap.clear();
        if (latestQueues == null) return;

        for (DataSnapshot queue : latestQueues.getChildren()) {
            String queueId = queue.getKey();
            if (queueId == null) continue;

            int counter = getCounterNumber(queue);
            if (counter >= 1 && counter <= 3) {
                queueCounterMap.put(queueId, counter);
            }
        }
    }

    private int getCounterNumber(DataSnapshot queue) {
        Object number = queue.child("counterNumber").getValue();
        if (!(number instanceof Number)) {
            number = queue.child("counter").getValue();
        }

        if (number instanceof Number) {
            int value = ((Number) number).intValue();
            if (value >= 1 && value <= 3) return value;
        }

        String name = firstString(queue, "name", "queueName",
                "service", "serviceName");
        if (name == null) return 0;

        String normalized = name.toLowerCase(Locale.ROOT)
                .replace(" ", "").replace("_", "").replace("-", "");

        if (normalized.contains("general") || normalized.contains("counter1")
                || normalized.contains("counterone")) return 1;

        if (normalized.contains("document")
                || normalized.contains("verification")
                || normalized.contains("counter2")
                || normalized.contains("countertwo")) return 2;

        if (normalized.contains("support") || normalized.contains("counter3")
                || normalized.contains("counterthree")) return 3;

        return 0;
    }

    private void calculateStatistics() {
        resetStatistics();
        if (latestTokens == null) return;

        for (DataSnapshot token : latestTokens.getChildren()) {
            String status = token.child("status").getValue(String.class);
            if (status == null) continue;

            long createdAt = getTimestamp(token, "createdAt", "timestamp");
            long completedAt = getTimestamp(token, "completedAt", "servedAt");
            long servedAt = getTimestamp(token, "servedAt", "completedAt");

            boolean completed = isCompleted(status);
            boolean waiting = isWaiting(status);
            boolean cancelled = isCancelled(status);

            // Current waiting count is live and independent of the selected date range.
            if (waiting) waitingNow++;

            // Weekly chart: number of tokens created on each day of this week.
            if (createdAt >= weekStart && createdAt < nextWeekStart) {
                int dayIndex = getDayIndex(createdAt);
                if (dayIndex >= 0 && dayIndex < 7) {
                    weeklyCreated[dayIndex]++;
                    if (waiting) weeklyWaiting[dayIndex]++;
                }
            }

            boolean createdInPeriod =
                    createdAt >= periodStart && createdAt < periodEnd;

            if (createdInPeriod) {
                totalTokens++;
                if (cancelled) cancelledTokens++;

                int counter = getTokenCounter(token);
                if (counter >= 1 && counter <= 3) {
                    counterTotal[counter - 1]++;
                    if (completed) counterCompleted[counter - 1]++;
                }
            }

            boolean completedInPeriod = completed
                    && completedAt >= periodStart
                    && completedAt < periodEnd;

            if (completedInPeriod) {
                completedServices++;

                if (createdAt > 0 && servedAt > createdAt) {
                    totalWaitMillis += servedAt - createdAt;
                    validWaitCount++;
                }
            }
        }

        // Completion rate uses the selected period's created-token cohort.
        // It reflects the current status of those tokens.
        int completedFromPeriod = 0;
        for (DataSnapshot token : latestTokens.getChildren()) {
            long createdAt = getTimestamp(token, "createdAt", "timestamp");
            String status = token.child("status").getValue(String.class);

            if (createdAt >= periodStart && createdAt < periodEnd
                    && status != null && isCompleted(status)) {
                completedFromPeriod++;
            }
        }

        if (totalTokens > 0) {
            completionRate = Math.round(
                    completedFromPeriod * 100f / totalTokens);
        }
    }

    private void resetStatistics() {
        totalTokens = 0;
        completedServices = 0;
        waitingNow = 0;
        cancelledTokens = 0;
        completionRate = 0;
        totalWaitMillis = 0;
        validWaitCount = 0;

        for (int i = 0; i < 3; i++) {
            counterTotal[i] = 0;
            counterCompleted[i] = 0;
        }

        for (int i = 0; i < 7; i++) {
            weeklyCreated[i] = 0;
            weeklyWaiting[i] = 0;
        }
    }

    private int getTokenCounter(DataSnapshot token) {
        String queueId = token.child("queueId").getValue(String.class);
        if (queueId != null && queueCounterMap.containsKey(queueId)) {
            return queueCounterMap.get(queueId);
        }

        String serviceName = firstString(token, "serviceName", "queueName",
                "organizationName");
        if (serviceName == null) return 0;

        String value = serviceName.toLowerCase(Locale.ROOT);
        if (value.contains("general")) return 1;
        if (value.contains("document") || value.contains("verification")) return 2;
        if (value.contains("support")) return 3;
        return 0;
    }

    private String firstString(DataSnapshot snapshot, String... fields) {
        for (String field : fields) {
            String value = snapshot.child(field).getValue(String.class);
            if (value != null && !value.trim().isEmpty()) return value;
        }
        return null;
    }

    private long getTimestamp(DataSnapshot snapshot,
                              String primaryField,
                              String secondaryField) {
        Object value = snapshot.child(primaryField).getValue();
        if (!(value instanceof Number)) {
            value = snapshot.child(secondaryField).getValue();
        }
        if (!(value instanceof Number)) return 0L;

        long timestamp = ((Number) value).longValue();
        // Support Unix seconds as well as Java/Firebase milliseconds.
        if (timestamp > 0 && timestamp < 1000000000000L) {
            timestamp *= 1000L;
        }
        return timestamp;
    }

    private int getDayIndex(long timestamp) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(timestamp);
        return (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }

    private boolean isCompleted(String status) {
        return "Served".equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status);
    }

    private boolean isWaiting(String status) {
        return "Waiting".equalsIgnoreCase(status)
                || "Pending".equalsIgnoreCase(status)
                || "Next".equalsIgnoreCase(status);
    }

    private boolean isCancelled(String status) {
        return "Cancelled".equalsIgnoreCase(status);
    }

    private void displayStatistics() {
        tvTotalTokens.setText(String.valueOf(totalTokens));
        tvTotalServed.setText(String.valueOf(completedServices));
        tvWaitingTokens.setText(String.valueOf(waitingNow));
        tvCompletionRate.setText(completionRate + "%");

        if (validWaitCount > 0) {
            long averageMinutes =
                    (totalWaitMillis / validWaitCount) / 60000L;
            tvAverageWait.setText(averageMinutes + " min");
        } else {
            tvAverageWait.setText("—");
        }
    }

    private void displayWeeklyChart() {
        int maximum = 1;
        for (int count : weeklyCreated) maximum = Math.max(maximum, count);

        int maxHeightDp = 125;
        for (int i = 0; i < chartBars.length; i++) {
            final int index = i;
            final int created = weeklyCreated[i];
            final int waiting = weeklyWaiting[i];

            int height = created == 0 ? 5
                    : Math.max(12, (created * maxHeightDp) / maximum);

            ViewGroup.LayoutParams params = chartBars[i].getLayoutParams();
            params.height = dpToPx(height);
            chartBars[i].setLayoutParams(params);

            chartBars[i].setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View view) {
                    Toast.makeText(
                            AnalyticsActivity.this,
                            dayNames[index] + ": " + created
                                    + " tokens created, " + waiting
                                    + " still waiting",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });
        }
    }

    private void displayCounterPerformance() {
        int general = calculateRate(counterCompleted[0], counterTotal[0]);
        int verification = calculateRate(counterCompleted[1], counterTotal[1]);
        int support = calculateRate(counterCompleted[2], counterTotal[2]);

        progressGeneral.setProgress(general);
        progressVerification.setProgress(verification);
        progressSupport.setProgress(support);

        tvGeneralRate.setText(general + "% ("
                + counterCompleted[0] + "/" + counterTotal[0] + ")");
        tvVerificationRate.setText(verification + "% ("
                + counterCompleted[1] + "/" + counterTotal[1] + ")");
        tvSupportRate.setText(support + "% ("
                + counterCompleted[2] + "/" + counterTotal[2] + ")");
    }

    private int calculateRate(int completed, int total) {
        if (total <= 0) return 0;
        return Math.round(completed * 100f / total);
    }

    private void displaySmartInsight() {
        if (totalTokens == 0 && completedServices == 0 && waitingNow == 0) {
            tvSmartInsight.setText(
                    "No token activity was recorded for this period. "
                            + "Try another period or check your Firebase data.");
            return;
        }

        StringBuilder insight = new StringBuilder();
        insight.append("Served in this period: ")
                .append(completedServices).append(". ");
        insight.append("Currently waiting: ").append(waitingNow).append(". ");

        if (completionRate >= 80) {
            insight.append("Completion is strong at ")
                    .append(completionRate).append("%.");
        } else if (completionRate >= 50) {
            insight.append("Completion is moderate at ")
                    .append(completionRate).append("%.");
        } else if (totalTokens > 0) {
            insight.append("Completion is ")
                    .append(completionRate)
                    .append("%. Review queue allocation and service flow.");
        }

        if (cancelledTokens > 0) {
            insight.append(" Cancelled in this period: ")
                    .append(cancelledTokens).append(".");
        }
        if (waitingNow > 0) {
            insight.append(" Monitor waiting demand to reduce queue delays.");
        }
        if (validWaitCount == 0) {
            insight.append(" Average wait is unavailable until valid "
                    + "servedAt timestamps are recorded.");
        }

        tvSmartInsight.setText(insight.toString());
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (auth.getCurrentUser() == null) {
            goToLogin();
            return;
        }
        verifyAdmin();
    }

    @Override
    protected void onStop() {
        detachDataListeners();

        if (adminListener != null && adminRef != null) {
            adminRef.removeEventListener(adminListener);
            adminListener = null;
        }

        authorized = false;
        super.onStop();
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources().getDisplayMetrics().density);
    }
}