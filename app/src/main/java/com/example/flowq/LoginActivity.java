package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import android.text.InputType;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.GoogleAuthProvider;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.util.HashMap;
import java.util.Map;

public class LoginActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private DatabaseReference usersRef;

    private RadioGroup rgRole;
    private RadioGroup rgLoginMethod;

    private RadioButton rbUser;
    private RadioButton rbAdmin;
    private RadioButton rbEmail;
    private RadioButton rbPhone;

    private EditText etIdentifier;
    private EditText etPassword;

    private TextView tvIdentifierLabel;
    private TextView tvForgotPassword;
    private TextView tvRegister;
    private TextView tvWelcome;

    private View passwordSection;

    private Button btnLogin;
    private Button btnGoogle;

    private GoogleSignInClient googleSignInClient;

    private static final int RC_GOOGLE_SIGN_IN = 9001;

    // Database role values must remain unchanged.
    private String selectedRole = "Customer";

    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_login);

        // Firebase
        mAuth = FirebaseAuth.getInstance();

        usersRef = FirebaseDatabase.getInstance("https://queue-73708-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Users");

        // Role selectors
        rgRole = findViewById(R.id.rgRole);
        rbUser = findViewById(R.id.rbUser);
        rbAdmin = findViewById(R.id.rbAdmin);

        // Login method selectors
        rgLoginMethod = findViewById(R.id.rgLoginMethod);
        rbEmail = findViewById(R.id.rbEmail);
        rbPhone = findViewById(R.id.rbPhone);

        // Input fields
        etIdentifier = findViewById(R.id.etIdentifier);
        etPassword = findViewById(R.id.etPassword);

        // Text views
        tvIdentifierLabel =
                findViewById(R.id.tvIdentifierLabel);

        tvForgotPassword =
                findViewById(R.id.tvForgotPassword);

        tvRegister =
                findViewById(R.id.tvRegister);

        tvWelcome =
                findViewById(R.id.tvWelcome);

        passwordSection =
                findViewById(R.id.passwordSection);

        // Buttons
        btnLogin = findViewById(R.id.btnLogin);
        btnGoogle = findViewById(R.id.btnGoogle);

        // Google sign-in configuration
        GoogleSignInOptions googleOptions =
                new GoogleSignInOptions.Builder(
                        GoogleSignInOptions.DEFAULT_SIGN_IN
                )
                        .requestIdToken(
                                getString(R.string.default_web_client_id)
                        )
                        .requestEmail()
                        .build();

        googleSignInClient =
                GoogleSignIn.getClient(this, googleOptions);

        // Initial UI
        updateRoleAppearance(false);
        updateLoginMethodAppearance(false);

        showEmailLogin();

        // Click listeners
        setupListeners();
    }

    // =========================================
    // LISTENERS
    // =========================================

    private void setupListeners() {

        // Role selection
        rgRole.setOnCheckedChangeListener(
                new RadioGroup.OnCheckedChangeListener() {

                    @Override
                    public void onCheckedChanged(
                            RadioGroup group,
                            int checkedId) {

                        if (isLoading) {
                            return;
                        }

                        if (checkedId == R.id.rbAdmin) {

                            selectedRole = "Admin";

                            updateRoleAppearance(true);

                        } else {

                            selectedRole = "Customer";

                            updateRoleAppearance(false);
                        }

                        if (rbPhone.isChecked()) {

                            showPhoneLogin();

                        } else {

                            showEmailLogin();
                        }
                    }
                }
        );

        // Email / Phone selection
        rgLoginMethod.setOnCheckedChangeListener(
                new RadioGroup.OnCheckedChangeListener() {

                    @Override
                    public void onCheckedChanged(
                            RadioGroup group,
                            int checkedId) {

                        if (isLoading) {
                            return;
                        }

                        if (checkedId == R.id.rbPhone) {

                            showPhoneLogin();

                        } else {

                            showEmailLogin();
                        }
                    }
                }
        );

        // Login button
        btnLogin.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {

                        if (rbPhone.isChecked()) {

                            startPhoneLogin();

                        } else {

                            loginWithEmail();
                        }
                    }
                }
        );

        // Google
        btnGoogle.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {

                        startGoogleLogin();
                    }
                }
        );

        // Forgot password
        tvForgotPassword.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {

                        Intent intent = new Intent(
                                LoginActivity.this,
                                ForgotPasswordActivity.class
                        );

                        startActivity(intent);
                    }
                }
        );

        // Register
        tvRegister.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {

                        Intent intent = new Intent(
                                LoginActivity.this,
                                RegisterActivity.class
                        );

                        startActivity(intent);
                    }
                }
        );
    }

    // =========================================
    // ROLE CARD APPEARANCE
    // =========================================

    private void updateRoleAppearance(
            boolean adminSelected) {

        if (adminSelected) {

            rbAdmin.setBackgroundResource(
                    R.drawable.bg_role_selected
            );

            rbAdmin.setTextColor(
                    android.graphics.Color.WHITE
            );

            rbAdmin.setCompoundDrawableTintList(
                    android.content.res.ColorStateList.valueOf(
                            android.graphics.Color.WHITE
                    )
            );

            rbUser.setBackgroundResource(
                    R.drawable.bg_role_unselected
            );

            rbUser.setTextColor(
                    android.graphics.Color.parseColor("#555C85")
            );

            rbUser.setCompoundDrawableTintList(
                    android.content.res.ColorStateList.valueOf(
                            android.graphics.Color.parseColor("#6254D9")
                    )
            );

        } else {

            rbUser.setBackgroundResource(
                    R.drawable.bg_role_selected
            );

            rbUser.setTextColor(
                    android.graphics.Color.WHITE
            );

            rbUser.setCompoundDrawableTintList(
                    android.content.res.ColorStateList.valueOf(
                            android.graphics.Color.WHITE
                    )
            );

            rbAdmin.setBackgroundResource(
                    R.drawable.bg_role_unselected
            );

            rbAdmin.setTextColor(
                    android.graphics.Color.parseColor("#555C85")
            );

            rbAdmin.setCompoundDrawableTintList(
                    android.content.res.ColorStateList.valueOf(
                            android.graphics.Color.parseColor("#6254D9")
                    )
            );
        }

        // Dynamic welcome message
        if (tvWelcome != null) {

            tvWelcome.setText(
                    "Sign in to continue as " + selectedRole
            );
        }
    }

    // =========================================
    // LOGIN METHOD APPEARANCE
    // =========================================

    private void updateLoginMethodAppearance(
            boolean phoneSelected) {

        if (phoneSelected) {

            rbPhone.setBackgroundResource(
                    R.drawable.bg_selected
            );

            rbPhone.setTextColor(
                    android.graphics.Color.WHITE
            );

            rbEmail.setBackgroundColor(
                    android.graphics.Color.TRANSPARENT
            );

            rbEmail.setTextColor(
                    android.graphics.Color.parseColor("#555C85")
            );

        } else {

            rbEmail.setBackgroundResource(
                    R.drawable.bg_selected
            );

            rbEmail.setTextColor(
                    android.graphics.Color.WHITE
            );

            rbPhone.setBackgroundColor(
                    android.graphics.Color.TRANSPARENT
            );

            rbPhone.setTextColor(
                    android.graphics.Color.parseColor("#555C85")
            );
        }
    }

    // =========================================
    // EMAIL LOGIN UI
    // =========================================

    private void showEmailLogin() {

        updateLoginMethodAppearance(false);

        passwordSection.setVisibility(View.VISIBLE);

        tvForgotPassword.setVisibility(View.VISIBLE);

        if (selectedRole.equals("Admin")) {

            tvIdentifierLabel.setText("Admin Email");

            etIdentifier.setHint("Enter admin email");

            btnLogin.setText("Login as Admin  →");

        } else {

            tvIdentifierLabel.setText("Email");

            etIdentifier.setHint("Enter your email");

            btnLogin.setText("Login as Customer  →");
        }

        etIdentifier.setInputType(
                InputType.TYPE_CLASS_TEXT |
                        InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        );
    }

    // =========================================
    // PHONE LOGIN UI
    // =========================================

    private void showPhoneLogin() {

        updateLoginMethodAppearance(true);

        passwordSection.setVisibility(View.GONE);

        tvForgotPassword.setVisibility(View.GONE);

        if (selectedRole.equals("Admin")) {

            tvIdentifierLabel.setText("Admin Phone Number");

        } else {

            tvIdentifierLabel.setText("Phone Number");
        }

        etIdentifier.setHint("+91 9876543210");

        etIdentifier.setInputType(
                InputType.TYPE_CLASS_PHONE
        );

        btnLogin.setText("Send OTP  →");
    }

    // =========================================
    // EMAIL AUTHENTICATION
    // =========================================

    private void loginWithEmail() {

        String email = etIdentifier.getText()
                .toString()
                .trim();

        String password = etPassword.getText()
                .toString();

        if (TextUtils.isEmpty(email)) {

            etIdentifier.setError("Enter email");

            etIdentifier.requestFocus();

            return;
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            etIdentifier.setError("Enter a valid email");

            etIdentifier.requestFocus();

            return;
        }

        if (TextUtils.isEmpty(password)) {

            etPassword.setError("Enter password");

            etPassword.requestFocus();

            return;
        }

        if (password.length() < 6) {

            etPassword.setError(
                    "Password must contain at least 6 characters"
            );

            etPassword.requestFocus();

            return;
        }

        final String expectedRole = selectedRole;

        setLoginLoading(true);

        mAuth.signInWithEmailAndPassword(
                email,
                password
        ).addOnCompleteListener(
                this,
                new OnCompleteListener<AuthResult>() {

                    @Override
                    public void onComplete(
                            @NonNull Task<AuthResult> task) {

                        if (task.isSuccessful()) {

                            FirebaseUser user =
                                    mAuth.getCurrentUser();

                            if (user != null) {

                                checkUserRole(
                                        user.getUid(),
                                        expectedRole
                                );

                            } else {

                                showError(
                                        "Unable to get user information."
                                );
                            }

                        } else {

                            String message = "Login failed.";

                            if (task.getException() != null) {

                                message = task.getException()
                                        .getMessage();
                            }

                            showError(message);
                        }
                    }
                }
        );
    }

    // =========================================
    // GOOGLE LOGIN
    // =========================================

    private void startGoogleLogin() {

        if (isLoading) {
            return;
        }

        setLoginLoading(true);

        Intent signInIntent =
                googleSignInClient.getSignInIntent();

        startActivityForResult(
                signInIntent,
                RC_GOOGLE_SIGN_IN
        );
    }

    @Override
    protected void onActivityResult(
            int requestCode,
            int resultCode,
            Intent data) {

        super.onActivityResult(
                requestCode,
                resultCode,
                data
        );

        if (requestCode == RC_GOOGLE_SIGN_IN) {

            Task<GoogleSignInAccount> task =
                    GoogleSignIn.getSignedInAccountFromIntent(data);

            try {

                GoogleSignInAccount account =
                        task.getResult(ApiException.class);

                if (account == null ||
                        account.getIdToken() == null) {

                    showError(
                            "Google sign-in could not get an ID token. Check your Firebase Web client ID."
                    );

                    return;
                }

                AuthCredential credential =
                        GoogleAuthProvider.getCredential(
                                account.getIdToken(),
                                null
                        );

                final String expectedRole = selectedRole;

                mAuth.signInWithCredential(credential)
                        .addOnCompleteListener(
                                this,
                                new OnCompleteListener<AuthResult>() {

                                    @Override
                                    public void onComplete(
                                            @NonNull Task<AuthResult> authTask) {

                                        if (authTask.isSuccessful()) {

                                            FirebaseUser user =
                                                    mAuth.getCurrentUser();

                                            if (user != null) {

                                                checkUserRole(
                                                        user.getUid(),
                                                        expectedRole
                                                );

                                            } else {

                                                showError(
                                                        "Unable to get Google account information."
                                                );
                                            }

                                        } else {

                                            String message =
                                                    "Google login failed.";

                                            if (authTask.getException() != null) {

                                                message = authTask
                                                        .getException()
                                                        .getMessage();
                                            }

                                            showError(message);
                                        }
                                    }
                                }
                        );

            } catch (ApiException e) {

                showError(
                        "Google sign-in cancelled or failed. Code: "
                                + e.getStatusCode()
                );
            }
        }
    }

    // =========================================
    // PHONE AUTHENTICATION
    // =========================================

    private void startPhoneLogin() {

        String phone = etIdentifier.getText()
                .toString()
                .trim();

        if (TextUtils.isEmpty(phone)) {

            etIdentifier.setError("Enter phone number");

            etIdentifier.requestFocus();

            return;
        }

        phone = normalizePhoneNumber(phone);

        if (phone == null) {

            etIdentifier.setError(
                    "Enter a valid phone number"
            );

            etIdentifier.requestFocus();

            return;
        }

        Intent intent = new Intent(
                LoginActivity.this,
                PhoneAuthActivity.class
        );

        intent.putExtra(
                "phone_number",
                phone
        );

        intent.putExtra(
                "selected_role",
                selectedRole
        );

        startActivity(intent);
    }

    private String normalizePhoneNumber(String input) {

        String phone = input.replaceAll(
                "[\\s()\\-]",
                ""
        );

        if (phone.startsWith("00")) {

            phone = "+" + phone.substring(2);

        } else if (!phone.startsWith("+")) {

            if (phone.startsWith("0")) {

                phone = "+91" + phone.substring(1);

            } else {

                phone = "+91" + phone;
            }
        }

        if (!phone.matches("\\+[1-9][0-9]{7,14}")) {

            return null;
        }

        return phone;
    }

    // =========================================
    // CHECK FIREBASE USER ROLE
    // =========================================

    private void checkUserRole(
            String uid,
            String expectedRole) {

        usersRef.child(uid)
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {

                            @Override
                            public void onDataChange(
                                    @NonNull DataSnapshot snapshot) {

                                if (!snapshot.exists()) {
                                    FirebaseUser user = mAuth.getCurrentUser();
                                    Map<String, Object> userData = new HashMap<>();
                                    userData.put("role", expectedRole);
                                    if (user != null && user.getEmail() != null) {
                                        userData.put("email", user.getEmail());
                                        String name = user.getDisplayName();
                                        if (name == null || name.isEmpty()) {
                                            name = user.getEmail().split("@")[0];
                                        }
                                        userData.put("name", name);
                                    } else {
                                        userData.put("name", expectedRole + " User");
                                    }
                                    usersRef.child(uid).setValue(userData);
                                    openDashboard(expectedRole);
                                    return;
                                }

                                String databaseRole =
                                        snapshot.child("role")
                                                .getValue(String.class);

                                if (databaseRole == null || databaseRole.isEmpty()) {
                                    usersRef.child(uid).child("role").setValue(expectedRole);
                                    databaseRole = expectedRole;
                                }

                                openDashboard(databaseRole);
                            }

                            @Override
                            public void onCancelled(
                                    @NonNull DatabaseError error) {

                                openDashboard(expectedRole);
                            }
                        }
                );
    }

    // =========================================
    // DASHBOARD NAVIGATION
    // =========================================

    public void openDashboard(String role) {

        Toast.makeText(
                LoginActivity.this,
                "Login successful",
                Toast.LENGTH_SHORT
        ).show();

        Intent intent;

        if (role.equalsIgnoreCase("Admin")) {

            intent = new Intent(
                    LoginActivity.this,
                    AdminDashboardActivity.class
            );

        } else {

            intent = new Intent(
                    LoginActivity.this,
                    UserDashboardActivity.class
            );
        }

        startActivity(intent);

        finish();
    }

    // =========================================
    // LOADING STATE
    // =========================================

    private void setLoginLoading(boolean loading) {

        isLoading = loading;

        btnLogin.setEnabled(!loading);

        btnGoogle.setEnabled(!loading);

        rgRole.setEnabled(!loading);

        rgLoginMethod.setEnabled(!loading);

        rbUser.setEnabled(!loading);

        rbAdmin.setEnabled(!loading);

        rbEmail.setEnabled(!loading);

        rbPhone.setEnabled(!loading);

        if (loading) {

            btnLogin.setText("Please wait...");

        } else {

            if (rbPhone.isChecked()) {

                btnLogin.setText("Send OTP  →");

            } else if (selectedRole.equals("Admin")) {

                btnLogin.setText("Login as Admin  →");

            } else {

                btnLogin.setText("Login as Customer  →");
            }
        }
    }

    // =========================================
    // ERROR HANDLING
    // =========================================

    private void showError(String message) {

        setLoginLoading(false);

        Toast.makeText(
                LoginActivity.this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }
}
