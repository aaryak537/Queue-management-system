package com.example.flowq;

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

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MarketplaceActivity extends AppCompatActivity {

    private TextView tvShopCount;
    private TextView tvPromotionCount;
    private TextView tvShopEmpty;
    private TextView tvPromotionEmpty;

    private LinearLayout layoutShopList;
    private LinearLayout layoutPromotionList;

    private DatabaseReference shopsRef;
    private DatabaseReference promotionsRef;
    private DatabaseReference adminRef;
    private DatabaseReference activityLogsRef;

    private ValueEventListener shopsListener;
    private ValueEventListener promotionsListener;

    private final List<Record> shops = new ArrayList<Record>();
    private final List<Record> promotions =
            new ArrayList<Record>();

    private final int PURPLE = 0xFF6138D8;
    private final int NAVY = 0xFF17136F;
    private final int SECONDARY = 0xFF77718F;
    private final int RED = 0xFFD34242;
    private final int GREEN = 0xFF238C55;

    private boolean adminVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_marketplace);

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            finish();
            return;
        }

        DatabaseReference root =
                FirebaseDatabase.getInstance().getReference();

        shopsRef = root.child("Shops");
        promotionsRef = root.child("Promotions");

        adminRef = root.child("Admin").child(user.getUid());

        activityLogsRef = root.child("ActivityLogs")
                .child(user.getUid());

        initializeViews();
        verifyAdminAndLoad();
    }

    private void initializeViews() {

        tvShopCount = findViewById(R.id.tvShopCount);
        tvPromotionCount = findViewById(R.id.tvPromotionCount);

        tvShopEmpty = findViewById(R.id.tvShopEmpty);
        tvPromotionEmpty = findViewById(R.id.tvPromotionEmpty);

        layoutShopList = findViewById(R.id.layoutShopList);
        layoutPromotionList =
                findViewById(R.id.layoutPromotionList);

        findViewById(R.id.btnAddShop).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showShopDialog(null);
                    }
                }
        );

        findViewById(R.id.btnAddPromotion).setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showPromotionDialog(null);
                    }
                }
        );
    }

    private void verifyAdminAndLoad() {

        adminRef.child("active").get()
                .addOnSuccessListener(
                        new com.google.android.gms.tasks.OnSuccessListener<DataSnapshot>() {
                            @Override
                            public void onSuccess(DataSnapshot snapshot) {

                                Boolean active =
                                        snapshot.getValue(Boolean.class);

                                if (active == null || !active) {
                                    toast("Admin access is not active.");
                                    finish();
                                    return;
                                }

                                adminVerified = true;
                                loadShops();
                                loadPromotions();
                            }
                        }
                )
                .addOnFailureListener(
                        new com.google.android.gms.tasks.OnFailureListener() {
                            @Override
                            public void onFailure(
                                    @NonNull Exception error) {

                                toast("Unable to verify admin access.");
                            }
                        }
                );
    }

    private void loadShops() {

        if (shopsListener != null) {
            shopsRef.removeEventListener(shopsListener);
        }

        shopsListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                shops.clear();

                for (DataSnapshot item : snapshot.getChildren()) {

                    Record record = new Record();

                    record.id = item.getKey();
                    record.title = text(
                            item,
                            "shopName",
                            "name",
                            "title"
                    );

                    record.description = text(
                            item,
                            "description",
                            "details",
                            "about"
                    );

                    record.active = getActive(item);
                    record.data = item;

                    shops.add(record);
                }

                renderRecords();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                toast("Unable to load shops: " +
                        error.getMessage());
            }
        };

        shopsRef.addValueEventListener(shopsListener);
    }

    private void loadPromotions() {

        if (promotionsListener != null) {
            promotionsRef.removeEventListener(
                    promotionsListener
            );
        }

        promotionsListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                promotions.clear();

                for (DataSnapshot item : snapshot.getChildren()) {

                    Record record = new Record();

                    record.id = item.getKey();

                    record.title = text(
                            item,
                            "title",
                            "promotionName",
                            "name"
                    );

                    record.description = text(
                            item,
                            "offer",
                            "description",
                            "details"
                    );

                    record.active = getActive(item);
                    record.data = item;

                    promotions.add(record);
                }

                renderRecords();
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                toast("Unable to load promotions: " +
                        error.getMessage());
            }
        };

        promotionsRef.addValueEventListener(
                promotionsListener
        );
    }

    private boolean getActive(DataSnapshot item) {

        Boolean active =
                item.child("isActive").getValue(Boolean.class);

        if (active != null) {
            return active;
        }

        String status = text(item, "status");

        return !"inactive".equalsIgnoreCase(status)
                && !"paused".equalsIgnoreCase(status);
    }

    private void renderRecords() {

        layoutShopList.removeAllViews();
        layoutPromotionList.removeAllViews();

        tvShopCount.setText(String.valueOf(shops.size()));
        tvPromotionCount.setText(
                String.valueOf(promotions.size())
        );

        tvShopEmpty.setVisibility(
                shops.isEmpty() ? View.VISIBLE : View.GONE
        );

        tvPromotionEmpty.setVisibility(
                promotions.isEmpty() ? View.VISIBLE : View.GONE
        );

        if (shops.isEmpty()) {
            layoutShopList.addView(tvShopEmpty);
        } else {
            for (Record shop : shops) {
                addRecordCard(layoutShopList, shop, true);
            }
        }

        if (promotions.isEmpty()) {
            layoutPromotionList.addView(tvPromotionEmpty);
        } else {
            for (Record promotion : promotions) {
                addRecordCard(
                        layoutPromotionList,
                        promotion,
                        false
                );
            }
        }
    }

    private void addRecordCard(
            LinearLayout parent,
            final Record record,
            final boolean isShop) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(15), dp(14), dp(15), dp(14));

        GradientDrawable background = new GradientDrawable();
        background.setColor(0xFFF9F8FF);
        background.setCornerRadius(dp(14));

        card.setBackground(background);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(cardParams);

        TextView title = new TextView(this);

        title.setText(
                record.title.isEmpty()
                        ? "Untitled listing"
                        : record.title
        );

        title.setTextColor(NAVY);
        title.setTextSize(15);
        title.setTypeface(null, Typeface.BOLD);

        TextView description = new TextView(this);

        description.setText(
                record.description.isEmpty()
                        ? "No description provided"
                        : record.description
        );

        description.setTextColor(SECONDARY);
        description.setTextSize(12);
        description.setPadding(0, dp(5), 0, dp(7));

        TextView status = new TextView(this);

        status.setText(
                record.active ? "● Active" : "● Inactive"
        );

        status.setTextColor(
                record.active ? GREEN : 0xFFD98225
        );

        status.setTextSize(12);
        status.setTypeface(null, Typeface.BOLD);

        LinearLayout actions = new LinearLayout(this);

        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);
        actions.setPadding(0, dp(10), 0, 0);

        TextView edit = actionText("Edit", PURPLE);

        TextView toggle = actionText(
                record.active ? "Deactivate" : "Activate",
                NAVY
        );

        TextView delete = actionText("Delete", RED);

        actions.addView(edit);
        actions.addView(toggle);
        actions.addView(delete);

        edit.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {

                        if (isShop) {
                            showShopDialog(record);
                        } else {
                            showPromotionDialog(record);
                        }
                    }
                }
        );

        toggle.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        toggleRecord(record, isShop);
                    }
                }
        );

        delete.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        confirmDelete(record, isShop);
                    }
                }
        );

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

        view.setPadding(
                dp(9),
                dp(7),
                dp(9),
                dp(7)
        );

        view.setClickable(true);
        view.setFocusable(true);

        return view;
    }

    // SHOP FORM

    private void showShopDialog(final Record existing) {

        final boolean editing = existing != null;

        final DataSnapshot data =
                editing ? existing.data : null;

        LinearLayout form = createForm();

        final EditText name = addField(
                form,
                "Shop name *",
                value(data, "shopName", "name")
        );

        final EditText category = addField(
                form,
                "Category *",
                value(data, "category", "type")
        );

        final EditText description = addField(
                form,
                "Description *",
                value(data, "description", "details")
        );

        final EditText address = addField(
                form,
                "Address / Location *",
                value(data, "address", "location")
        );

        final EditText phone = addField(
                form,
                "Phone number",
                value(data, "phone", "phoneNumber")
        );

        phone.setInputType(InputType.TYPE_CLASS_PHONE);

        final EditText hours = addField(
                form,
                "Opening hours",
                value(data, "openingHours", "timings")
        );

        final EditText image = addField(
                form,
                "Image URL (optional)",
                value(data, "imageUrl", "shopImage")
        );

        new AlertDialog.Builder(this)
                .setTitle(editing ? "Edit Shop" : "Add Shop")
                .setView(wrapForm(form))
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        editing ? "Save Changes" : "Add Shop",
                        null
                )
                .create();

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(editing ? "Edit Shop" : "Add Shop")
                .setView(wrapForm(form))
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        editing ? "Save Changes" : "Add Shop",
                        null
                )
                .create();

        dialog.setOnShowListener(
                new android.content.DialogInterface.OnShowListener() {
                    @Override
                    public void onShow(
                            android.content.DialogInterface dialogInterface) {

                        dialog.getButton(
                                AlertDialog.BUTTON_POSITIVE
                        ).setOnClickListener(
                                new View.OnClickListener() {
                                    @Override
                                    public void onClick(View view) {

                                        String shopName = field(name);
                                        String shopCategory = field(category);
                                        String shopDescription = field(description);
                                        String shopAddress = field(address);

                                        if (shopName.isEmpty()
                                                || shopCategory.isEmpty()
                                                || shopDescription.isEmpty()
                                                || shopAddress.isEmpty()) {

                                            toast("Complete all required shop fields.");
                                            return;
                                        }

                                        saveShop(
                                                existing,
                                                editing,
                                                shopName,
                                                shopCategory,
                                                shopDescription,
                                                shopAddress,
                                                field(phone),
                                                field(hours),
                                                field(image)
                                        );

                                        dialog.dismiss();
                                    }
                                }
                        );
                    }
                }
        );

        dialog.show();
    }

    private void saveShop(
            Record existing,
            boolean editing,
            String shopName,
            String category,
            String description,
            String address,
            String phone,
            String hours,
            String image) {

        String id = editing
                ? existing.id
                : shopsRef.push().getKey();

        if (id == null) {
            toast("Unable to create shop ID.");
            return;
        }

        long now = System.currentTimeMillis();

        boolean active = editing
                ? existing.active
                : true;

        Map<String, Object> values =
                new HashMap<String, Object>();

        values.put("shopName", shopName);
        values.put("category", category);
        values.put("description", description);
        values.put("address", address);
        values.put("phone", phone);
        values.put("openingHours", hours);
        values.put("imageUrl", image);
        values.put("isActive", active);
        values.put("status", active ? "Active" : "Inactive");
        values.put("updatedAt", now);

        if (!editing) {
            values.put("createdAt", now);
        }

        shopsRef.child(id).updateChildren(values)
                .addOnSuccessListener(
                        new com.google.android.gms.tasks.OnSuccessListener<Void>() {
                            @Override
                            public void onSuccess(Void unused) {

                                toast(editing
                                        ? "Shop updated."
                                        : "Shop added.");

                                logMarketplaceAction(
                                        editing
                                                ? "Shop updated"
                                                : "Shop added",
                                        shopName
                                );
                            }
                        }
                )
                .addOnFailureListener(
                        new com.google.android.gms.tasks.OnFailureListener() {
                            @Override
                            public void onFailure(
                                    @NonNull Exception error) {

                                toast("Shop save failed: " +
                                        error.getMessage());
                            }
                        }
                );
    }

    // PROMOTION FORM

    private void showPromotionDialog(final Record existing) {

        final boolean editing = existing != null;

        final DataSnapshot data =
                editing ? existing.data : null;

        LinearLayout form = createForm();

        final EditText title = addField(
                form,
                "Promotion title *",
                value(data, "title", "promotionName")
        );

        final EditText description = addField(
                form,
                "Description *",
                value(data, "description", "details")
        );

        final EditText offer = addField(
                form,
                "Offer * (example: 10% off)",
                value(data, "offer")
        );

        final EditText category = addField(
                form,
                "Category",
                value(data, "category")
        );

        final EditText shopId = addField(
                form,
                "Shop ID (optional)",
                value(data, "shopId")
        );

        final EditText startDate = addField(
                form,
                "Start date (YYYY-MM-DD)",
                value(data, "startDate")
        );

        final EditText endDate = addField(
                form,
                "End date (YYYY-MM-DD)",
                value(data, "endDate")
        );

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(editing
                        ? "Edit Promotion"
                        : "Create Promotion")
                .setView(wrapForm(form))
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        editing ? "Save Changes" : "Create",
                        null
                )
                .create();

        dialog.setOnShowListener(
                new android.content.DialogInterface.OnShowListener() {
                    @Override
                    public void onShow(
                            android.content.DialogInterface dialogInterface) {

                        dialog.getButton(
                                AlertDialog.BUTTON_POSITIVE
                        ).setOnClickListener(
                                new View.OnClickListener() {
                                    @Override
                                    public void onClick(View view) {

                                        String promotionTitle = field(title);
                                        String promotionDescription = field(description);
                                        String promotionOffer = field(offer);

                                        if (promotionTitle.isEmpty()
                                                || promotionDescription.isEmpty()
                                                || promotionOffer.isEmpty()) {

                                            toast("Enter title, description and offer.");
                                            return;
                                        }

                                        savePromotion(
                                                existing,
                                                editing,
                                                promotionTitle,
                                                promotionDescription,
                                                promotionOffer,
                                                field(category),
                                                field(shopId),
                                                field(startDate),
                                                field(endDate)
                                        );

                                        dialog.dismiss();
                                    }
                                }
                        );
                    }
                }
        );

        dialog.show();
    }

    private void savePromotion(
            Record existing,
            boolean editing,
            String title,
            String description,
            String offer,
            String category,
            String shopId,
            String startDate,
            String endDate) {

        String id = editing
                ? existing.id
                : promotionsRef.push().getKey();

        if (id == null) {
            toast("Unable to create promotion ID.");
            return;
        }

        long now = System.currentTimeMillis();

        boolean active = editing
                ? existing.active
                : true;

        Map<String, Object> values =
                new HashMap<String, Object>();

        values.put("title", title);
        values.put("description", description);
        values.put("offer", offer);
        values.put("category", category);
        values.put("shopId", shopId);
        values.put("startDate", startDate);
        values.put("endDate", endDate);
        values.put("isActive", active);
        values.put("status", active ? "Active" : "Inactive");
        values.put("updatedAt", now);

        if (!editing) {
            values.put("createdAt", now);
        }

        promotionsRef.child(id).updateChildren(values)
                .addOnSuccessListener(
                        new com.google.android.gms.tasks.OnSuccessListener<Void>() {
                            @Override
                            public void onSuccess(Void unused) {

                                toast(editing
                                        ? "Promotion updated."
                                        : "Promotion created.");

                                logMarketplaceAction(
                                        editing
                                                ? "Promotion updated"
                                                : "Promotion created",
                                        title
                                );
                            }
                        }
                )
                .addOnFailureListener(
                        new com.google.android.gms.tasks.OnFailureListener() {
                            @Override
                            public void onFailure(
                                    @NonNull Exception error) {

                                toast("Promotion save failed: " +
                                        error.getMessage());
                            }
                        }
                );
    }

    // ACTIVATE / DEACTIVATE

    private void toggleRecord(
            final Record record,
            boolean isShop) {

        DatabaseReference ref = isShop
                ? shopsRef.child(record.id)
                : promotionsRef.child(record.id);

        final boolean newState = !record.active;

        Map<String, Object> updates =
                new HashMap<String, Object>();

        updates.put("isActive", newState);
        updates.put(
                "status",
                newState ? "Active" : "Inactive"
        );

        updates.put("updatedAt", System.currentTimeMillis());

        ref.updateChildren(updates)
                .addOnSuccessListener(
                        new com.google.android.gms.tasks.OnSuccessListener<Void>() {
                            @Override
                            public void onSuccess(Void unused) {

                                toast(newState
                                        ? "Listing activated."
                                        : "Listing deactivated.");

                                logMarketplaceAction(
                                        newState
                                                ? "Listing activated"
                                                : "Listing deactivated",
                                        record.title
                                );
                            }
                        }
                )
                .addOnFailureListener(
                        new com.google.android.gms.tasks.OnFailureListener() {
                            @Override
                            public void onFailure(
                                    @NonNull Exception error) {

                                toast("Status update failed: " +
                                        error.getMessage());
                            }
                        }
                );
    }

    // DELETE

    private void confirmDelete(
            final Record record,
            final boolean isShop) {

        new AlertDialog.Builder(this)
                .setTitle("Delete listing?")
                .setMessage(
                        "Permanently delete \"" +
                                record.title + "\"?"
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Delete",
                        new android.content.DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(
                                    android.content.DialogInterface dialog,
                                    int which) {

                                DatabaseReference ref = isShop
                                        ? shopsRef.child(record.id)
                                        : promotionsRef.child(record.id);

                                ref.removeValue()
                                        .addOnSuccessListener(
                                                new com.google.android.gms.tasks.OnSuccessListener<Void>() {
                                                    @Override
                                                    public void onSuccess(Void unused) {

                                                        toast("Listing deleted.");

                                                        logMarketplaceAction(
                                                                "Listing deleted",
                                                                record.title
                                                        );
                                                    }
                                                }
                                        )
                                        .addOnFailureListener(
                                                new com.google.android.gms.tasks.OnFailureListener() {
                                                    @Override
                                                    public void onFailure(
                                                            @NonNull Exception error) {

                                                        toast("Delete failed: " +
                                                                error.getMessage());
                                                    }
                                                }
                                        );
                            }
                        }
                )
                .show();
    }

    // FORM HELPERS

    private LinearLayout createForm() {

        LinearLayout form = new LinearLayout(this);

        form.setOrientation(LinearLayout.VERTICAL);

        form.setPadding(
                dp(20),
                dp(10),
                dp(20),
                dp(10)
        );

        return form;
    }

    private ScrollView wrapForm(LinearLayout form) {

        ScrollView scroll = new ScrollView(this);

        scroll.setFillViewport(false);
        scroll.addView(form);

        return scroll;
    }

    private EditText addField(
            LinearLayout parent,
            String hint,
            String initial) {

        EditText input = new EditText(this);

        input.setSingleLine(false);
        input.setTextSize(14);
        input.setHint(hint);
        input.setText(initial);
        input.setPadding(
                dp(10),
                dp(9),
                dp(10),
                dp(9)
        );

        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(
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

    private String value(
            DataSnapshot data,
            String... fields) {

        if (data == null) {
            return "";
        }

        for (String key : fields) {

            String result =
                    data.child(key).getValue(String.class);

            if (result != null &&
                    !result.trim().isEmpty()) {
                return result;
            }
        }

        return "";
    }

    private String text(
            DataSnapshot data,
            String... fields) {

        for (String key : fields) {

            Object result = data.child(key).getValue();

            if (result != null &&
                    !String.valueOf(result).trim().isEmpty()) {

                return String.valueOf(result);
            }
        }

        return "";
    }

    // ADMIN ACTIVITY LOG

    private void logMarketplaceAction(
            String title,
            String description) {

        FirebaseUser user =
                FirebaseAuth.getInstance().getCurrentUser();

        if (user == null) {
            return;
        }

        DatabaseReference logRef =
                activityLogsRef.push();

        Map<String, Object> log =
                new HashMap<String, Object>();

        log.put("title", title);
        log.put("description", description);
        log.put("type", "Marketplace");
        log.put("timestamp", System.currentTimeMillis());

        logRef.setValue(log);
    }

    private int dp(int value) {

        return (int) (
                value *
                        getResources()
                                .getDisplayMetrics()
                                .density
        );
    }

    private void toast(String message) {

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();

        if (shopsRef != null && shopsListener != null) {
            shopsRef.removeEventListener(shopsListener);
        }

        if (promotionsRef != null &&
                promotionsListener != null) {

            promotionsRef.removeEventListener(
                    promotionsListener
            );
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