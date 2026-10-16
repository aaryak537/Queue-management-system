
package com.example.flowq;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;

import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

public class OnboardingActivity extends AppCompatActivity {

    private ViewPager2 viewPager;
    private Button btnGetStarted;

    private View dot1;
    private View dot2;
    private View dot3;

    private int currentPage = 0;
    private static final int TOTAL_PAGES = 3;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        viewPager = findViewById(R.id.viewPager);
        btnGetStarted = findViewById(R.id.btnGetStarted);

        dot1 = findViewById(R.id.dot1);
        dot2 = findViewById(R.id.dot2);
        dot3 = findViewById(R.id.dot3);

        OnboardingAdapter adapter = new OnboardingAdapter();
        viewPager.setAdapter(adapter);

        updatePageUI(0);

        viewPager.registerOnPageChangeCallback(
                new ViewPager2.OnPageChangeCallback() {
                    @Override
                    public void onPageSelected(int position) {
                        super.onPageSelected(position);
                        currentPage = position;
                        updatePageUI(position);
                    }
                }
        );

        btnGetStarted.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                openLoginScreen();
            }
        });
    }

    private void updatePageUI(int position) {
        dot1.setAlpha(position == 0 ? 1.0f : 0.35f);
        dot2.setAlpha(position == 1 ? 1.0f : 0.35f);
        dot3.setAlpha(position == 2 ? 1.0f : 0.35f);

        if (position == TOTAL_PAGES - 1) {
            btnGetStarted.setVisibility(View.VISIBLE);
        } else {
            btnGetStarted.setVisibility(View.GONE);
        }
    }

    private void openLoginScreen() {
        SharedPreferences preferences =
                getSharedPreferences("FlowQPrefs", MODE_PRIVATE);

        preferences.edit()
                .putBoolean("onboardingSeen", true)
                .apply();

        Intent intent = new Intent(
                OnboardingActivity.this,
                LoginActivity.class
        );

        startActivity(intent);
        finish();
    }
}
