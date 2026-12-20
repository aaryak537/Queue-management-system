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
        shopsRef = FirebaseDatabase.getInstance()
                .getReference("Shops");

        promotionsRef = FirebaseDatabase.getInstance()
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

        tvShopsEmpty.setVisibility(View.VISIBLE);
        tvShopsEmpty.setText("Loading shops...");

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
                            "shopName",
                            "name",
                            "title",
                            "businessName"
                    );

                    item.category = firstValue(
                            child,
                            "category",
                            "type",
                            "shopType"
                    );

                    item.description = firstValue(
                            child,
                            "description",
                            "details",
                            "about"
                    );

                    item.location = firstValue(
                            child,
                            "address",
                            "location",
                            "area",
                            "landmark"
                    );

                    item.phone = firstValue(
                            child,
                            "phone",
                            "phoneNumber",
                            "contactNumber"
                    );

                    item.hours = firstValue(
                            child,
                            "openingHours",
                            "hours",
                            "timings"
                    );

                    item.status = firstValue(
                            child,
                            "status",
                            "availability"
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

                tvShopsEmpty.setVisibility(View.VISIBLE);
                tvShopsEmpty.setText(
                        "Unable to load shops. Please try again."
                );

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

        tvPromotionsEmpty.setVisibility(View.VISIBLE);
        tvPromotionsEmpty.setText("Loading promotions...");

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

                tvPromotionsEmpty.setVisibility(View.VISIBLE);
                tvPromotionsEmpty.setText(
                        "Unable to load promotions. Please try again."
                );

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

        // Records without visibility fields remain visible.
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

        tvExploreSubtitle.setText(
                shops.size() + " shops • "
                        + promotions.size()
                        + " promotions available"
        );
    }

    private void renderShops() {

        layoutShops.removeAllViews();

        int shown = 0;

        for (ExploreItem item : shops) {

            if (!matchesSearch(item)) {
                continue;
            }

            layoutShops.addView(createShopCard(item));
            shown++;
        }

        tvShopCount.setText(String.valueOf(shown));

        tvShopsEmpty.setVisibility(
                shown == 0 ? View.VISIBLE : View.GONE
        );

        if (shown == 0) {

            tvShopsEmpty.setText(
                    searchQuery.isEmpty()
                            ? "No shops are available yet."
                            : "No shops match your search."
            );
        }
    }

    private void renderPromotions() {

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

        tvPromotionCount.setText(String.valueOf(shown));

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
                        17,
                        "#17136F",
                        true
                )
        );

        if (!isEmpty(item.category)) {
            card.addView(
                    createText(
                            item.category,
                            12,
                            "#6653B5",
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
                            12,
                            "#514A91",
                            false
                    )
            );
        }

        if (!isEmpty(item.hours)) {
            card.addView(
                    createText(
                            "Hours: " + item.hours,
                            12,
                            "#514A91",
                            false
                    )
            );
        }

        if (!isEmpty(item.phone)) {
            card.addView(
                    createText(
                            "Contact: " + item.phone,
                            12,
                            "#514A91",
                            false
                    )
            );
        }

        if (!isEmpty(item.status)) {
            card.addView(
                    createText(
                            "Status: " + item.status,
                            11,
                            "#18866D",
                            true
                    )
            );
        }

        if (!isEmpty(item.location)
                || (!isEmpty(item.latitude)
                && !isEmpty(item.longitude))) {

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
        }

        return card;
    }

    private View createPromotionCard(ExploreItem item) {

        LinearLayout card = createCardContainer();

        card.addView(
                createText(
                        "SPECIAL OFFER",
                        10,
                        "#6653B5",
                        true
                )
        );

        card.addView(
                createText(
                        item.title,
                        17,
                        "#17136F",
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
                            12,
                            "#514A91",
                            true
                    )
            );
        }

        if (!isEmpty(item.couponCode)) {
            card.addView(
                    createText(
                            "Coupon code: " + item.couponCode,
                            12,
                            "#18866D",
                            true
                    )
            );
        }

        if (!isEmpty(item.expiry)) {
            card.addView(
                    createText(
                            "Valid till: " + item.expiry,
                            11,
                            "#77718F",
                            false
                    )
            );
        }

        return card;
    }

    private LinearLayout createCardContainer() {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);

        card.setPadding(
                dp(16),
                dp(15),
                dp(16),
                dp(15)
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
        button.setTextSize(12);
        button.setTypeface(null, Typeface.BOLD);
        button.setGravity(Gravity.CENTER);

        button.setPadding(
                dp(12),
                dp(10),
                dp(12),
                dp(10)
        );

        button.setBackground(
                roundBackground("#6653B5", 12)
        );

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        params.topMargin = dp(10);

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
                    "No map application found.",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private GradientDrawable roundBackground(
            String color,
            int radius) {

        GradientDrawable drawable = new GradientDrawable();

        drawable.setColor(Color.parseColor(color));
        drawable.setCornerRadius(dp(radius));

        return drawable;
    }

    private String safe(String value) {
        return value == null ? "" : value;
    }

    private int dp(int value) {
        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    private void detachFirebaseListeners() {

        if (shopsRef != null && shopsListener != null) {
            shopsRef.removeEventListener(shopsListener);
        }

        if (promotionsRef != null && promotionsListener != null) {
            promotionsRef.removeEventListener(promotionsListener);
        }

        shopsListener = null;
        promotionsListener = null;
    }

    @Override
    protected void onStop() {
        detachFirebaseListeners();
        super.onStop();
    }

    private static class ExploreItem {

        String id;

        String title;
        String category;
        String description;
        String location;
        String phone;
        String hours;
        String status;

        String latitude;
        String longitude;

        String shopName;
        String shopId;
        String couponCode;
        String expiry;
    }
}