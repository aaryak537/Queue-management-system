package com.example.flowq;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

/**
 * Routes returning users to their dashboard only when Firebase Auth and the
 * matching FlowQ profile are both present. New users see onboarding once.
 */
public class SplashActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private DatabaseReference usersRef;
    private boolean routingStarted;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        auth = FirebaseAuth.getInstance();
        usersRef = FirebaseDatabase.getInstance().getReference("Users");

        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            openEntryScreen();
            return;
        }

        usersRef.child(currentUser.getUid())
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@NonNull DataSnapshot snapshot) {
                        if (isFinishing() || routingStarted) {
                            return;
                        }

                        String role = snapshot.child("role").getValue(String.class);
                        if (snapshot.exists() && role != null
                                && (role.equalsIgnoreCase("Admin")
                                || role.equalsIgnoreCase("Customer"))) {
                            routingStarted = true;
                            Intent intent;
                            if (role.equalsIgnoreCase("Admin")) {
                                intent = new Intent(SplashActivity.this,
                                        AdminDashboardActivity.class);
                            } else {
                                intent = new Intent(SplashActivity.this,
                                        CustomerDashboardActivity.class);
                            }
                            startActivity(intent);
                            finish();
                        } else {
                            auth.signOut();
                            openEntryScreen();
                        }
                    }

                    @Override
                    public void onCancelled(@NonNull DatabaseError error) {
                        // Fail closed: do not open a role-protected dashboard
                        // when the profile cannot be verified.
                        auth.signOut();
                        openEntryScreen();
                    }
                });
    }

    private void openEntryScreen() {
        if (routingStarted || isFinishing()) {
            return;
        }
        routingStarted = true;

        SharedPreferences prefs = getSharedPreferences("FlowQPrefs", MODE_PRIVATE);
        boolean onboardingSeen = prefs.getBoolean("onboardingSeen", false);

        Intent intent = new Intent(this,
                onboardingSeen ? LoginActivity.class : OnboardingActivity.class);
        startActivity(intent);
        finish();
    }
}
