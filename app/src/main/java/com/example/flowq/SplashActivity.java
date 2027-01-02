
package com.example.flowq;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class SplashActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private DatabaseReference usersRef;

    private boolean routingStarted = false;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private final Runnable routingTask = this::checkUserSession;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Load FlowQ Splash Screen UI
        setContentView(R.layout.activity_splash);

        // Initialize Firebase
        auth = FirebaseAuth.getInstance();

        usersRef = FirebaseDatabase.getInstance("https://queue-73708-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Users");

        // Display splash screen before navigation
        handler.postDelayed(routingTask, 1200);
    }

    private void checkUserSession() {

        if (isFinishing() || isDestroyed() || routingStarted) {
            return;
        }

        FirebaseUser currentUser = auth.getCurrentUser();

        // Check whether user is logged in
        if (currentUser == null) {
            openEntryScreen();
            return;
        }

        // Fetch user role from Firebase Realtime Database
        usersRef.child(currentUser.getUid())
                .addListenerForSingleValueEvent(new ValueEventListener() {

                    @Override
                    public void onDataChange(
                            @NonNull DataSnapshot snapshot) {

                        if (isFinishing() || isDestroyed()
                                || routingStarted) {
                            return;
                        }

                        String role = snapshot.child("role")
                                .getValue(String.class);

                        if (snapshot.exists() && role != null) {

                            if (role.equalsIgnoreCase("Admin")) {

                                routingStarted = true;

                                Intent intent = new Intent(
                                        SplashActivity.this,
                                        AdminDashboardActivity.class
                                );

                                startActivity(intent);
                                finish();

                            } else if (role.equalsIgnoreCase("Customer")) {

                                routingStarted = true;

                                Intent intent = new Intent(
                                        SplashActivity.this,
                                        UserDashboardActivity.class
                                );

                                startActivity(intent);
                                finish();

                            } else {
                                // Invalid role
                                auth.signOut();
                                openEntryScreen();
                            }

                        } else {
                            // User profile not found
                            auth.signOut();
                            openEntryScreen();
                        }
                    }

                    @Override
                    public void onCancelled(
                            @NonNull DatabaseError error) {

                        if (isFinishing() || isDestroyed()
                                || routingStarted) {
                            return;
                        }

                        // Do not sign out on database/network errors
                        Toast.makeText(
                                SplashActivity.this,
                                "Unable to verify account. Please try again.",
                                Toast.LENGTH_SHORT
                        ).show();

                        openEntryScreen();
                    }
                });
    }

    private void openEntryScreen() {

        if (routingStarted || isFinishing() || isDestroyed()) {
            return;
        }

        routingStarted = true;

        SharedPreferences prefs = getSharedPreferences(
                "FlowQPrefs",
                MODE_PRIVATE
        );

        boolean onboardingSeen = prefs.getBoolean(
                "onboardingSeen",
                false
        );

        Intent intent;

        if (onboardingSeen) {

            // Returning user
            intent = new Intent(
                    SplashActivity.this,
                    LoginActivity.class
            );

        } else {

            // First-time user
            intent = new Intent(
                    SplashActivity.this,
                    OnboardingActivity.class
            );
        }

        startActivity(intent);
        finish();
    }

    @Override
    protected void onDestroy() {

        // Prevent delayed navigation after activity destruction
        handler.removeCallbacks(routingTask);

        super.onDestroy();
    }
}
