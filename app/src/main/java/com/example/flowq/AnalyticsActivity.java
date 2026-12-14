package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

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
import java.util.Locale;
import java.util.TimeZone;

public class AnalyticsActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private DatabaseReference tokensRef;

    private TextView tvTotalServed;
    private TextView tvAverageWait;
    private TextView tvCompletionRate;
    private TextView tvSmartInsight;

    private TextView btnDaily;
    private TextView btnWeekly;
    private TextView btnMonthly;

    private ProgressBar progressGeneral;
    private ProgressBar progressVerification;
    private ProgressBar progressSupport;

    private View[] chartBars;

    private String selectedPeriod = "Daily";

    private int totalTokens = 0;
    private int servedTokens = 0;
    private int cancelledTokens = 0;
    private int waitingTokens = 0;

    private int[] weeklyCounts = new int[7];

    private final int[] barIds = {
            R.id.barMonday,
            R.id.barTuesday,
            R.id.barWednesday,
            R.id.barThursday,
            R.id.barFriday,
            R.id.barSaturday,
            R.id.barSunday
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analytics);

        auth = FirebaseAuth.getInstance();

        tokensRef = FirebaseDatabase.getInstance()
                .getReference("Tokens");

        initializeViews();
        setupNavigation();
        setupPeriodButtons();

        loadAnalytics();
    }

    // --------------------------------
    // INITIALIZE VIEWS
    // --------------------------------

    private void initializeViews() {

        tvTotalServed = findViewById(R.id.tvTotalServed);
        tvAverageWait = findViewById(R.id.tvAverageWait);
        tvCompletionRate = findViewById(R.id.tvCompletionRate);
        tvSmartInsight = findViewById(R.id.tvSmartInsight);

        btnDaily = findViewById(R.id.btnDaily);
        btnWeekly = findViewById(R.id.btnWeekly);
        btnMonthly = findViewById(R.id.btnMonthly);

        progressGeneral = findViewById(R.id.progressGeneral);
        progressVerification = findViewById(R.id.progressVerification);
        progressSupport = findViewById(R.id.progressSupport);

        chartBars = new View[7];

        for (int i = 0; i < 7; i++) {
            chartBars[i] = findViewById(barIds[i]);
        }
    }

    // --------------------------------
    // NAVIGATION
    // --------------------------------

    private void setupNavigation() {

        TextView backButton =
                findViewById(R.id.btnBackDashboard);

        backButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                Intent intent = new Intent(
                        AnalyticsActivity.this,
                        AdminDashboardActivity.class
                );

                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(intent);
                finish();
            }
        });

        findViewById(R.id.btnRefreshAnalytics)
                .setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        loadAnalytics();
                    }
                });
    }

    // --------------------------------
    // PERIOD SELECTOR
    // --------------------------------

    private void setupPeriodButtons() {

        btnDaily.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedPeriod = "Daily";
                updatePeriodSelection();
                loadAnalytics();
            }
        });

        btnWeekly.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedPeriod = "Weekly";
                updatePeriodSelection();
                loadAnalytics();
            }
        });

        btnMonthly.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                selectedPeriod = "Monthly";
                updatePeriodSelection();
                loadAnalytics();
            }
        });
    }

    private void updatePeriodSelection() {

        resetPeriodButton(btnDaily);
        resetPeriodButton(btnWeekly);
        resetPeriodButton(btnMonthly);

        if ("Daily".equals(selectedPeriod)) {
            selectPeriodButton(btnDaily);
        } else if ("Weekly".equals(selectedPeriod)) {
            selectPeriodButton(btnWeekly);
        } else {
            selectPeriodButton(btnMonthly);
        }
    }

    private void resetPeriodButton(TextView button) {
        button.setBackgroundResource(android.R.color.transparent);
        button.setTextColor(
                getResources().getColor(R.color.flowq_navy)
        );
    }

    private void selectPeriodButton(TextView button) {
        button.setBackgroundResource(R.drawable.bg_primary_button);
        button.setTextColor(
                getResources().getColor(android.R.color.white)
        );
    }

    // --------------------------------
    // LOAD ANALYTICS
    // --------------------------------

    private void loadAnalytics() {

        if (auth.getCurrentUser() == null) {
            goToLogin();
            return;
        }

        resetStatistics();

        tokensRef.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(
                            @NonNull DataSnapshot snapshot) {

                        Calendar now = Calendar.getInstance();

                        Calendar start = getPeriodStart(now);

                        Calendar nextStart = getNextPeriodStart(now);

                        for (DataSnapshot firstLevel :
                                snapshot.getChildren()) {

                            if (firstLevel.hasChild("status")) {

                                processToken(
                                        firstLevel,
                                        firstLevel.getKey(),
                                        start,
                                        nextStart,
                                        now
                                );

                            } else {

                                for (DataSnapshot token :
                                        firstLevel.getChildren()) {

                                    if (token.hasChild("status")) {

                                        processToken(
                                                token,
                                                firstLevel.getKey(),
                                                start,
                                                nextStart,
                                                now
                                        );
                                    }
                                }
                            }
                        }

                        displayStatistics();
                        displayWeeklyChart();
                        displayServiceEfficiency();
                        displaySmartInsight();
                    }

                    @Override
                    public void onCancelled(
                            @NonNull DatabaseError error) {

                        tvTotalServed.setText("—");
                        tvAverageWait.setText("—");
                        tvCompletionRate.setText("—");

                        tvSmartInsight.setText(
                                "Unable to load analytics. Please refresh."
                        );
                    }
                });
    }

    // --------------------------------
    // RESET DATA
    // --------------------------------

    private void resetStatistics() {

        totalTokens = 0;
        servedTokens = 0;
        cancelledTokens = 0;
        waitingTokens = 0;

        weeklyCounts = new int[7];
    }

    // --------------------------------
    // PROCESS EACH TOKEN
    // --------------------------------

    private void processToken(
            DataSnapshot token,
            String serviceId,
            Calendar periodStart,
            Calendar nextPeriodStart,
            Calendar now) {

        String status = token.child("status")
                .getValue(String.class);

        if (status == null) return;

        Long timestamp = token.child("createdAt")
                .getValue(Long.class);

        if (timestamp == null) {
            timestamp = token.child("timestamp")
                    .getValue(Long.class);
        }

        if (timestamp == null) return;

        // Support both seconds and milliseconds.
        long time = timestamp;

        if (time < 1000000000000L) {
            time = time * 1000L;
        }

        Calendar tokenDate = Calendar.getInstance();
        tokenDate.setTimeInMillis(time);

        if (tokenDate.before(periodStart)
                || !tokenDate.before(nextPeriodStart)) {
            return;
        }

        totalTokens++;

        if (isServed(status)) {
            servedTokens++;
        } else if (isCancelled(status)) {
            cancelledTokens++;
        } else if (isWaiting(status)) {
            waitingTokens++;
        }

        // Weekly chart always shows the current week.
        Calendar weekStart = getWeekStart(now);

        if (!tokenDate.before(weekStart)) {

            int day = tokenDate.get(Calendar.DAY_OF_WEEK);

            int index = (day + 5) % 7;

            weeklyCounts[index]++;
        }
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
                || "Pending".equalsIgnoreCase(status)
                || "Serving".equalsIgnoreCase(status);
    }

    // --------------------------------
    // PERIOD START AND END
    // --------------------------------

    private Calendar getPeriodStart(Calendar now) {

        Calendar start = (Calendar) now.clone();

        start.set(Calendar.HOUR_OF_DAY, 0);
        start.set(Calendar.MINUTE, 0);
        start.set(Calendar.SECOND, 0);
        start.set(Calendar.MILLISECOND, 0);

        if ("Weekly".equals(selectedPeriod)) {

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

        tvTotalServed.setText(
                String.valueOf(servedTokens)
        );

        // Completion rate = served / all tokens in selected period.
        int completedRate = 0;

        if (totalTokens > 0) {

            completedRate = Math.round(
                    (servedTokens * 100f) / totalTokens
            );
        }

        tvCompletionRate.setText(
                completedRate + "%"
        );

        // Exact average wait requires a completion timestamp.
        tvAverageWait.setText("N/A");
    }

    // --------------------------------
    // WEEKLY PERFORMANCE CHART
    // --------------------------------

    private void displayWeeklyChart() {

        int maximum = 1;

        for (int count : weeklyCounts) {
            if (count > maximum) {
                maximum = count;
            }
        }

        int maxHeight = 140;

        for (int i = 0; i < 7; i++) {

            int height = Math.max(
                    5,
                    (weeklyCounts[i] * maxHeight) / maximum
            );

            android.view.ViewGroup.LayoutParams params =
                    chartBars[i].getLayoutParams();

            params.height = dpToPx(height);

            chartBars[i].setLayoutParams(params);
        }
    }

    // --------------------------------
    // SERVICE EFFICIENCY
    // --------------------------------

    private void displayServiceEfficiency() {

        int rate = 0;

        if (totalTokens > 0) {
            rate = Math.round(
                    (servedTokens * 100f) / totalTokens
            );
        }

        // Until service-specific completion data is available,
        // show the overall completion rate in all three indicators.
        progressGeneral.setProgress(rate);
        progressVerification.setProgress(rate);
        progressSupport.setProgress(rate);
    }

    // --------------------------------
    // SMART INSIGHT
    // --------------------------------

    private void displaySmartInsight() {

        if (totalTokens == 0) {

            tvSmartInsight.setText(
                    "No token activity recorded for this period yet."
            );

            return;
        }

        String insight;

        if (waitingTokens > servedTokens) {

            insight = "There are currently more waiting tokens "
                    + "than served tokens in this period. "
                    + "Consider allocating additional service capacity.";

        } else if (servedTokens > 0) {

            insight = "Your service has completed "
                    + servedTokens + " tokens out of "
                    + totalTokens + " recorded tokens during this period.";

        } else {

            insight = "Token activity is recorded, but no completed "
                    + "tokens are available for this period yet.";
        }

        tvSmartInsight.setText(insight);
    }

    // --------------------------------
    // DP CONVERSION
    // --------------------------------

    private int dpToPx(int dp) {

        return (int) (dp * getResources()
                .getDisplayMetrics().density);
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

    // --------------------------------
    // REFRESH ON RETURN
    // --------------------------------

    @Override
    protected void onResume() {
        super.onResume();

        if (auth != null && auth.getCurrentUser() != null
                && tvTotalServed != null) {

            loadAnalytics();
        }
    }
}