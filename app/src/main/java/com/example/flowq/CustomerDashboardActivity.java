package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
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

public class CustomerDashboardActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private DatabaseReference userRef;
    private TextView tvWelcome;
    private TextView tvQueueStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_customer_dashboard);

        auth = FirebaseAuth.getInstance();
        tvWelcome = findViewById(R.id.tvWelcome);
        tvQueueStatus = findViewById(R.id.tvQueueStatus);

        FirebaseUser user = auth.getCurrentUser();
        if (user == null) { goToLogin(); return; }

        userRef = FirebaseDatabase.getInstance().getReference("Users").child(user.getUid());
        loadProfile();

        Button btnJoinQueue = findViewById(R.id.btnJoinQueue);
        Button btnMyQueue = findViewById(R.id.btnMyQueue);
        Button btnExplore = findViewById(R.id.btnExplore);
        TextView btnNotifications = findViewById(R.id.btnNotifications);
        TextView btnProfile = findViewById(R.id.btnProfile);
        TextView btnLogout = findViewById(R.id.btnLogout);

        btnJoinQueue.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openFindQueue(); } });
        btnExplore.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openFindQueue(); } });
        btnMyQueue.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(CustomerDashboardActivity.this, QueueDetailsActivity.class)); } });
        btnNotifications.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(CustomerDashboardActivity.this, NotificationsActivity.class)); } });
        btnProfile.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { startActivity(new Intent(CustomerDashboardActivity.this, ProfileActivity.class)); } });
        btnLogout.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { auth.signOut(); goToLogin(); } });
    }

    private void openFindQueue() { startActivity(new Intent(this, FindQueueActivity.class)); }

    private void loadProfile() {
        userRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override public void onDataChange(@NonNull DataSnapshot snapshot) {
                String name = snapshot.child("name").getValue(String.class);
                if (name == null || name.trim().isEmpty()) {
                    FirebaseUser user = auth.getCurrentUser();
                    name = user != null && user.getEmail() != null ? user.getEmail().split("@")[0] : "there";
                }
                tvWelcome.setText("Hello, " + name + "!");
            }
            @Override public void onCancelled(@NonNull DatabaseError error) { tvWelcome.setText("Hello, there!"); }
        });
    }

    private void goToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
