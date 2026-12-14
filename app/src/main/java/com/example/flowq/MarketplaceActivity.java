package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class MarketplaceActivity extends AppCompatActivity {

    private TextView tvShopCount;
    private TextView tvPromotionCount;
    private TextView tvShopEmpty;
    private TextView tvPromotionEmpty;

    private LinearLayout layoutShopList;
    private LinearLayout layoutPromotionList;

    private DatabaseReference shopsRef;
    private DatabaseReference promotionsRef;

    private ValueEventListener shopsListener;
    private ValueEventListener promotionsListener;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_marketplace);

        shopsRef = FirebaseDatabase.getInstance().getReference("Shops");
        promotionsRef = FirebaseDatabase.getInstance().getReference("Promotions");

        initializeViews();
        loadShops();
        loadPromotions();
    }

    private void initializeViews() {
        tvShopCount = findViewById(R.id.tvShopCount);
        tvPromotionCount = findViewById(R.id.tvPromotionCount);

        tvShopEmpty = findViewById(R.id.tvShopEmpty);
        tvPromotionEmpty = findViewById(R.id.tvPromotionEmpty);

        layoutShopList = findViewById(R.id.layoutShopList);
        layoutPromotionList = findViewById(R.id.layoutPromotionList);
    }
    private void loadShops() {
        shopsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                layoutShopList.removeAllViews();

                int count = 0;

                for (DataSnapshot shop : snapshot.getChildren()) {
                    count++;
                    addRecordCard(
                            layoutShopList,
                            getFirstValue(shop, "shopName", "name", "title"),
                            getFirstValue(shop, "category", "description", "address"),
                            getFirstValue(shop, "status", "isActive")
                    );
                }

                tvShopCount.setText(String.valueOf(count));
                tvShopEmpty.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(
                        MarketplaceActivity.this,
                        "Unable to load shops: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        shopsRef.addValueEventListener(shopsListener);
    }

    private void loadPromotions() {
        promotionsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                layoutPromotionList.removeAllViews();

                int count = 0;

                for (DataSnapshot promotion : snapshot.getChildren()) {
                    count++;
                    addRecordCard(
                            layoutPromotionList,
                            getFirstValue(promotion, "title", "promotionName", "name"),
                            getFirstValue(promotion, "description", "offer", "details"),
                            getFirstValue(promotion, "status", "isActive")
                    );
                }

                tvPromotionCount.setText(String.valueOf(count));
                tvPromotionEmpty.setVisibility(
                        count == 0 ? View.VISIBLE : View.GONE
                );
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Toast.makeText(
                        MarketplaceActivity.this,
                        "Unable to load promotions: " + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        promotionsRef.addValueEventListener(promotionsListener);
    }

    private String getFirstValue(DataSnapshot snapshot, String... fields) {
        for (String field : fields) {
            DataSnapshot child = snapshot.child(field);

            if (!child.exists()) {
                continue;
            }

            Object value = child.getValue();

            if (value != null) {
                return String.valueOf(value);
            }
        }

        return "";
    }

    private void addRecordCard(
            LinearLayout parent,
            String title,
            String description,
            String status
    ) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(18, 15, 18, 15);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(0, 0, 0, 12);
        card.setLayoutParams(cardParams);
        card.setBackgroundResource(R.drawable.bg_glass_card);

        TextView titleView = new TextView(this);
        titleView.setText(title.isEmpty() ? "Unnamed record" : title);
        titleView.setTextColor(0xFF17136F);
        titleView.setTextSize(15);
        titleView.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView descriptionView = new TextView(this);
        descriptionView.setText(
                description.isEmpty() ? "No additional details" : description
        );
        descriptionView.setTextColor(0xFF77718F);
        descriptionView.setTextSize(12);
        descriptionView.setPadding(0, 6, 0, 4);

        TextView statusView = new TextView(this);
        statusView.setText(
                status.isEmpty() ? "Status not specified" : "Status: " + status
        );
        statusView.setTextColor(0xFF514A91);
        statusView.setTextSize(11);

        card.addView(titleView);
        card.addView(descriptionView);
        card.addView(statusView);

        parent.addView(card);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (shopsRef != null && shopsListener != null) {
            shopsRef.removeEventListener(shopsListener);
        }

        if (promotionsRef != null && promotionsListener != null) {
            promotionsRef.removeEventListener(promotionsListener);
        }
    }
}