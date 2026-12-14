package com.example.flowq;

import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ServerValue;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.List;

public class MarketplaceActivity extends AppCompatActivity {

    private TextView tvShopCount, tvPromotionCount;
    private TextView tvShopEmpty, tvPromotionEmpty;
    private LinearLayout layoutShopList, layoutPromotionList;

    private DatabaseReference shopsRef, promotionsRef, adminRef;

    private ValueEventListener shopsListener, promotionsListener;

    private final List<Record> shops = new ArrayList<>();
    private final List<Record> promotions = new ArrayList<>();

    private final int PURPLE = 0xFF6138D8;
    private final int NAVY = 0xFF17136F;
    private final int SECONDARY = 0xFF77718F;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_marketplace);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        shopsRef = FirebaseDatabase.getInstance().getReference("Shops");
        promotionsRef = FirebaseDatabase.getInstance().getReference("Promotions");
        adminRef = FirebaseDatabase.getInstance().getReference("Admin").child(uid);

        initializeViews();
        verifyAdminAndLoad();
    }

    private void initializeViews() {
        tvShopCount = findViewById(R.id.tvShopCount);
        tvPromotionCount = findViewById(R.id.tvPromotionCount);
        tvShopEmpty = findViewById(R.id.tvShopEmpty);
        tvPromotionEmpty = findViewById(R.id.tvPromotionEmpty);
        layoutShopList = findViewById(R.id.layoutShopList);
        layoutPromotionList = findViewById(R.id.layoutPromotionList);

        findViewById(R.id.btnAddShop).setOnClickListener(v -> showShopDialog(null));
        findViewById(R.id.btnAddPromotion).setOnClickListener(v -> showPromotionDialog(null));
    }

    private void verifyAdminAndLoad() {
        adminRef.child("active").get().addOnSuccessListener(snapshot -> {
            Boolean active = snapshot.getValue(Boolean.class);

            if (active == null || !active) {
                Toast.makeText(this, "Admin access is not active.", Toast.LENGTH_LONG).show();
                finish();
                return;
            }

            loadShops();
            loadPromotions();

        }).addOnFailureListener(error ->
                Toast.makeText(this, "Unable to verify admin access.", Toast.LENGTH_LONG).show()
        );
    }

    private void loadShops() {
        shopsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                shops.clear();

                for (DataSnapshot item : snapshot.getChildren()) {
                    Record record = new Record();
                    record.id = item.getKey();
                    record.title = text(item, "shopName", "name", "title");
                    record.description = text(item, "description", "details", "about");
                    record.active = item.child("isActive").getValue(Boolean.class) != null
                            ? Boolean.TRUE.equals(item.child("isActive").getValue(Boolean.class))
                            : !"inactive".equalsIgnoreCase(text(item, "status"));

                    record.data = item;
                    shops.add(record);
                }

                renderRecords();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                toast("Unable to load shops: " + error.getMessage());
            }
        };

        shopsRef.addValueEventListener(shopsListener);
    }

    private void loadPromotions() {
        promotionsListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                promotions.clear();

                for (DataSnapshot item : snapshot.getChildren()) {
                    Record record = new Record();
                    record.id = item.getKey();
                    record.title = text(item, "title", "promotionName", "name");
                    record.description = text(item, "offer", "description", "details");
                    record.active = item.child("isActive").getValue(Boolean.class) != null
                            ? Boolean.TRUE.equals(item.child("isActive").getValue(Boolean.class))
                            : !"inactive".equalsIgnoreCase(text(item, "status"));

                    record.data = item;
                    promotions.add(record);
                }

                renderRecords();
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                toast("Unable to load promotions: " + error.getMessage());
            }
        };

        promotionsRef.addValueEventListener(promotionsListener);
    }

    private void renderRecords() {
        layoutShopList.removeAllViews();
        layoutPromotionList.removeAllViews();

        tvShopCount.setText(String.valueOf(shops.size()));
        tvPromotionCount.setText(String.valueOf(promotions.size()));

        tvShopEmpty.setVisibility(shops.isEmpty() ? View.VISIBLE : View.GONE);
        tvPromotionEmpty.setVisibility(promotions.isEmpty() ? View.VISIBLE : View.GONE);

        for (Record shop : shops) {
            addRecordCard(layoutShopList, shop, true);
        }

        for (Record promotion : promotions) {
            addRecordCard(layoutPromotionList, promotion, false);
        }

        if (shops.isEmpty()) {
            layoutShopList.addView(tvShopEmpty);
        }

        if (promotions.isEmpty()) {
            layoutPromotionList.addView(tvPromotionEmpty);
        }
    }

    private void addRecordCard(LinearLayout parent, Record record, boolean isShop) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(14));
        card.setBackgroundResource(R.drawable.bg_glass_card);

        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(cardParams);

        TextView title = new TextView(this);
        title.setText(record.title.isEmpty() ? "Untitled listing" : record.title);
        title.setTextColor(NAVY);
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);

        TextView description = new TextView(this);
        description.setText(record.description.isEmpty()
                ? "No description provided" : record.description);
        description.setTextColor(SECONDARY);
        description.setTextSize(12);
        description.setPadding(0, dp(5), 0, dp(7));

        TextView status = new TextView(this);
        status.setText(record.active ? "● Active" : "● Inactive");
        status.setTextColor(record.active ? 0xFF238C55 : 0xFFD98225);
        status.setTextSize(12);
        status.setTypeface(null, Typeface.BOLD);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        actions.setPadding(0, dp(10), 0, 0);

        TextView edit = actionText("Edit", PURPLE);
        TextView toggle = actionText(record.active ? "Deactivate" : "Activate", NAVY);
        TextView delete = actionText("Delete", 0xFFD34242);

        actions.addView(edit);
        actions.addView(toggle);
        actions.addView(delete);

        edit.setOnClickListener(v -> {
            if (isShop) showShopDialog(record);
            else showPromotionDialog(record);
        });

        toggle.setOnClickListener(v -> toggleRecord(record, isShop));
        delete.setOnClickListener(v -> confirmDelete(record, isShop));

        card.addView(title);
        card.addView(description);
        card.addView(status);
        card.addView(actions);

        parent.addView(card);
    }

    private TextView actionText(String label, int color) {
        TextView view = new TextView(this);
        view.setText(label);
        view.setTextColor(color);
        view.setTextSize(12);
        view.setTypeface(null, Typeface.BOLD);
        view.setPadding(dp(9), dp(7), dp(9), dp(7));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    // ---------------- SHOP FORM ----------------

    private void showShopDialog(Record existing) {
        boolean editing = existing != null;
        DataSnapshot data = editing ? existing.data : null;

        LinearLayout form = createForm();

        EditText name = addField(form, "Shop name", value(data, "shopName", "name"));
        EditText category = addField(form, "Category", value(data, "category", "type"));
        EditText description = addField(form, "Description", value(data, "description", "details"));
        EditText address = addField(form, "Address / Location", value(data, "address", "location"));
        EditText phone = addField(form, "Phone number", value(data, "phone", "phoneNumber"));
        EditText hours = addField(form, "Opening hours", value(data, "openingHours", "timings"));
        EditText image = addField(form, "Image URL (optional)", value(data, "imageUrl", "shopImage"));

        new AlertDialog.Builder(this)
                .setTitle(editing ? "Edit Shop" : "Add Shop")
                .setView(wrapForm(form))
                .setNegativeButton("Cancel", null)
                .setPositiveButton(editing ? "Save Changes" : "Add Shop", (dialog, which) -> {
                    String shopName = field(name);
                    String shopCategory = field(category);
                    String shopDescription = field(description);
                    String shopAddress = field(address);

                    if (shopName.isEmpty() || shopCategory.isEmpty()
                            || shopDescription.isEmpty() || shopAddress.isEmpty()) {
                        toast("Please complete the required shop fields.");
                        return;
                    }

                    String id = editing ? existing.id : shopsRef.push().getKey();
                    if (id == null) return;

                    long now = System.currentTimeMillis();
                    boolean active = editing ? existing.active : true;

                    java.util.Map<String, Object> values = new java.util.HashMap<>();
                    values.put("shopName", shopName);
                    values.put("category", shopCategory);
                    values.put("description", shopDescription);
                    values.put("address", shopAddress);
                    values.put("phone", field(phone));
                    values.put("openingHours", field(hours));
                    values.put("imageUrl", field(image));
                    values.put("isActive", active);
                    values.put("status", active ? "Active" : "Inactive");
                    values.put("updatedAt", now);

                    if (!editing) values.put("createdAt", now);

                    shopsRef.child(id).updateChildren(values)
                            .addOnSuccessListener(unused -> {
                                toast(editing ? "Shop updated." : "Shop added.");
                                logMarketplaceAction(editing ? "Shop updated" : "Shop added", shopName);
                            })
                            .addOnFailureListener(error -> toast("Shop save failed: " + error.getMessage()));
                })
                .show();
    }

    // ---------------- PROMOTION FORM ----------------

    private void showPromotionDialog(Record existing) {
        boolean editing = existing != null;
        DataSnapshot data = editing ? existing.data : null;

        LinearLayout form = createForm();

        EditText title = addField(form, "Promotion title", value(data, "title", "promotionName"));
        EditText description = addField(form, "Description", value(data, "description", "details"));
        EditText offer = addField(form, "Offer (e.g. 10% off)", value(data, "offer"));
        EditText category = addField(form, "Category", value(data, "category"));
        EditText shopId = addField(form, "Shop ID (optional)", value(data, "shopId"));
        EditText startDate = addField(form, "Start date (e.g. 2026-12-20)", value(data, "startDate"));
        EditText endDate = addField(form, "End date (e.g. 2026-12-31)", value(data, "endDate"));

        new AlertDialog.Builder(this)
                .setTitle(editing ? "Edit Promotion" : "Add Promotion")
                .setView(wrapForm(form))
                .setNegativeButton("Cancel", null)
                .setPositiveButton(editing ? "Save Changes" : "Add Promotion", (dialog, which) -> {
                    String promotionTitle = field(title);
                    String promotionDescription = field(description);
                    String promotionOffer = field(offer);

                    if (promotionTitle.isEmpty() || promotionDescription.isEmpty()
                            || promotionOffer.isEmpty()) {
                        toast("Enter a title, description and offer.");
                        return;
                    }

                    String id = editing ? existing.id : promotionsRef.push().getKey();
                    if (id == null) return;

                    long now = System.currentTimeMillis();
                    boolean active = editing ? existing.active : true;

                    java.util.Map<String, Object> values = new java.util.HashMap<>();
                    values.put("title", promotionTitle);
                    values.put("description", promotionDescription);
                    values.put("offer", promotionOffer);
                    values.put("category", field(category));
                    values.put("shopId", field(shopId));
                    values.put("startDate", field(startDate));
                    values.put("endDate", field(endDate));
                    values.put("isActive", active);
                    values.put("status", active ? "Active" : "Inactive");
                    values.put("updatedAt", now);

                    if (!editing) values.put("createdAt", now);

                    promotionsRef.child(id).updateChildren(values)
                            .addOnSuccessListener(unused -> {
                                toast(editing ? "Promotion updated." : "Promotion added.");
                                logMarketplaceAction(
                                        editing ? "Promotion updated" : "Promotion added",
                                        promotionTitle
                                );
                            })
                            .addOnFailureListener(error ->
                                    toast("Promotion save failed: " + error.getMessage()));
                })
                .show();
    }

    // ---------------- ACTIVATE / DEACTIVATE ----------------

    private void toggleRecord(Record record, boolean isShop) {
        DatabaseReference ref = (isShop ? shopsRef : promotionsRef).child(record.id);
        boolean newState = !record.active;

        java.util.Map<String, Object> updates = new java.util.HashMap<>();
        updates.put("isActive", newState);
        updates.put("status", newState ? "Active" : "Inactive");
        updates.put("updatedAt", System.currentTimeMillis());

        ref.updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    toast(newState ? "Listing activated." : "Listing deactivated.");
                    logMarketplaceAction(
                            newState ? "Listing activated" : "Listing deactivated",
                            record.title
                    );
                })
                .addOnFailureListener(error ->
                        toast("Status update failed: " + error.getMessage()));
    }

    // ---------------- DELETE ----------------

    private void confirmDelete(Record record, boolean isShop) {
        new AlertDialog.Builder(this)
                .setTitle("Delete listing?")
                .setMessage("Are you sure you want to permanently delete \"" + record.title + "\"?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    DatabaseReference ref = (isShop ? shopsRef : promotionsRef).child(record.id);

                    ref.removeValue()
                            .addOnSuccessListener(unused -> {
                                toast("Listing deleted.");
                                logMarketplaceAction("Listing deleted", record.title);
                            })
                            .addOnFailureListener(error ->
                                    toast("Delete failed: " + error.getMessage()));
                })
                .show();
    }

    // ---------------- FORM HELPERS ----------------

    private LinearLayout createForm() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(10), dp(20), dp(10));
        return form;
    }

    private ScrollView wrapForm(LinearLayout form) {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        scroll.addView(form);
        return scroll;
    }

    private EditText addField(LinearLayout parent, String hint, String initial) {
        EditText input = new EditText(this);
        input.setSingleLine(false);
        input.setTextSize(14);
        input.setHint(hint);
        input.setText(initial);
        input.setPadding(dp(10), dp(9), dp(10), dp(9));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, dp(4), 0, dp(7));
        input.setLayoutParams(params);

        parent.addView(input);
        return input;
    }

    private String field(EditText input) {
        return input.getText().toString().trim();
    }

    private String value(DataSnapshot data, String... fields) {
        if (data == null) return "";

        for (String key : fields) {
            String result = data.child(key).getValue(String.class);
            if (result != null && !result.trim().isEmpty()) return result;
        }

        return "";
    }

    private String text(DataSnapshot data, String... fields) {
        for (String key : fields) {
            Object result = data.child(key).getValue();
            if (result != null && !String.valueOf(result).trim().isEmpty()) {
                return String.valueOf(result);
            }
        }
        return "";
    }

    // ---------------- ADMIN ACTIVITY LOG ----------------

    private void logMarketplaceAction(String title, String description) {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;

        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        DatabaseReference logRef = FirebaseDatabase.getInstance()
                .getReference("ActivityLogs")
                .child(uid)
                .push();

        java.util.Map<String, Object> log = new java.util.HashMap<>();
        log.put("title", title);
        log.put("description", description);
        log.put("type", "Marketplace");
        log.put("timestamp", System.currentTimeMillis());

        logRef.setValue(log);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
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

    private static class Record {
        String id;
        String title = "";
        String description = "";
        boolean active;
        DataSnapshot data;
    }
}