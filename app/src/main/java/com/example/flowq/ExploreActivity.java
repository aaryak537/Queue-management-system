package com.example.flowq;

import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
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
import java.util.List;
import java.util.Locale;

public class ExploreActivity extends AppCompatActivity {

    private TextView btnBack;
    private TextView btnExploreQueues;
    private EditText etExploreSearch;

    private TextView tvShopCount;
    private TextView tvPromotionCount;
    private TextView tvShopsEmpty;
    private TextView tvPromotionsEmpty;
    private TextView tvExploreSubtitle;

    private LinearLayout layoutShops;
    private LinearLayout layoutPromotions;

    private DatabaseReference shopsRef;
    private DatabaseReference promotionsRef;

    private ValueEventListener shopsListener;
    private ValueEventListener promotionsListener;

    private final List<ExploreItem> shops = new ArrayList<>();
    private final List<ExploreItem> promotions = new ArrayList<>();

    private String searchQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_explore);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            Toast.makeText(
                    this,
                    "Please login to explore.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        initializeViews();
        initializeFirebase();
        setupListeners();
    }

    private void initializeViews() {
        btnBack = findViewById(R.id.btnBack);
        btnExploreQueues = findViewById(R.id.btnExploreQueues);
        etExploreSearch = findViewById(R.id.etExploreSearch);

        tvShopCount = findViewById(R.id.tvShopCount);
        tvPromotionCount = findViewById(R.id.tvPromotionCount);

        tvShopsEmpty = findViewById(R.id.tvShopsEmpty);
        tvPromotionsEmpty = findViewById(R.id.tvPromotionsEmpty);
        tvExploreSubtitle = findViewById(R.id.tvExploreSubtitle);

        layoutShops = findViewById(R.id.layoutShops);
        layoutPromotions = findViewById(R.id.layoutPromotions);
    }

    private void initializeFirebase() {
        shopsRef = FirebaseDatabase.getInstance("https://queue-73708-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Shops");

        promotionsRef = FirebaseDatabase.getInstance("https://queue-73708-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Promotions");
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

        if (btnExploreQueues != null) {
            btnExploreQueues.setOnClickListener(
                    new View.OnClickListener() {
                        @Override
                        public void onClick(View view) {

                            Intent intent = new Intent(
                                    ExploreActivity.this,
                                    FindQueueActivity.class
                            );

                            startActivity(intent);
                        }
                    }
            );
        }

        if (etExploreSearch != null) {
            etExploreSearch.addTextChangedListener(
                    new TextWatcher() {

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

                            searchQuery = s.toString()
                                    .trim()
                                    .toLowerCase(Locale.getDefault());

                            renderLists();
                        }

                        @Override
                        public void afterTextChanged(Editable s) {
                        }
                    }
            );
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        attachFirebaseListeners();
    }

    private void attachFirebaseListeners() {

        if (shopsRef != null && shopsListener == null) {
            attachShopsListener();
        }

        if (promotionsRef != null && promotionsListener == null) {
            attachPromotionsListener();
        }
    }

    private void attachShopsListener() {

        if (tvShopsEmpty != null) {
            tvShopsEmpty.setVisibility(View.VISIBLE);
            tvShopsEmpty.setText("Loading shops...");
        }

        shopsListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                shops.clear();

                for (DataSnapshot child : snapshot.getChildren()) {

                    if (!isVisibleToCustomers(child)) {
                        continue;
                    }

                    ExploreItem item = new ExploreItem();

                    item.id = child.getKey();

                    item.title = firstValue(
                            child,
                            "name",
                            "shopName",
                            "title",
                            "businessName"
                    );

                    item.category = firstValue(
                            child,
                            "category",
                            "type",
                            "serviceType"
                    );

                    item.description = firstValue(
                            child,
                            "description",
                            "details",
                            "subCategory"
                    );

                    item.location = firstValue(
                            child,
                            "location",
                            "address",
                            "city",
                            "area"
                    );

                    item.hours = firstValue(
                            child,
                            "hours",
                            "timing",
                            "openHours"
                    );

                    item.phone = firstValue(
                            child,
                            "phone",
                            "contact",
                            "mobileNumber"
                    );

                    item.status = firstValue(
                            child,
                            "status",
                            "queueStatus"
                    );

                    item.latitude = firstValue(
                            child,
                            "latitude",
                            "lat"
                    );

                    item.longitude = firstValue(
                            child,
                            "longitude",
                            "lng",
                            "long"
                    );

                    if (isEmpty(item.title)) {
                        item.title = "Local Shop";
                    }

                    shops.add(item);
                }

                renderLists();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                if (tvShopsEmpty != null) {
                    tvShopsEmpty.setVisibility(View.VISIBLE);
                    tvShopsEmpty.setText(
                            "Unable to load shops. Please try again."
                    );
                }

                Toast.makeText(
                        ExploreActivity.this,
                        "Shops: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        shopsRef.addValueEventListener(shopsListener);
    }

    private void attachPromotionsListener() {

        if (tvPromotionsEmpty != null) {
            tvPromotionsEmpty.setVisibility(View.VISIBLE);
            tvPromotionsEmpty.setText("Loading promotions...");
        }

        promotionsListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                promotions.clear();

                for (DataSnapshot child : snapshot.getChildren()) {

                    if (!isVisibleToCustomers(child)) {
                        continue;
                    }

                    ExploreItem item = new ExploreItem();

                    item.id = child.getKey();

                    item.title = firstValue(
                            child,
                            "title",
                            "promotionName",
                            "name",
                            "offerTitle"
                    );

                    item.description = firstValue(
                            child,
                            "description",
                            "offer",
                            "details"
                    );

                    item.shopName = firstValue(
                            child,
                            "shopName",
                            "businessName",
                            "merchantName"
                    );

                    item.shopId = firstValue(
                            child,
                            "shopId",
                            "businessId"
                    );

                    item.couponCode = firstValue(
                            child,
                            "couponCode",
                            "code",
                            "promoCode"
                    );

                    item.expiry = firstValue(
                            child,
                            "expiryDate",
                            "endDate",
                            "validTill"
                    );

                    item.status = firstValue(
                            child,
                            "status"
                    );

                    if (isEmpty(item.title)) {
                        item.title = "Special Offer";
                    }

                    promotions.add(item);
                }

                renderLists();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                if (tvPromotionsEmpty != null) {
                    tvPromotionsEmpty.setVisibility(View.VISIBLE);
                    tvPromotionsEmpty.setText(
                            "Unable to load promotions. Please try again."
                    );
                }

                Toast.makeText(
                        ExploreActivity.this,
                        "Promotions: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        promotionsRef.addValueEventListener(promotionsListener);
    }

    private boolean isVisibleToCustomers(DataSnapshot snapshot) {

        String[] booleanFields = {
                "isActive",
                "active",
                "isApproved",
                "approved",
                "published"
        };

        for (String field : booleanFields) {

            DataSnapshot value = snapshot.child(field);

            if (value.exists()) {

                Object raw = value.getValue();

                if (raw instanceof Boolean) {
                    return (Boolean) raw;
                }

                if (raw != null) {
                    String text = String.valueOf(raw);

                    return text.equalsIgnoreCase("true")
                            || text.equalsIgnoreCase("yes")
                            || text.equalsIgnoreCase("1");
                }
            }
        }

        String status = firstValue(
                snapshot,
                "status",
                "visibility"
        );

        if (!isEmpty(status)) {

            return status.equalsIgnoreCase("active")
                    || status.equalsIgnoreCase("approved")
                    || status.equalsIgnoreCase("published")
                    || status.equalsIgnoreCase("live")
                    || status.equalsIgnoreCase("available");
        }

        return true;
    }

    private String firstValue(
            DataSnapshot snapshot,
            String... fields) {

        for (String field : fields) {

            Object value = snapshot.child(field).getValue();

            if (value != null) {

                String result = String.valueOf(value).trim();

                if (!result.isEmpty()) {
                    return result;
                }
            }
        }

        return null;
    }

    private boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private void renderLists() {
        renderShops();
        renderPromotions();

        if (tvExploreSubtitle != null) {
            tvExploreSubtitle.setText(
                    shops.size() + " shops • "
                            + promotions.size()
                            + " promotions available"
            );
        }
    }

    private void renderShops() {

        if (layoutShops == null) return;

        layoutShops.removeAllViews();

        int shown = 0;

        for (ExploreItem item : shops) {

            if (!matchesSearch(item)) {
                continue;
            }

            layoutShops.addView(createShopCard(item));
            shown++;
        }

        if (tvShopCount != null) {
            tvShopCount.setText(String.valueOf(shown));
        }

        if (tvShopsEmpty != null) {
            tvShopsEmpty.setVisibility(
                    shown == 0 ? View.VISIBLE : View.GONE
            );

            if (shown == 0) {
                tvShopsEmpty.setText(
                        searchQuery.isEmpty()
                                ? "No shops are available right now."
                                : "No shops match your search."
                );
            }
        }
    }

    private void renderPromotions() {

        if (layoutPromotions == null) return;

        layoutPromotions.removeAllViews();

        int shown = 0;

        for (ExploreItem item : promotions) {

            if (!matchesSearch(item)) {
                continue;
            }

            layoutPromotions.addView(
                    createPromotionCard(item)
            );

            shown++;
        }

        if (tvPromotionCount != null) {
            tvPromotionCount.setText(String.valueOf(shown));
        }

        if (tvPromotionsEmpty != null) {
            tvPromotionsEmpty.setVisibility(
                    shown == 0 ? View.VISIBLE : View.GONE
            );

            if (shown == 0) {
                tvPromotionsEmpty.setText(
                        searchQuery.isEmpty()
                                ? "No active promotions are available right now."
                                : "No promotions match your search."
                );
            }
        }
    }

    private boolean matchesSearch(ExploreItem item) {

        if (searchQuery.isEmpty()) {
            return true;
        }

        String searchable =
                safe(item.title) + " "
                        + safe(item.category) + " "
                        + safe(item.description) + " "
                        + safe(item.location) + " "
                        + safe(item.shopName) + " "
                        + safe(item.couponCode);

        return searchable.toLowerCase(
                Locale.getDefault()
        ).contains(searchQuery);
    }

    private View createShopCard(ExploreItem item) {

        LinearLayout card = createCardContainer();

        card.addView(
                createText(
                        item.title,
                        19,
                        "#17105F",
                        true
                )
        );

        if (!isEmpty(item.category)) {
            card.addView(
                    createText(
                            item.category,
                            13,
                            "#6254D9",
                            true
                    )
            );
        }

        if (!isEmpty(item.description)) {
            card.addView(
                    createText(
                            item.description,
                            13,
                            "#77718F",
                            false
                    )
            );
        }

        if (!isEmpty(item.location)) {
            card.addView(
                    createText(
                            "Location: " + item.location,
                            13,
                            "#484E6D",
                            false
                    )
            );
        }

        if (!isEmpty(item.hours)) {
            card.addView(
                    createText(
                            "Hours: " + item.hours,
                            13,
                            "#484E6D",
                            false
                    )
            );
        }

        if (!isEmpty(item.phone)) {
            card.addView(
                    createText(
                            "Contact: " + item.phone,
                            13,
                            "#484E6D",
                            false
                    )
            );
        }

        if (!isEmpty(item.status)) {
            card.addView(
                    createText(
                            "Status: " + item.status,
                            13,
                            "#10B981",
                            true
                    )
            );
        }

        TextView mapButton = createActionText("View on Map");

        mapButton.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        openMap(item);
                    }
                }
        );

        card.addView(mapButton);

        return card;
    }

    private View createPromotionCard(ExploreItem item) {

        LinearLayout card = createCardContainer();

        TextView badge = createText("SPECIAL OFFER", 10, "#6254D9", true);
        badge.setBackgroundResource(R.drawable.bg_chip);
        badge.setPadding(dp(10), dp(4), dp(10), dp(4));
        LinearLayout.LayoutParams badgeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        badgeParams.bottomMargin = dp(6);
        badge.setLayoutParams(badgeParams);
        card.addView(badge);

        card.addView(
                createText(
                        item.title,
                        19,
                        "#17105F",
                        true
                )
        );

        if (!isEmpty(item.description)) {
            card.addView(
                    createText(
                            item.description,
                            13,
                            "#77718F",
                            false
                    )
            );
        }

        if (!isEmpty(item.shopName)) {
            card.addView(
                    createText(
                            "From: " + item.shopName,
                            13,
                            "#484E6D",
                            true
                    )
            );
        }

        if (!isEmpty(item.couponCode)) {
            card.addView(
                    createText(
                            "Coupon code: " + item.couponCode,
                            13,
                            "#10B981",
                            true
                    )
            );
        }

        if (!isEmpty(item.expiry)) {
            card.addView(
                    createText(
                            "Valid till: " + item.expiry,
                            12,
                            "#6254D9",
                            true
                    )
            );
        }

        return card;
    }

    private LinearLayout createCardContainer() {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);

        card.setPadding(
                dp(18),
                dp(18),
                dp(18),
                dp(18)
        );

        card.setBackgroundResource(
                R.drawable.bg_glass_card
        );

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.bottomMargin = dp(12);

        card.setLayoutParams(params);

        return card;
    }

    private TextView createText(
            String value,
            int size,
            String color,
            boolean bold) {

        TextView text = new TextView(this);

        text.setText(value);
        text.setTextColor(Color.parseColor(color));
        text.setTextSize(size);

        text.setPadding(
                0,
                dp(3),
                0,
                dp(3)
        );

        if (bold) {
            text.setTypeface(null, Typeface.BOLD);
        }

        return text;
    }

    private TextView createActionText(String value) {

        TextView button = new TextView(this);

        button.setText(value + "  →");
        button.setTextColor(Color.WHITE);
        button.setTextSize(13);
        button.setTypeface(null, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);

        button.setPadding(
                dp(12),
                dp(12),
                dp(12),
                dp(12)
        );

        button.setBackgroundResource(R.drawable.bg_primary_button);

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = dp(14);

        button.setLayoutParams(params);

        return button;
    }

    private void openMap(ExploreItem item) {

        Uri uri;

        if (!isEmpty(item.latitude)
                && !isEmpty(item.longitude)) {

            uri = Uri.parse(
                    "geo:" + item.latitude + "," + item.longitude
                            + "?q=" + item.latitude + ","
                            + item.longitude
                            + "(" + Uri.encode(item.title) + ")"
            );

        } else {

            uri = Uri.parse(
                    "geo:0,0?q=" + Uri.encode(
                            safe(item.title) + " "
                                    + safe(item.location)
                    )
            );
        }

        Intent intent = new Intent(
                Intent.ACTION_VIEW,
                uri
        );

        if (intent.resolveActivity(getPackageManager()) != null) {
            startActivity(intent);
        } else {
            Toast.makeText(
                    this,
                    "Opening map for " + item.title + "...",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private int dp(int value) {
        float density = getResources()
                .getDisplayMetrics()
                .density;

        return Math.round(value * density);
    }

    private String safe(String input) {
        return input == null ? "" : input;
    }

    @Override
    protected void onStop() {
        super.onStop();

        if (shopsRef != null && shopsListener != null) {
            shopsRef.removeEventListener(shopsListener);
            shopsListener = null;
        }

        if (promotionsRef != null && promotionsListener != null) {
            promotionsRef.removeEventListener(promotionsListener);
            promotionsListener = null;
        }
    }

    private static class ExploreItem {
        String id;
        String title;
        String category;
        String description;
        String location;
        String hours;
        String phone;
        String status;
        String latitude;
        String longitude;

        String shopName;
        String shopId;
        String couponCode;
        String expiry;
    }
}
