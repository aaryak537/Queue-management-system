package com.example.flowq;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class AddShopActivity extends AppCompatActivity {

    private EditText etShopName, etShopCategory, etShopDescription;
    private EditText etShopAddress, etShopPhone, etShopHours, etShopImageUrl;
    private Button btnSaveShop;
    private TextView tvShopMessage;

    private FirebaseAuth auth;
    private DatabaseReference database;
    private DatabaseReference shopsRef;
    private String adminUid;

    private boolean isSaving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_add_shop);

        auth = FirebaseAuth.getInstance();
        database = FirebaseDatabase.getInstance().getReference();
        shopsRef = database.child("Shops");

        initializeViews();

        ImageButton btnBack = findViewById(R.id.btnBack);
        btnBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });

        FirebaseUser user = auth.getCurrentUser();

        if (user == null) {
            showMessage("Please log in again.", true);
            btnSaveShop.setEnabled(false);
            return;
        }

        adminUid = user.getUid();
        btnSaveShop.setEnabled(false);
        verifyAdmin();

        btnSaveShop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                validateAndSaveShop();
            }
        });
    }

    private void initializeViews() {
        etShopName = findViewById(R.id.etShopName);
        etShopCategory = findViewById(R.id.etShopCategory);
        etShopDescription = findViewById(R.id.etShopDescription);
        etShopAddress = findViewById(R.id.etShopAddress);
        etShopPhone = findViewById(R.id.etShopPhone);
        etShopHours = findViewById(R.id.etShopHours);
        etShopImageUrl = findViewById(R.id.etShopImageUrl);

        btnSaveShop = findViewById(R.id.btnSaveShop);
        tvShopMessage = findViewById(R.id.tvShopMessage);
    }

    private void verifyAdmin() {
        database.child("Admin").child(adminUid)
                .child("active")
                .get()
                .addOnSuccessListener(new OnSuccessListener<DataSnapshot>() {
                    @Override
                    public void onSuccess(DataSnapshot snapshot) {
                        if (Boolean.TRUE.equals(snapshot.getValue(Boolean.class))) {
                            btnSaveShop.setEnabled(true);
                        } else {
                            showMessage("Access denied. Active admin account required.", true);
                            btnSaveShop.setEnabled(false);
                        }
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        showMessage("Unable to verify admin: " + e.getMessage(), true);
                        btnSaveShop.setEnabled(false);
                    }
                });
    }

    private void validateAndSaveShop() {
        if (isSaving) {
            return;
        }

        final String shopName = etShopName.getText().toString().trim();
        final String category = etShopCategory.getText().toString().trim();
        final String description = etShopDescription.getText().toString().trim();
        final String address = etShopAddress.getText().toString().trim();
        final String phone = etShopPhone.getText().toString().trim();
        final String openingHours = etShopHours.getText().toString().trim();
        final String imageUrl = etShopImageUrl.getText().toString().trim();

        if (TextUtils.isEmpty(shopName)) {
            etShopName.setError("Enter shop name");
            etShopName.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(category)) {
            etShopCategory.setError("Enter category");
            etShopCategory.requestFocus();
            return;
        }

        if (TextUtils.isEmpty(address)) {
            etShopAddress.setError("Enter shop address");
            etShopAddress.requestFocus();
            return;
        }

        if (!TextUtils.isEmpty(phone) && phone.length() < 7) {
            etShopPhone.setError("Enter a valid contact number");
            etShopPhone.requestFocus();
            return;
        }

        saveShop(shopName, category, description, address,
                phone, openingHours, imageUrl);
    }

    private void saveShop(String shopName, String category,
                          String description, String address,
                          String phone, String openingHours,
                          String imageUrl) {

        final String shopId = shopsRef.push().getKey();

        if (shopId == null) {
            showMessage("Could not create shop ID. Try again.", true);
            return;
        }

        isSaving = true;
        btnSaveShop.setEnabled(false);
        btnSaveShop.setText("Saving...");

        long currentTime = System.currentTimeMillis();

        Map<String, Object> shop = new HashMap<>();
        shop.put("shopId", shopId);
        shop.put("shopName", shopName);
        shop.put("name", shopName);
        shop.put("category", category);
        shop.put("description", description);
        shop.put("address", address);
        shop.put("phone", phone);
        shop.put("openingHours", openingHours);
        shop.put("imageUrl", imageUrl);
        shop.put("isActive", true);
        shop.put("status", "Active");
        shop.put("createdBy", adminUid);
        shop.put("createdAt", currentTime);
        shop.put("updatedAt", currentTime);

        shopsRef.child(shopId).setValue(shop)
                .addOnSuccessListener(new OnSuccessListener<Void>() {
                    @Override
                    public void onSuccess(Void unused) {
                        showMessage("Shop added successfully!", false);
                        setResult(RESULT_OK);
                        finish();
                    }
                })
                .addOnFailureListener(new OnFailureListener() {
                    @Override
                    public void onFailure(@NonNull Exception e) {
                        isSaving = false;
                        btnSaveShop.setEnabled(true);
                        btnSaveShop.setText("Save Shop");
                        showMessage("Failed to save shop: " + e.getMessage(), true);
                    }
                });
    }

    private void showMessage(String message, boolean isError) {
        tvShopMessage.setText(message);
        tvShopMessage.setTextColor(
                isError ? 0xFFD32F2F : 0xFF16856B
        );
    }
}