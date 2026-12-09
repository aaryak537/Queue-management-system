package com.example.flowq;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;

public class ResetPasswordActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;

    private EditText etNewPassword;
    private EditText etConfirmPassword;

    private Button btnReset;
    private TextView tvBack;

    private String actionCode;

    private boolean codeIsValid = false;
    private boolean isResetting = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reset_password);

        mAuth = FirebaseAuth.getInstance();

        etNewPassword = findViewById(R.id.et_new_password);
        etConfirmPassword = findViewById(R.id.et_confirm_password);

        btnReset = findViewById(R.id.btnPrimary);
        tvBack = findViewById(R.id.tvSecondary);

        btnReset.setEnabled(false);

        tvBack.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        btnReset.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                resetPassword();
            }
        });

        handleResetLink(getIntent());
    }

    private void handleResetLink(Intent intent) {

        Uri data = intent.getData();

        actionCode = extractActionCode(data);

        if (TextUtils.isEmpty(actionCode)) {

            showInvalidLink(
                    "Reset link is missing or invalid."
            );
            return;
        }

        mAuth.verifyPasswordResetCode(actionCode)
                .addOnCompleteListener(
                        this,
                        new OnCompleteListener<String>() {

                            @Override
                            public void onComplete(
                                    @NonNull Task<String> task) {

                                if (task.isSuccessful()) {

                                    codeIsValid = true;

                                    btnReset.setEnabled(true);

                                    Toast.makeText(
                                            ResetPasswordActivity.this,
                                            "Enter your new password.",
                                            Toast.LENGTH_SHORT
                                    ).show();

                                } else {

                                    showInvalidLink(
                                            "This reset link has expired or is invalid. Request a new one."
                                    );
                                }
                            }
                        }
                );
    }

    private String extractActionCode(Uri data) {

        if (data == null) {
            return null;
        }

        String code = data.getQueryParameter("oobCode");

        if (!TextUtils.isEmpty(code)) {
            return code;
        }

        /*
         * Some links may contain the actual action URL
         * inside another query parameter.
         */
        String nestedLink = data.getQueryParameter("link");

        if (!TextUtils.isEmpty(nestedLink)) {

            Uri nestedUri = Uri.parse(nestedLink);

            code = nestedUri.getQueryParameter("oobCode");

            if (!TextUtils.isEmpty(code)) {
                return code;
            }
        }

        return null;
    }

    private void resetPassword() {

        if (!codeIsValid || isResetting) {
            return;
        }

        String password = etNewPassword.getText()
                .toString()
                .trim();

        String confirmPassword = etConfirmPassword.getText()
                .toString()
                .trim();

        if (TextUtils.isEmpty(password) || password.length() < 6) {

            etNewPassword.setError(
                    "Password must contain at least 6 characters"
            );

            etNewPassword.requestFocus();
            return;
        }

        if (!password.equals(confirmPassword)) {

            etConfirmPassword.setError(
                    "Passwords do not match"
            );

            etConfirmPassword.requestFocus();
            return;
        }

        isResetting = true;

        btnReset.setEnabled(false);
        btnReset.setText("Updating...");

        mAuth.confirmPasswordReset(
                actionCode,
                password
        ).addOnCompleteListener(
                this,
                new OnCompleteListener<Void>() {

                    @Override
                    public void onComplete(
                            @NonNull Task<Void> task) {

                        isResetting = false;

                        if (task.isSuccessful()) {

                            Toast.makeText(
                                    ResetPasswordActivity.this,
                                    "Password changed successfully!",
                                    Toast.LENGTH_LONG
                            ).show();

                            goToLogin();

                        } else {

                            btnReset.setEnabled(true);
                            btnReset.setText("Reset Password  →");

                            String message =
                                    "Unable to reset password.";

                            if (task.getException() != null) {
                                message = task.getException()
                                        .getLocalizedMessage();
                            }

                            Toast.makeText(
                                    ResetPasswordActivity.this,
                                    message,
                                    Toast.LENGTH_LONG
                            ).show();
                        }
                    }
                }
        );
    }

    private void showInvalidLink(String message) {

        codeIsValid = false;
        btnReset.setEnabled(false);

        Toast.makeText(
                this,
                message,
                Toast.LENGTH_LONG
        ).show();

        /*
         * Return to Forgot Password so the user
         * can request a fresh reset email.
         */
        Intent intent = new Intent(
                ResetPasswordActivity.this,
                ForgotPasswordActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP |
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
        );

        startActivity(intent);
        finish();
    }

    private void goToLogin() {

        Intent intent = new Intent(
                ResetPasswordActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK |
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}