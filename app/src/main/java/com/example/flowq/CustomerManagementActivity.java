package com.example.flowq;

import android.app.AlertDialog;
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
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;

public class CustomerManagementActivity extends AppCompatActivity {

    private EditText etSearchCustomer;

    private TextView tvCustomerTotal;
    private TextView tvCustomerCountDescription;
    private TextView tvVisibleCustomerCount;
    private TextView tvCustomerEmpty;

    private LinearLayout customerListContainer;

    private DatabaseReference usersRef;
    private DatabaseReference adminRef;

    private ValueEventListener usersListener;

    private final ArrayList<CustomerItem> allCustomers =
            new ArrayList<>();

    private boolean dataLoaded = false;
    private boolean adminVerified = false;
    private boolean verificationInProgress = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_management);

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        String uid = FirebaseAuth.getInstance()
                .getCurrentUser()
                .getUid();

        adminRef = FirebaseDatabase.getInstance()
                .getReference("Admin")
                .child(uid);

        usersRef = FirebaseDatabase.getInstance()
                .getReference("Users");

        initializeViews();
        setupSearch();
        showLoading();
    }

    private void initializeViews() {

        etSearchCustomer =
                findViewById(R.id.etSearchCustomer);

        tvCustomerTotal =
                findViewById(R.id.tvCustomerTotal);

        tvCustomerCountDescription =
                findViewById(R.id.tvCustomerCountDescription);

        tvVisibleCustomerCount =
                findViewById(R.id.tvVisibleCustomerCount);

        tvCustomerEmpty =
                findViewById(R.id.tvCustomerEmpty);

        customerListContainer =
                findViewById(R.id.customerListContainer);
    }

    private void showLoading() {

        tvCustomerTotal.setText("—");

        tvCustomerCountDescription.setText(
                "Verifying admin access..."
        );

        tvVisibleCustomerCount.setText("Loading");

        tvCustomerEmpty.setVisibility(View.GONE);
    }

    @Override
    protected void onStart() {
        super.onStart();

        verifyAdminAccess();
    }

    private void verifyAdminAccess() {

        if (verificationInProgress || adminVerified) {
            return;
        }

        if (FirebaseAuth.getInstance().getCurrentUser() == null) {
            finish();
            return;
        }

        verificationInProgress = true;

        adminRef.child("active")
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {

                            @Override
                            public void onDataChange(
                                    @NonNull DataSnapshot snapshot) {

                                verificationInProgress = false;

                                Boolean active =
                                        snapshot.getValue(Boolean.class);

                                if (active != null && active) {

                                    adminVerified = true;

                                    tvCustomerCountDescription.setText(
                                            "Loading customer records..."
                                    );

                                    attachCustomerListener();

                                } else {

                                    Toast.makeText(
                                            CustomerManagementActivity.this,
                                            "Active admin access required.",
                                            Toast.LENGTH_LONG
                                    ).show();

                                    finish();
                                }
                            }

                            @Override
                            public void onCancelled(
                                    @NonNull DatabaseError error) {

                                verificationInProgress = false;

                                Toast.makeText(
                                        CustomerManagementActivity.this,
                                        "Admin verification failed: "
                                                + error.getMessage(),
                                        Toast.LENGTH_LONG
                                ).show();

                                finish();
                            }
                        }
                );
    }

    // --------------------------------------------------
    // FIREBASE CUSTOMER LISTENER
    // --------------------------------------------------

    private void attachCustomerListener() {

        if (!adminVerified || usersRef == null) {
            return;
        }

        detachCustomerListener();

        usersListener = new ValueEventListener() {

            @Override
            public void onDataChange(
                    @NonNull DataSnapshot snapshot) {

                if (isFinishing() || isDestroyed()) {
                    return;
                }

                allCustomers.clear();

                for (DataSnapshot userSnapshot :
                        snapshot.getChildren()) {

                    String role = getStringValue(
                            userSnapshot,
                            "role"
                    );

                    if (role == null
                            || !role.equalsIgnoreCase("Customer")) {
                        continue;
                    }

                    String uid = userSnapshot.getKey();

                    if (uid == null) {
                        continue;
                    }

                    String name = getStringValue(
                            userSnapshot,
                            "name"
                    );

                    String email = getStringValue(
                            userSnapshot,
                            "email"
                    );

                    String phone = getStringValue(
                            userSnapshot,
                            "phone"
                    );

                    String image = getStringValue(
                            userSnapshot,
                            "profileImageUri"
                    );

                    if (name == null || name.trim().isEmpty()) {
                        name = "Customer";
                    }

                    CustomerItem item = new CustomerItem();

                    item.uid = uid;
                    item.name = name;
                    item.email = email == null
                            ? "Not available" : email;
                    item.phone = phone == null
                            ? "Not available" : phone;
                    item.image = image;

                    allCustomers.add(item);
                }

                Collections.sort(
                        allCustomers,
                        new Comparator<CustomerItem>() {
                            @Override
                            public int compare(
                                    CustomerItem first,
                                    CustomerItem second) {

                                return first.name.compareToIgnoreCase(
                                        second.name
                                );
                            }
                        }
                );

                dataLoaded = true;

                tvCustomerTotal.setText(
                        String.valueOf(allCustomers.size())
                );

                tvCustomerCountDescription.setText(
                        allCustomers.size() == 1
                                ? "1 registered customer"
                                : allCustomers.size()
                                + " registered customers"
                );

                filterCustomers(
                        etSearchCustomer.getText().toString()
                );
            }

            @Override
            public void onCancelled(
                    @NonNull DatabaseError error) {

                dataLoaded = false;

                tvCustomerTotal.setText("—");

                tvCustomerCountDescription.setText(
                        "Customer records unavailable"
                );

                tvVisibleCustomerCount.setText("Unavailable");

                tvCustomerEmpty.setText(
                        "Unable to load customers. Check admin access and connection."
                );

                tvCustomerEmpty.setVisibility(View.VISIBLE);

                customerListContainer.removeAllViews();

                Toast.makeText(
                        CustomerManagementActivity.this,
                        "Customer loading failed: "
                                + error.getMessage(),
                        Toast.LENGTH_LONG
                ).show();
            }
        };

        usersRef.addValueEventListener(usersListener);
    }

    private String getStringValue(
            DataSnapshot snapshot,
            String field) {

        Object value = snapshot.child(field).getValue();

        if (value == null) {
            return null;
        }

        return String.valueOf(value);
    }

    // --------------------------------------------------
    // SEARCH
    // --------------------------------------------------

    private void setupSearch() {

        etSearchCustomer.addTextChangedListener(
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

                        filterCustomers(s.toString());
                    }

                    @Override
                    public void afterTextChanged(
                            Editable editable) {
                    }
                }
        );
    }

    private void filterCustomers(String query) {

        if (!dataLoaded) {
            return;
        }

        String search = query == null
                ? ""
                : query.trim().toLowerCase(Locale.ROOT);

        customerListContainer.removeAllViews();

        int visibleCount = 0;

        for (CustomerItem customer : allCustomers) {

            boolean matches =
                    customer.name.toLowerCase(Locale.ROOT)
                            .contains(search)
                            || customer.email.toLowerCase(Locale.ROOT)
                            .contains(search)
                            || customer.phone.toLowerCase(Locale.ROOT)
                            .contains(search);

            if (!matches) {
                continue;
            }

            addCustomerCard(customer);
            visibleCount++;
        }

        tvVisibleCustomerCount.setText(
                visibleCount + (visibleCount == 1
                        ? " result"
                        : " results")
        );

        if (visibleCount == 0) {

            tvCustomerEmpty.setText(
                    allCustomers.isEmpty()
                            ? "No registered customers yet."
                            : "No customers match your search."
            );

            tvCustomerEmpty.setVisibility(View.VISIBLE);

        } else {

            tvCustomerEmpty.setVisibility(View.GONE);
        }
    }

    // --------------------------------------------------
    // CUSTOMER CARD
    // --------------------------------------------------

    private void addCustomerCard(final CustomerItem customer) {

        LinearLayout card = new LinearLayout(this);

        card.setOrientation(LinearLayout.VERTICAL);

        card.setPadding(
                dp(15),
                dp(14),
                dp(15),
                dp(14)
        );

        card.setBackgroundResource(
                R.drawable.bg_outline_button
        );

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        cardParams.bottomMargin = dp(10);

        card.setLayoutParams(cardParams);

        LinearLayout topRow = new LinearLayout(this);

        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView initial = new TextView(this);

        initial.setText(
                customer.name.substring(0, 1)
                        .toUpperCase(Locale.ROOT)
        );

        initial.setTextColor(
                android.graphics.Color.WHITE
        );

        initial.setTextSize(17);

        initial.setGravity(Gravity.CENTER);

        initial.setTypeface(
                null,
                android.graphics.Typeface.BOLD
        );

        initial.setBackgroundResource(
                R.drawable.bg_primary_button
        );

        LinearLayout.LayoutParams initialParams =
                new LinearLayout.LayoutParams(
                        dp(42),
                        dp(42)
                );

        initial.setLayoutParams(initialParams);

        LinearLayout details = new LinearLayout(this);

        details.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams detailsParams =
                new LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1
                );

        detailsParams.setMargins(
                dp(12),
                0,
                0,
                0
        );

        details.setLayoutParams(detailsParams);

        TextView name = new TextView(this);

        name.setText(customer.name);
        name.setTextColor(
                getResources().getColor(R.color.flowq_navy)
        );
        name.setTextSize(15);
        name.setTypeface(
                null,
                android.graphics.Typeface.BOLD
        );

        TextView email = new TextView(this);

        email.setText(customer.email);
        email.setTextColor(
                getResources().getColor(R.color.flowq_secondary)
        );
        email.setTextSize(11);
        email.setMaxLines(1);

        details.addView(name);
        details.addView(email);

        TextView arrow = new TextView(this);

        arrow.setText("›");
        arrow.setTextSize(27);
        arrow.setTextColor(
                getResources().getColor(R.color.flowq_purple)
        );

        topRow.addView(initial);
        topRow.addView(details);
        topRow.addView(arrow);

        card.addView(topRow);

        TextView phone = new TextView(this);

        phone.setText("Phone: " + customer.phone);
        phone.setTextColor(
                getResources().getColor(R.color.flowq_secondary)
        );
        phone.setTextSize(11);

        LinearLayout.LayoutParams phoneParams =
                new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                );

        phoneParams.topMargin = dp(10);

        phone.setLayoutParams(phoneParams);

        card.addView(phone);

        card.setOnClickListener(
                new View.OnClickListener() {
                    @Override
                    public void onClick(View view) {
                        showCustomerDetails(customer);
                    }
                }
        );

        customerListContainer.addView(card);
    }

    // --------------------------------------------------
    // CUSTOMER DETAILS
    // --------------------------------------------------

    private void showCustomerDetails(CustomerItem customer) {

        String details =
                "Name: " + customer.name
                        + "\n\nEmail: " + customer.email
                        + "\n\nPhone: " + customer.phone
                        + "\n\nCustomer ID:\n" + customer.uid;

        new AlertDialog.Builder(this)
                .setTitle("Customer Details")
                .setMessage(details)
                .setPositiveButton("Close", null)
                .show();
    }

    // --------------------------------------------------
    // UTILITIES
    // --------------------------------------------------

    private int dp(int value) {

        return (int) (
                value * getResources()
                        .getDisplayMetrics()
                        .density
        );
    }

    private void detachCustomerListener() {

        if (usersRef != null && usersListener != null) {

            usersRef.removeEventListener(usersListener);

            usersListener = null;
        }
    }

    @Override
    protected void onStop() {
        super.onStop();

        detachCustomerListener();
    }

    // --------------------------------------------------
    // CUSTOMER DATA MODEL
    // --------------------------------------------------

    private static class CustomerItem {

        String uid;
        String name;
        String email;
        String phone;
        String image;
    }
}