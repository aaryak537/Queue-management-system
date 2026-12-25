package com.example.flowq;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;

public class MyQueueActivity extends AppCompatActivity {

    private ImageButton btnBack;

    private TextView tvActiveQueueCount;
    private TextView tvEmptyTitle;
    private TextView tvEmptyMessage;

    private ProgressBar progressMyQueues;

    private LinearLayout layoutEmptyQueues;
    private LinearLayout containerMyQueues;
    private ScrollView scrollMyQueues;

    private DatabaseReference userTokensRef;
    private ValueEventListener userTokensListener;

    private final ArrayList<QueueItem> activeQueues =
            new ArrayList<>();

    private boolean listenerAttached = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_myqueue);

        initializeViews();

        if (!initializeFirebase()) {
            finish();
            return;
        }

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });
    }

    private void initializeViews() {

        btnBack = findViewById(R.id.btnBack);
        tvActiveQueueCount = findViewById(R.id.tvActiveQueueCount);
        tvEmptyTitle = findViewById(R.id.tvEmptyTitle);
        tvEmptyMessage = findViewById(R.id.tvEmptyMessage);

        progressMyQueues = findViewById(R.id.progressMyQueues);
        layoutEmptyQueues = findViewById(R.id.layoutEmptyQueues);
        scrollMyQueues = findViewById(R.id.scrollMyQueues);
        containerMyQueues = findViewById(R.id.containerMyQueues);
    }

    private boolean initializeFirebase() {

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {

            Toast.makeText(
                    this,
                    "Please login again.",
                    Toast.LENGTH_SHORT
            ).show();

            return false;
        }

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        userTokensRef = FirebaseDatabase.getInstance()
                .getReference("UserTokens")
                .child(uid);

        return true;
    }

    private void attachListener() {

        if (userTokensRef == null || listenerAttached) {
            return;
        }

        showLoading();

        userTokensListener = new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                activeQueues.clear();

                for (DataSnapshot item : snapshot.getChildren()) {

                    String status = getString(item, "status");

                    if (!isActiveStatus(status)) {
                        continue;
                    }

                    QueueItem queue = new QueueItem();

                    queue.tokenId = item.getKey();

                    queue.queueId = getString(item, "queueId");

                    queue.tokenNumber = getString(item, "tokenNumber");

                    queue.queueName = getFirstValue(
                            item,
                            "queueName",
                            "serviceName",
                            "name"
                    );

                    queue.shopName = getFirstValue(
                            item,
                            "shopName",
                            "organizationName",
                            "hospitalName"
                    );

                    queue.status = status;

                    queue.createdAt = getLong(
                            item,
                            "createdAt",
                            "timestamp"
                    );

                    if (queue.tokenId != null
                            && !queue.tokenId.trim().isEmpty()) {

                        activeQueues.add(queue);
                    }
                }

                Collections.sort(
                        activeQueues,
                        new Comparator<QueueItem>() {
                            @Override
                            public int compare(
                                    QueueItem first,
                                    QueueItem second) {

                                return Long.compare(
                                        second.createdAt,
                                        first.createdAt
                                );
                            }
                        }
                );

                progressMyQueues.setVisibility(View.GONE);

                renderQueues();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                progressMyQueues.setVisibility(View.GONE);
                scrollMyQueues.setVisibility(View.GONE);
                layoutEmptyQueues.setVisibility(View.VISIBLE);

                tvActiveQueueCount.setText("0");

                tvEmptyTitle.setText(
                        "Unable to load your queues"
                );

                tvEmptyMessage.setText(
                        "Please check your connection and try again."
                );

                Toast.makeText(
                        MyQueueActivity.this,
                        "Queue loading failed: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        userTokensRef.addValueEventListener(userTokensListener);
        listenerAttached = true;
    }

    private void showLoading() {

        progressMyQueues.setVisibility(View.VISIBLE);
        layoutEmptyQueues.setVisibility(View.GONE);
        scrollMyQueues.setVisibility(View.GONE);
    }

    private String getString(
            DataSnapshot snapshot,
            String key) {

        Object value = snapshot.child(key).getValue();

        if (value == null) {
            return null;
        }

        return String.valueOf(value);
    }

    private String getFirstValue(
            DataSnapshot snapshot,
            String first,
            String second,
            String third) {

        String value = getString(snapshot, first);

        if (value == null || value.trim().isEmpty()) {
            value = getString(snapshot, second);
        }

        if (value == null || value.trim().isEmpty()) {
            value = getString(snapshot, third);
        }

        return value;
    }

    private long getLong(
            DataSnapshot snapshot,
            String first,
            String second) {

        Object value = snapshot.child(first).getValue();

        if (value == null) {
            value = snapshot.child(second).getValue();
        }

        if (value instanceof Number) {
            return ((Number) value).longValue();
        }

        if (value instanceof String) {
            try {
                return Long.parseLong((String) value);
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }

        return 0L;
    }

    private boolean isActiveStatus(String status) {

        return status != null
                && (status.equalsIgnoreCase("Waiting")
                || status.equalsIgnoreCase("Pending")
                || status.equalsIgnoreCase("Next")
                || status.equalsIgnoreCase("Serving"));
    }

    private void renderQueues() {

        containerMyQueues.removeAllViews();

        tvActiveQueueCount.setText(
                String.valueOf(activeQueues.size())
        );

        if (activeQueues.isEmpty()) {

            scrollMyQueues.setVisibility(View.GONE);
            layoutEmptyQueues.setVisibility(View.VISIBLE);

            tvEmptyTitle.setText("No active queues");

            tvEmptyMessage.setText(
                    "Queues you join will appear here. "
                            + "Completed and cancelled queues are available in History."
            );

            return;
        }

        layoutEmptyQueues.setVisibility(View.GONE);
        scrollMyQueues.setVisibility(View.VISIBLE);

        for (QueueItem item : activeQueues) {
            containerMyQueues.addView(createQueueCard(item));
        }
    }

    private View createQueueCard(final QueueItem item) {

        CardView card = new CardView(this);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dpToPx(13);

        card.setLayoutParams(cardParams);
        card.setRadius(dpToPx(18));
        card.setCardElevation(dpToPx(3));
        card.setCardBackgroundColor(Color.WHITE);
        card.setUseCompatPadding(true);
        card.setClickable(true);
        card.setFocusable(true);

        LinearLayout content = new LinearLayout(this);

        content.setOrientation(LinearLayout.VERTICAL);

        content.setPadding(
                dpToPx(17),
                dpToPx(16),
                dpToPx(17),
                dpToPx(16)
        );

        LinearLayout topRow = new LinearLayout(this);

        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titleArea = new LinearLayout(this);

        titleArea.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams titleParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        titleArea.setLayoutParams(titleParams);

        TextView shop = new TextView(this);

        shop.setText(
                item.shopName == null || item.shopName.trim().isEmpty()
                        ? "FlowQ Queue"
                        : item.shopName
        );

        shop.setTextColor(Color.parseColor("#17136F"));
        shop.setTextSize(16);
        shop.setTypeface(null, Typeface.BOLD);

        TextView queueName = new TextView(this);

        queueName.setText(
                item.queueName == null || item.queueName.trim().isEmpty()
                        ? "Service Queue"
                        : item.queueName
        );

        queueName.setTextColor(Color.parseColor("#77718F"));
        queueName.setTextSize(13);

        titleArea.addView(shop);
        titleArea.addView(queueName);

        TextView status = new TextView(this);

        status.setText(item.status);
        status.setTextSize(11);
        status.setTypeface(null, Typeface.BOLD);

        status.setPadding(
                dpToPx(11),
                dpToPx(7),
                dpToPx(11),
                dpToPx(7)
        );

        int statusColor;
        int statusBackgroundColor;

        if ("Serving".equalsIgnoreCase(item.status)) {

            statusColor = Color.parseColor("#087C5C");
            statusBackgroundColor = Color.parseColor("#DDF7EF");

        } else if ("Next".equalsIgnoreCase(item.status)) {

            statusColor = Color.parseColor("#A65A00");
            statusBackgroundColor = Color.parseColor("#FFF0D9");

        } else {

            statusColor = Color.parseColor("#6138D8");
            statusBackgroundColor = Color.parseColor("#EDE9FF");
        }

        status.setTextColor(statusColor);

        GradientDrawable statusBackground =
                new GradientDrawable();

        statusBackground.setColor(statusBackgroundColor);
        statusBackground.setCornerRadius(dpToPx(20));

        status.setBackground(statusBackground);

        topRow.addView(titleArea);
        topRow.addView(status);

        TextView tokenNumber = new TextView(this);

        tokenNumber.setText(
                "Token " + (
                        item.tokenNumber == null
                                ? "--"
                                : item.tokenNumber
                )
        );

        tokenNumber.setTextColor(Color.parseColor("#16B89A"));
        tokenNumber.setTextSize(23);
        tokenNumber.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams tokenParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        tokenParams.topMargin = dpToPx(17);

        tokenNumber.setLayoutParams(tokenParams);

        TextView action = new TextView(this);

        action.setText("View live token details  →");
        action.setTextColor(Color.parseColor("#6138D8"));
        action.setTextSize(12);
        action.setTypeface(null, Typeface.BOLD);

        LinearLayout.LayoutParams actionParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        actionParams.topMargin = dpToPx(10);

        action.setLayoutParams(actionParams);

        content.addView(topRow);
        content.addView(tokenNumber);
        content.addView(action);

        card.addView(content);

        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openToken(item);
            }
        });

        return card;
    }

    private void openToken(QueueItem item) {

        if (item.tokenId == null
                || item.tokenId.trim().isEmpty()) {

            Toast.makeText(
                    this,
                    "Token information unavailable.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Intent intent = new Intent(
                MyQueueActivity.this,
                TokenActivity.class
        );

        intent.putExtra("tokenId", item.tokenId);
        intent.putExtra("queueId", item.queueId);

        startActivity(intent);
    }

    private int dpToPx(int dp) {

        return (int) (dp * getResources()
                .getDisplayMetrics().density);
    }

    private void detachListener() {

        if (userTokensRef != null
                && userTokensListener != null
                && listenerAttached) {

            userTokensRef.removeEventListener(userTokensListener);
        }

        userTokensListener = null;
        listenerAttached = false;
    }

    private static class QueueItem {

        String tokenId;
        String queueId;
        String tokenNumber;
        String queueName;
        String shopName;
        String status;

        long createdAt;
    }

    @Override
    protected void onStart() {
        super.onStart();
        attachListener();
    }

    @Override
    protected void onStop() {
        detachListener();
        super.onStop();
    }
}