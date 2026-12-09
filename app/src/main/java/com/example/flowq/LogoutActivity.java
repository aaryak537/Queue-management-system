package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;

public class LogoutActivity extends AppCompatActivity {

    private ImageButton btnBack;
    private Button btnCancel, btnLogout;

    private FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_logout);

        mAuth = FirebaseAuth.getInstance();

        btnBack = findViewById(R.id.btnBack);
        btnCancel = findViewById(R.id.btnCancel);
        btnLogout = findViewById(R.id.btnLogout);

        // Back button
        btnBack.setOnClickListener(v -> finish());

        // Cancel button
        btnCancel.setOnClickListener(v -> finish());

        // Logout button
        btnLogout.setOnClickListener(v -> logoutUser());
    }

    private void logoutUser() {

        btnLogout.setEnabled(false);
        btnLogout.setText("Logging out...");

        // Sign out from Firebase
        mAuth.signOut();

        // Navigate to Login screen
        Intent intent = new Intent(
                LogoutActivity.this,
                LoginActivity.class
        );

        // Clear previous activities
        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}
