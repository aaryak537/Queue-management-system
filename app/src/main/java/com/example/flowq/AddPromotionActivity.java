package com.example.flowq;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AddPromotionActivity extends AppCompatActivity {

    private static final String TAG = "AddPromotionActivity";

    private EditText etTitle, etDescription, etOffer, etCategory;
    private EditText etStartDate, etEndDate;

    private Spinner spinnerShop;
    private Button btnSavePromotion;
    private TextView tvPromotionMessage;

    private FirebaseAuth auth;
    private DatabaseReference database;
    private DatabaseReference promotionsRef;
    private DatabaseReference shopsRef;

    private String adminUid;

    private boolean isSaving = false;
    private boolean isAdminVerified = false;
    private boolean isShopLoading = false;

    private final ArrayList<String> shopNames = new ArrayList<>();
    private final ArrayList<String> shopIds = new ArrayList<>();

    private ArrayAdapter<String> shopAdapter;

    private final SimpleDateFormat dateFormat =
            new SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_promotion);

        initializeViews();

        auth = FirebaseAuth.getInstance();
        database = FirebaseDatabase.getInstance().getReference();

        promotionsRef = database.child("Promotions");
        shopsRef = database.child("Shops");

        // Allow normal keyboard input for dates
        etStartDate.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT |
                        android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );

        etEndDate.setInputType(
                android.text.InputType.TYPE_CLASS_TEXT |
                        android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        );

        dateFormat.setLenient(false);

        ImageButton btnBack = findViewById(R.id.btnBack);

        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });

        btnSavePromotion.setEnabled(false);

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showMessage("Please log in again.", true);
            return;
        }

        adminUid = user.getUid();

        btnSavePromotion.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                validateAndSavePromotion();
            }
        });

        initializeShopSpinner();
        verifyAdmin();
    }

    private void initializeViews() {

        etTitle = findViewById(R.id.etPromotionTitle);
        etDescription = findViewById(R.id.etPromotionDescription);
        etOffer = findViewById(R.id.etPromotionOffer);
        etCategory = findViewById(R.id.etPromotionCategory);

        etStartDate = findViewById(R.id.etPromotionStartDate);
        etEndDate = findViewById(R.id.etPromotionEndDate);

        spinnerShop = findViewById(R.id.spinnerPromotionShop);

        btnSavePromotion = findViewById(R.id.btnSavePromotion);
        tvPromotionMessage = findViewById(R.id.tvPromotionMessage);

        if (etTitle == null || etDescription == null ||
                etOffer == null || etCategory == null ||
                etStartDate == null || etEndDate == null ||
                spinnerShop == null || btnSavePromotion == null ||
                tvPromotionMessage == null) {

            throw new IllegalStateException(
                    "One or more Add Promotion XML view IDs are missing."
            );
        }
    }

    // ADMIN VERIFICATION

    private void verifyAdmin() {

        if (adminUid == null) {
            showMessage("User authentication is missing.", true);
            return;
        }

        database.child("Admin")
                .child(adminUid)
                .child("active")
                .get()
                .addOnCompleteListener(task -> {

                    if (isFinishing() || isDestroyed()) return;

                    if (!task.isSuccessful()) {

                        isAdminVerified = false;
                        btnSavePromotion.setEnabled(false);

                        Exception error = task.getException();

                        Log.e(TAG, "Admin verification failed", error);

                        showMessage(
                                "Admin verification failed: " +
                                        (error != null ? error.getMessage() : "Unknown error"),
                                true
                        );
                        return;
                    }

                    Boolean active = task.getResult().getValue(Boolean.class);

                    if (Boolean.TRUE.equals(active)) {

                        isAdminVerified = true;
                        btnSavePromotion.setEnabled(true);

                        showMessage(
                                "Admin verified. You can create a promotion.",
                                false
                        );

                    } else {

                        isAdminVerified = false;
                        btnSavePromotion.setEnabled(false);

                        showMessage(
                                "Access denied. Active admin account required.",
                                true
                        );
                    }
                });
    }

    // SHOP SPINNER

    private void initializeShopSpinner() {

        shopNames.clear();
        shopIds.clear();

        shopNames.add("General Promotion (No specific shop)");
        shopIds.add("");

        shopAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_spinner_item,
                shopNames
        );

        shopAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item
        );

        spinnerShop.setAdapter(shopAdapter);

        isShopLoading = true;

        shopsRef.addListenerForSingleValueEvent(new ValueEventListener() {

            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {

                if (isFinishing() || isDestroyed()) return;

                shopNames.clear();
                shopIds.clear();

                shopNames.add("General Promotion (No specific shop)");
                shopIds.add("");

                for (DataSnapshot shopSnapshot : snapshot.getChildren()) {

                    String shopId = shopSnapshot.getKey();

                    Boolean active = shopSnapshot.child("isActive")
                            .getValue(Boolean.class);

                    String status = shopSnapshot.child("status")
                            .getValue(String.class);

                    boolean available =
                            Boolean.TRUE.equals(active) ||
                                    "active".equalsIgnoreCase(status) ||
                                    "open".equalsIgnoreCase(status) ||
                                    "available".equalsIgnoreCase(status);

                    if (!available) continue;

                    String shopName = shopSnapshot.child("shopName")
                            .getValue(String.class);

                    if (TextUtils.isEmpty(shopName)) {
                        shopName = shopSnapshot.child("name")
                                .getValue(String.class);
                    }

                    if (TextUtils.isEmpty(shopName)) {
                        shopName = shopSnapshot.child("title")
                                .getValue(String.class);
                    }

                    if (!TextUtils.isEmpty(shopId) &&
                            !TextUtils.isEmpty(shopName)) {

                        shopIds.add(shopId);
                        shopNames.add(shopName);
                    }
                }

                shopAdapter.notifyDataSetChanged();

                isShopLoading = false;

                if (shopNames.size() == 1) {
                    showMessage(
                            "No active shops found. You can create a general promotion.",
                            false
                    );
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {

                isShopLoading = false;

                Log.e(TAG, "Shop loading failed: " + error.getMessage());

                showMessage(
                        "Unable to load shops: " + error.getMessage(),
                        true
                );
            }
        });
    }

    // DATE VALIDATION

    private Date parseDate(String value) {

        if (TextUtils.isEmpty(value)) {
            return null;
        }

        try {
            return dateFormat.parse(value.trim());
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isValidDate(String value) {

        if (TextUtils.isEmpty(value)) {
            return true;
        }

        return parseDate(value) != null;
    }

    // VALIDATE AND SAVE

    private void validateAndSavePromotion() {

        if (isSaving) return;

        if (!isAdminVerified) {
            showMessage("Admin verification is required.", true);
            return;
        }

        if (isShopLoading) {
            showMessage("Please wait. Loading shops...", true);
            return;
        }

        String title = etTitle.getText().toString().trim();
        String description = etDescription.getText().toString().trim();
        String offer = etOffer.getText().toString().trim();
        String category = etCategory.getText().toString().trim();
        String startDate = etStartDate.getText().toString().trim();
        String endDate = etEndDate.getText().toString().trim();

        if (TextUtils.isEmpty(title)) {
            etTitle.setError("Enter promotion title");
            etTitle.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(description)) {
            etDescription.setError("Enter promotion description");
            etDescription.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(offer)) {
            etOffer.setError("Enter offer details");
            etOffer.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(category)) {
            etCategory.setError("Enter promotion category");
            etCategory.requestFocus();
            return;
        }

        if (!isValidDate(startDate)) {
            etStartDate.setError("Use format: 23 Dec 2026");
            etStartDate.requestFocus();
            return;
        }

        if (!isValidDate(endDate)) {
            etEndDate.setError("Use format: 23 Dec 2026");
            etEndDate.requestFocus();
            return;
        }

        Date start = parseDate(startDate);
        Date end = parseDate(endDate);

        if (start != null && end != null && end.before(start)) {
            etEndDate.setError("End date must be after start date");
            etEndDate.requestFocus();
            return;
        }

        int selectedPosition = spinnerShop.getSelectedItemPosition();

        if (selectedPosition < 0 || selectedPosition >= shopIds.size()) {
            showMessage("Please select a valid shop.", true);
            return;
        }

        String selectedShopId = shopIds.get(selectedPosition);

        savePromotion(
                title,
                description,
                offer,
                category,
                selectedShopId,
                startDate,
                endDate
        );
    }

    // SAVE PROMOTION TO FIREBASE

    private void savePromotion(
            String title,
            String description,
            String offer,
            String category,
            String shopId,
            String startDate,
            String endDate
    ) {

        final String promotionId = promotionsRef.push().getKey();

        if (promotionId == null) {
            showMessage("Could not generate promotion ID.", true);
            return;
        }

        isSaving = true;

        btnSavePromotion.setEnabled(false);
        btnSavePromotion.setText("Saving...");

        long currentTime = System.currentTimeMillis();

        Map<String, Object> promotion = new HashMap<>();

        promotion.put("promotionId", promotionId);
        promotion.put("title", title);
        promotion.put("promotionName", title);
        promotion.put("description", description);
        promotion.put("offer", offer);
        promotion.put("category", category);
        promotion.put("shopId", shopId);
        promotion.put("startDate", startDate);
        promotion.put("endDate", endDate);
        promotion.put("isActive", true);
        promotion.put("status", "Active");
        promotion.put("createdBy", adminUid);
        promotion.put("createdAt", currentTime);
        promotion.put("updatedAt", currentTime);

        promotionsRef.child(promotionId)
                .setValue(promotion)
                .addOnCompleteListener(task -> {

                    if (isFinishing() || isDestroyed()) return;

                    isSaving = false;

                    if (task.isSuccessful()) {

                        Log.d(TAG, "Promotion saved: " + promotionId);

                        setResult(RESULT_OK);
                        finish();

                    } else {

                        btnSavePromotion.setEnabled(isAdminVerified);
                        btnSavePromotion.setText("Save Promotion");

                        Exception error = task.getException();

                        Log.e(TAG, "Promotion save failed", error);

                        showMessage(
                                "Failed to create promotion: " +
                                        (error != null ? error.getMessage() :
                                                "Unknown database error"),
                                true
                        );
                    }
                });
    }

    // MESSAGE

    private void showMessage(String message, boolean isError) {

        if (tvPromotionMessage == null) return;

        tvPromotionMessage.setText(message);

        tvPromotionMessage.setTextColor(
                isError ? 0xFFD32F2F : 0xFF16856B
        );
    }
}