package com.example.flowq;

import android.content.Intent;
import androidx.annotation.NonNull;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.ActionCodeSettings;
import com.google.firebase.auth.FirebaseAuth;

public class ForgotPasswordActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;

    private EditText etEmail;
    private Button btnSendReset;
    private TextView tvBack;

    private boolean isSending = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forgot_password);

        mAuth = FirebaseAuth.getInstance();

        etEmail = findViewById(R.id.et_email_address);
        btnSendReset = findViewById(R.id.btnPrimary);
        tvBack = findViewById(R.id.tvSecondary);

        btnSendReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendResetEmail();
            }
        });

        tvBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
    }

    private void sendResetEmail() {

        if (isSending) {
            return;
        }

        String email = etEmail.getText()
                .toString()
                .trim();

        if (email.isEmpty() ||
                !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            etEmail.setError("Enter a valid email address");
            etEmail.requestFocus();
            return;
        }

        String continueUrl =
                "https://queue-73708.firebaseapp.com";

        ActionCodeSettings actionCodeSettings =
                ActionCodeSettings.newBuilder()
                        .setUrl(continueUrl)
                        .setHandleCodeInApp(true)
                        .setAndroidPackageName(
                                "com.example.flowq",
                                true,
                                null
                        )
                        .build();

        isSending = true;

        btnSendReset.setEnabled(false);
        btnSendReset.setText("Sending...");

        mAuth.sendPasswordResetEmail(
                email,
                actionCodeSettings
        ).addOnCompleteListener(
                this,
                new OnCompleteListener<Void>() {

                    @Override
                    public void onComplete(@NonNull Task<Void> task) {

                        isSending = false;

                        btnSendReset.setEnabled(true);
                        btnSendReset.setText("Send Reset Link  →");

                        if (task.isSuccessful()) {

                            Toast.makeText(
                                    ForgotPasswordActivity.this,
                                    "If an account exists for this email, a reset link will be sent.",
                                    Toast.LENGTH_LONG
                            ).show();

                        } else {

                            Toast.makeText(
                                    ForgotPasswordActivity.this,
                                    "Unable to send reset email. Please try again.",
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
                }
        );
    }
}