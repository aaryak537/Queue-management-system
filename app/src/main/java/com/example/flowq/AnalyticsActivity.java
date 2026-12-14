package com.example.flowq;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public class AnalyticsActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private DatabaseReference tokensRef;

    private TextView tvTotalTokens;
    private TextView tvTotalServed;
    private TextView tvWaitingTokens;
    private TextView tvCompletionRate;
    private TextView tvAverageWait;
    private TextView tvPeriodLabel;
    private TextView tvSmartInsight;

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

    private int totalTokens;
    private int servedTokens;
    private int waitingTokens;
    private int cancelledTokens;

    private int[] weeklyServedCounts = new int[7];

    private int generalTotal;
    private int generalServed;

    private int verificationTotal;
    private int verificationServed;

    private int supportTotal;
    private int supportServed;

    private long totalWaitMillis;
    private int validWaitCount;

    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analytics);

        auth = FirebaseAuth.getInstance();
        tokensRef = FirebaseDatabase.getInstance()
                .getReference("Tokens");

        initializeViews();
        setupPeriodButtons();
        setupRefresh();

        updatePeriodSelection();
        loadAnalytics();
    }

    private void initializeViews() {

        tvTotalTokens = findViewById(R.id.tvTotalTokens);
        tvTotalServed = findViewById(R.id.tvTotalServed);
        tvWaitingTokens = findViewById(R.id.tvWaitingTokens);
        tvCompletionRate = findViewById(R.id.tvCompletionRate);

        tvAverageWait = findViewById(R.id.tvAverageWait);
        tvPeriodLabel = findViewById(R.id.tvPeriodLabel);
        tvSmartInsight = findViewById(R.id.tvSmartInsight);

        btnDaily = findViewById(R.id.btnDaily);
        btnWeekly = findViewById(R.id.btnWeekly);
        btnMonthly = findViewById(R.id.btnMonthly);

        tvGeneralRate = findViewById(R.id.tvGeneralRate);
        tvVerificationRate = findViewById(R.id.tvVerificationRate);
        tvSupportRate = findViewById(R.id.tvSupportRate);

        progressGeneral = findViewById(R.id.progressGeneral);
        progressVerification = findViewById(R.id.progressVerification);
        progressSupport = findViewById(R.id.progressSupport);

        chartBars = new View[7];

        for (int i = 0; i < 7; i++) {
            chartBars[i] = findViewById(barIds[i]);
        }
    }
    private void setupPeriodButtons() {

        btnDaily.setOnClickListener(v -> changePeriod("Daily"));
        btnWeekly.setOnClickListener(v -> changePeriod("Weekly"));
        btnMonthly.setOnClickListener(v -> changePeriod("Monthly"));
    }

    private void changePeriod(String period) {

        if (period.equals(selectedPeriod) || isLoading) {
            return;
        }

        selectedPeriod = period;
        updatePeriodSelection();
        loadAnalytics();
    }

    private void updatePeriodSelection() {

        stylePeriodButton(btnDaily, "Daily".equals(selectedPeriod));
        stylePeriodButton(btnWeekly, "Weekly".equals(selectedPeriod));
        stylePeriodButton(btnMonthly, "Monthly".equals(selectedPeriod));

        tvPeriodLabel.setText(
                "Showing " + selectedPeriod.toLowerCase()
                        + " performance"
        );
    }

    private void stylePeriodButton(TextView button, boolean selected) {

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dpToPx(12));

        if (selected) {
            background.setColor(0xFF6138D8);
            button.setTextColor(0xFFFFFFFF);
        } else {
            background.setColor(0x00FFFFFF);
            button.setTextColor(0xFF514A91);
        }

        button.setBackground(background);
        button.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
    }

    // --------------------------------
    // REFRESH
    // --------------------------------

    private void setupRefresh() {

        findViewById(R.id.btnRefreshAnalytics)
                .setOnClickListener(v -> loadAnalytics());
    }

    // --------------------------------
    // LOAD FIREBASE DATA
    // --------------------------------

    private void loadAnalytics() {

        if (auth.getCurrentUser() == null) {
            goToLogin();
            return;
        }

        if (isLoading) {
            return;
        }

        isLoading = true;
        resetStatistics();

        tvSmartInsight.setText("Analyzing queue activity...");
        tvAverageWait.setText("Calculating...");

        tokensRef.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(
                            @NonNull DataSnapshot snapshot) {

                        Calendar now = Calendar.getInstance();
                        Calendar periodStart = getPeriodStart(now);
                        Calendar periodEnd = getNextPeriodStart(now);
                        Calendar weekStart = getWeekStart(now);

                        for (DataSnapshot firstLevel :
                                snapshot.getChildren()) {

                            if (firstLevel.hasChild("status")) {

                                processToken(
                                        firstLevel,
                                        firstLevel.getKey(),
                                        periodStart,
                                        periodEnd,
                                        weekStart
                                );

                            } else {

                                for (DataSnapshot token :
                                        firstLevel.getChildren()) {

                                    if (token.hasChild("status")) {
                                        processToken(
                                                token,
                                                firstLevel.getKey(),
                                                periodStart,
                                                periodEnd,
                                                weekStart
                                        );
                                    }
                                }
                            }
                        }

                        displayStatistics();
                        displayWeeklyChart();
                        displayServiceEfficiency();
                        displaySmartInsight();

                        isLoading = false;
                    }

                    @Override
                    public void onCancelled(
                            @NonNull DatabaseError error) {

                        isLoading = false;

                        tvSmartInsight.setText(
                                "Unable to load analytics. Please refresh."
                        );

                        tvAverageWait.setText("—");

                        Toast.makeText(
                                AnalyticsActivity.this,
                                "Analytics error: " + error.getMessage(),
                                Toast.LENGTH_LONG
                        ).show();
                    }
                });
    }

    private void resetStatistics() {

        totalTokens = 0;
        servedTokens = 0;
        waitingTokens = 0;
        cancelledTokens = 0;

        weeklyServedCounts = new int[7];

        generalTotal = 0;
        generalServed = 0;

        verificationTotal = 0;
        verificationServed = 0;

        supportTotal = 0;
        supportServed = 0;

        totalWaitMillis = 0;
        validWaitCount = 0;
    }

    // --------------------------------
    // PROCESS TOKEN
    // --------------------------------

    private void processToken(
            DataSnapshot token,
            String parentServiceId,
            Calendar periodStart,
            Calendar periodEnd,
            Calendar weekStart) {

        String status = token.child("status")
                .getValue(String.class);

        if (status == null) {
            return;
        }

        long createdAt = getTimestamp(token, "createdAt", "timestamp");

        if (createdAt <= 0) {
            return;
        }

        Calendar tokenDate = Calendar.getInstance();
        tokenDate.setTimeInMillis(createdAt);

        boolean inSelectedPeriod =
                !tokenDate.before(periodStart)
                        && tokenDate.before(periodEnd);

        boolean isCompleted = isServed(status);

        // Weekly chart always represents the current week.
        if (isCompleted && !tokenDate.before(weekStart)) {

            int day = tokenDate.get(Calendar.DAY_OF_WEEK);
            int index = (day + 5) % 7;

            weeklyServedCounts[index]++;
        }

        if (!inSelectedPeriod) {
            return;
        }

        totalTokens++;

        if (isCompleted) {
            servedTokens++;

            long completedAt = getTimestamp(
                    token,
                    "completedAt",
                    "servedAt"
            );

            if (completedAt > createdAt) {
                totalWaitMillis += completedAt - createdAt;
                validWaitCount++;
            }

        } else if (isCancelled(status)) {
            cancelledTokens++;

        } else if (isWaiting(status)) {
            waitingTokens++;
        }

        String serviceName = getServiceName(token, parentServiceId);
        updateServiceStatistics(serviceName, isCompleted);
    }

    private String getServiceName(
            DataSnapshot token,
            String parentServiceId) {

        String[] fields = {
                "serviceName",
                "service",
                "category",
                "queueName"
        };

        for (String field : fields) {

            String value = token.child(field)
                    .getValue(String.class);

            if (value != null && !value.trim().isEmpty()) {
                return value;
            }
        }

        return parentServiceId == null ? "" : parentServiceId;
    }

    private void updateServiceStatistics(
            String serviceName,
            boolean completed) {

        String service = serviceName.toLowerCase(Locale.ROOT);

        if (service.contains("general")) {

            generalTotal++;

            if (completed) {
                generalServed++;
            }

        } else if (service.contains("document")
                || service.contains("verification")) {

            verificationTotal++;

            if (completed) {
                verificationServed++;
            }

        } else if (service.contains("support")) {

            supportTotal++;

            if (completed) {
                supportServed++;
            }
        }
    }

    // --------------------------------
    // TIMESTAMP HELPERS
    // --------------------------------

    private long getTimestamp(
            DataSnapshot snapshot,
            String primaryField,
            String secondaryField) {

        Object value = snapshot.child(primaryField).getValue();

        if (!(value instanceof Number)) {
            value = snapshot.child(secondaryField).getValue();
        }

        if (!(value instanceof Number)) {
            return 0;
        }

        long timestamp = ((Number) value).longValue();

        // Convert seconds to milliseconds if needed.
        if (timestamp > 0 && timestamp < 1000000000000L) {
            timestamp *= 1000L;
        }

        return timestamp;
    }

    // --------------------------------
    // STATUS HELPERS
    // --------------------------------

    private boolean isServed(String status) {
        return "Served".equalsIgnoreCase(status)
                || "Completed".equalsIgnoreCase(status);
    }

    private boolean isCancelled(String status) {
        return "Cancelled".equalsIgnoreCase(status);
    }

    private boolean isWaiting(String status) {
        return "Waiting".equalsIgnoreCase(status)
                || "Pending".equalsIgnoreCase(status);
    }

    // --------------------------------
    // PERIOD DATE HELPERS
    // --------------------------------

    private Calendar getPeriodStart(Calendar now) {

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

        return start;
    }

    private Calendar getNextPeriodStart(Calendar now) {

        Calendar next = getPeriodStart(now);

        if ("Daily".equals(selectedPeriod)) {
            next.add(Calendar.DAY_OF_MONTH, 1);
        } else if ("Weekly".equals(selectedPeriod)) {
            next.add(Calendar.WEEK_OF_YEAR, 1);
        } else {
            next.add(Calendar.MONTH, 1);
        }

        return next;
    }

    private Calendar getWeekStart(Calendar now) {

        Calendar start = (Calendar) now.clone();
        start.setFirstDayOfWeek(Calendar.MONDAY);
        start.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY);

        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        return start;
    }

    // --------------------------------
    // DISPLAY SUMMARY
    // --------------------------------

    private void displayStatistics() {

        tvTotalTokens.setText(String.valueOf(totalTokens));
        tvTotalServed.setText(String.valueOf(servedTokens));
        tvWaitingTokens.setText(String.valueOf(waitingTokens));

        int completionRate = 0;

        if (totalTokens > 0) {
            completionRate = Math.round(
                    servedTokens * 100f / totalTokens
            );
        }

        tvCompletionRate.setText(completionRate + "%");

        if (validWaitCount > 0) {

            long averageMinutes =
                    (totalWaitMillis / validWaitCount) / 60000L;

            tvAverageWait.setText(averageMinutes + " min");

        } else {
            tvAverageWait.setText("—");
        }
    }

    // --------------------------------
    // WEEKLY CHART
    // --------------------------------

    private void displayWeeklyChart() {

        int maximum = 1;

        for (int count : weeklyServedCounts) {
            maximum = Math.max(maximum, count);
        }

        int maxHeight = 125;

        for (int i = 0; i < chartBars.length; i++) {

            final int index = i;
            final int count = weeklyServedCounts[i];

            int height;

            if (count == 0) {
                height = 5;
            } else {
                height = Math.max(
                        12,
                        (count * maxHeight) / maximum
                );
            }

            android.view.ViewGroup.LayoutParams params =
                    chartBars[i].getLayoutParams();

            params.height = dpToPx(height);
            chartBars[i].setLayoutParams(params);

            chartBars[i].setOnClickListener(v ->
                    Toast.makeText(
                            AnalyticsActivity.this,
                            dayNames[index] + ": " + count + " served",
                            Toast.LENGTH_SHORT
                    ).show()
            );
        }
    }

    // --------------------------------
    // SERVICE EFFICIENCY
    // --------------------------------

    private void displayServiceEfficiency() {

        int generalRate = calculateRate(
                generalServed, generalTotal
        );

        int verificationRate = calculateRate(
                verificationServed, verificationTotal
        );

        int supportRate = calculateRate(
                supportServed, supportTotal
        );

        progressGeneral.setProgress(generalRate);
        progressVerification.setProgress(verificationRate);
        progressSupport.setProgress(supportRate);

        tvGeneralRate.setText(
                generalRate + "% (" + generalServed
                        + "/" + generalTotal + ")"
        );

        tvVerificationRate.setText(
                verificationRate + "% (" + verificationServed
                        + "/" + verificationTotal + ")"
        );

        tvSupportRate.setText(
                supportRate + "% (" + supportServed
                        + "/" + supportTotal + ")"
        );
    }

    private int calculateRate(int completed, int total) {

        if (total == 0) {
            return 0;
        }

        return Math.round(completed * 100f / total);
    }

    // --------------------------------
    // SMART INSIGHTS
    // --------------------------------

    private void displaySmartInsight() {

        if (totalTokens == 0) {

            tvSmartInsight.setText(
                    "No token activity was recorded in this period. "
                            + "Try another time range or check again later."
            );

            return;
        }

        int completionRate = calculateRate(
                servedTokens, totalTokens
        );

        String insight;

        if (waitingTokens > servedTokens && waitingTokens > 0) {

            insight = "Waiting demand is higher than completed service "
                    + "for this period. Consider reviewing counter capacity.";

        } else if (completionRate >= 80) {

            insight = "Good performance! " + completionRate
                    + "% of recorded tokens were completed in this period.";

        } else if (completionRate >= 50) {

            insight = "Moderate completion performance at "
                    + completionRate
                    + "%. Review service allocation during busy periods.";

        } else {

            insight = "Completion is currently "
                    + completionRate
                    + "%. Review pending and cancelled tokens "
                    + "to identify possible bottlenecks.";
        }

        if (validWaitCount == 0) {
            insight += " Average wait is unavailable because "
                    + "completion timestamps are not recorded.";
        }

        tvSmartInsight.setText(insight);
    }

    // --------------------------------
    // LOGIN REDIRECT
    // --------------------------------

    private void goToLogin() {

        Intent intent = new Intent(
                AnalyticsActivity.this,
                LoginActivity.class
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }

    private int dpToPx(int dp) {
        return (int) (dp * getResources()
                .getDisplayMetrics().density);
    }
}