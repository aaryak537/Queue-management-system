
package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialException;

import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;

import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.AuthResult;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;

import java.util.HashMap;
import java.util.Map;

import static com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL;

public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private DatabaseReference usersRef;
    private CredentialManager credentialManager;

    private RadioGroup rgRole;
    private RadioButton rbUser, rbAdmin;

    private EditText etAdminNumber;
    private EditText etFullName;
    private EditText etEmailAddress;
    private EditText etMobileNumber;
    private EditText etPassword;
    private EditText etConfirmPassword;

    private Button btnPrimary;
    private Button btnGoogleSignIn;

    private TextView tvSecondary;

    private String selectedRole = "Customer";

    private boolean isLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        // Firebase initialization
        mAuth = FirebaseAuth.getInstance();

        usersRef = FirebaseDatabase.getInstance()
                .getReference("Users");

        credentialManager = CredentialManager.create(this);

        // Connect XML views
        rgRole = findViewById(R.id.rgRole);

        rbUser = findViewById(R.id.rbUser);
        rbAdmin = findViewById(R.id.rbAdmin);

        etAdminNumber = findViewById(R.id.et_admin_number);
        etFullName = findViewById(R.id.et_full_name);
        etEmailAddress = findViewById(R.id.et_email_address);
        etMobileNumber = findViewById(R.id.et_mobile_number);
        etPassword = findViewById(R.id.et_password);
        etConfirmPassword = findViewById(R.id.et_confirm_password);

        btnPrimary = findViewById(R.id.btnPrimary);
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);

        tvSecondary = findViewById(R.id.tvSecondary);

        setupListeners();

        // Set initial role appearance
        updateRoleAppearance(false);
    }

    // --------------------------------------------------
    // LISTENERS
    // --------------------------------------------------

    private void setupListeners() {

        rgRole.setOnCheckedChangeListener(
                new RadioGroup.OnCheckedChangeListener() {

                    @Override
                    public void onCheckedChanged(
                            RadioGroup group,
                            int checkedId) {

                        if (checkedId == R.id.rbAdmin) {

                            selectedRole = "Admin";

                            etAdminNumber.setVisibility(View.VISIBLE);

                            updateRoleAppearance(true);

                        } else {

                            selectedRole = "Customer";

                            etAdminNumber.setText("");
                            etAdminNumber.setVisibility(View.GONE);

                            updateRoleAppearance(false);
                        }

                        updatePrimaryButtonText();
                    }
                });

        btnPrimary.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                registerUser();
            }
        });

        btnGoogleSignIn.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                signInWithGoogle();
            }
        });

        tvSecondary.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {

                startActivity(new Intent(
                        RegisterActivity.this,
                        LoginActivity.class
                ));

                finish();
            }
        });
    }

    // --------------------------------------------------
    // ROLE SELECTOR APPEARANCE
    // --------------------------------------------------

    private void updateRoleAppearance(boolean adminSelected) {

        if (adminSelected) {

            rbAdmin.setTextColor(
                    ContextCompat.getColor(this, R.color.white)
            );

            rbAdmin.setBackgroundResource(
                    R.drawable.bg_role_selected
            );

            rbUser.setTextColor(
                    ContextCompat.getColor(this, R.color.grey_text)
            );

            rbUser.setBackgroundResource(
                    R.drawable.bg_role_unselected
            );

        } else {

            rbUser.setTextColor(
                    ContextCompat.getColor(this, R.color.white)
            );

            rbUser.setBackgroundResource(
                    R.drawable.bg_role_selected
            );

            rbAdmin.setTextColor(
                    ContextCompat.getColor(this, R.color.grey_text)
            );

            rbAdmin.setBackgroundResource(
                    R.drawable.bg_role_unselected
            );
        }
    }

    // --------------------------------------------------
    // ADMIN NUMBER FORMAT VALIDATION
    // --------------------------------------------------

    private boolean validateAdminNumberFormat() {

        if (!"Admin".equals(selectedRole)) {
            return true;
        }

        String adminNumber = etAdminNumber.getText()
                .toString()
                .trim();

        if (!adminNumber.matches("[0-9]{4,12}")) {

            etAdminNumber.setError(
                    "Enter a valid Admin Number"
            );

            etAdminNumber.requestFocus();

            return false;
        }

        return true;
    }

    /*
     * IMPORTANT:
     * This method checks only the number format.
     *
     * It does NOT confirm that the Admin Number is authorized.
     * Connect this validation to your trusted admin records
     * before allowing real Admin registration.
     */

    // --------------------------------------------------
    // EMAIL REGISTRATION
    // --------------------------------------------------

    private void registerUser() {

        if (isLoading) {
            return;
        }

        String adminNumber = etAdminNumber.getText()
                .toString()
                .trim();

        String fullName = etFullName.getText()
                .toString()
                .trim();

        String email = etEmailAddress.getText()
                .toString()
                .trim();

        String mobile = etMobileNumber.getText()
                .toString()
                .trim();

        String password = etPassword.getText()
                .toString();

        String confirmPassword = etConfirmPassword.getText()
                .toString();

        // Admin validation
        if (!validateAdminNumberFormat()) {
            return;
        }

        // Full name validation
        if (TextUtils.isEmpty(fullName)) {

            etFullName.setError("Enter your full name");
            etFullName.requestFocus();

            return;
        }

        // Email validation
        if (TextUtils.isEmpty(email)
                || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {

            etEmailAddress.setError(
                    "Enter a valid email address"
            );

            etEmailAddress.requestFocus();

            return;
        }

        // Mobile number validation
        final String finalMobile = normalizePhoneNumber(mobile);

        if (finalMobile == null) {

            etMobileNumber.setError(
                    "Enter a valid mobile number"
            );

            etMobileNumber.requestFocus();

            return;
        }

        // Password validation
        if (TextUtils.isEmpty(password) || password.length() < 6) {

            etPassword.setError(
                    "Password must contain at least 6 characters"
            );

            etPassword.requestFocus();

            return;
        }

        // Confirm password validation
        if (!password.equals(confirmPassword)) {

            etConfirmPassword.setError(
                    "Passwords do not match"
            );

            etConfirmPassword.requestFocus();

            return;
        }

        setRegisterLoading(true);

        final String finalFullName = fullName;
        final String finalEmail = email;
        final String finalRole = selectedRole;
        final String finalAdminNumber = adminNumber;

        mAuth.createUserWithEmailAndPassword(
                finalEmail,
                password
        ).addOnCompleteListener(this,
                new OnCompleteListener<AuthResult>() {

                    @Override
                    public void onComplete(
                            @NonNull Task<AuthResult> task) {

                        if (task.isSuccessful()) {

                            FirebaseUser firebaseUser =
                                    mAuth.getCurrentUser();

                            if (firebaseUser != null) {

                                saveUserProfile(
                                        firebaseUser.getUid(),
                                        finalFullName,
                                        finalEmail,
                                        finalMobile,
                                        finalRole,
                                        finalAdminNumber
                                );

                            } else {

                                showError(
                                        "Unable to access your account."
                                );
                            }

                        } else {

                            String message =
                                    task.getException() != null
                                            ? task.getException().getMessage()
                                            : "Registration failed.";

                            showError(message);
                        }
                    }
                });
    }

    // --------------------------------------------------
    // GOOGLE REGISTRATION
    // --------------------------------------------------

    private void signInWithGoogle() {

        if (isLoading) {
            return;
        }

        if (!validateAdminNumberFormat()) {
            return;
        }

        final String requestedRole = selectedRole;

        final String phone = normalizePhoneNumber(
                etMobileNumber.getText().toString().trim()
        );

        if (phone == null) {

            etMobileNumber.setError(
                    "Enter a valid mobile number"
            );

            etMobileNumber.requestFocus();

            return;
        }

        final String adminNumber = etAdminNumber.getText()
                .toString()
                .trim();

        setRegisterLoading(true);

        GetGoogleIdOption googleIdOption =
                new GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(
                                getString(R.string.default_web_client_id)
                        )
                        .build();

        GetCredentialRequest request =
                new GetCredentialRequest.Builder()
                        .addCredentialOption(googleIdOption)
                        .build();

        credentialManager.getCredentialAsync(
                this,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(this),

                new CredentialManagerCallback<
                        GetCredentialResponse,
                        GetCredentialException>() {

                    @Override
                    public void onResult(
                            GetCredentialResponse result) {

                        handleGoogleCredential(
                                result.getCredential(),
                                requestedRole,
                                phone,
                                adminNumber
                        );
                    }

                    @Override
                    public void onError(
                            @NonNull GetCredentialException e) {

                        showError(
                                "Google Sign-In failed: "
                                        + e.getLocalizedMessage()
                        );
                    }
                }
        );
    }

    // --------------------------------------------------
    // HANDLE GOOGLE CREDENTIAL
    // --------------------------------------------------

    private void handleGoogleCredential(
            Credential credential,
            String requestedRole,
            String phone,
            String adminNumber) {

        if (!(credential instanceof CustomCredential)) {

            showError(
                    "Google account credential was not returned."
            );

            return;
        }

        CustomCredential customCredential =
                (CustomCredential) credential;

        if (!TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(
                customCredential.getType())) {

            showError(
                    "Unsupported sign-in credential."
            );

            return;
        }

        try {

            GoogleIdTokenCredential googleCredential =
                    GoogleIdTokenCredential.createFrom(
                            customCredential.getData()
                    );

            firebaseAuthWithGoogle(
                    googleCredential.getIdToken(),
                    phone,
                    adminNumber,
                    requestedRole
            );

        } catch (Exception e) {

            showError(
                    "Unable to read Google account details."
            );
        }
    }

    // --------------------------------------------------
    // FIREBASE GOOGLE AUTHENTICATION
    // --------------------------------------------------

    private void firebaseAuthWithGoogle(
            String idToken,
            final String phone,
            final String adminNumber,
            final String requestedRole) {

        AuthCredential credential =
                GoogleAuthProvider.getCredential(idToken, null);

        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(this,
                        new OnCompleteListener<AuthResult>() {

                            @Override
                            public void onComplete(
                                    @NonNull Task<AuthResult> task) {

                                if (!task.isSuccessful()) {

                                    String message =
                                            task.getException() != null
                                                    ? task.getException().getMessage()
                                                    : "Google authentication failed.";

                                    showError(message);

                                    return;
                                }

                                FirebaseUser user =
                                        mAuth.getCurrentUser();

                                if (user == null) {

                                    showError(
                                            "Unable to access Google account."
                                    );

                                    return;
                                }

                                checkGoogleUserProfile(
                                        user,
                                        phone,
                                        adminNumber,
                                        requestedRole
                                );
                            }
                        });
    }

    // --------------------------------------------------
    // CHECK EXISTING GOOGLE USER
    // --------------------------------------------------

    private void checkGoogleUserProfile(
            final FirebaseUser user,
            final String phone,
            final String adminNumber,
            final String requestedRole) {

        usersRef.child(user.getUid())
                .get()
                .addOnCompleteListener(this,
                        new OnCompleteListener<DataSnapshot>() {

                            @Override
                            public void onComplete(
                                    @NonNull Task<DataSnapshot> task) {

                                if (!task.isSuccessful()) {

                                    mAuth.signOut();

                                    showError(
                                            "Could not load your FlowQ profile. Please try again."
                                    );

                                    return;
                                }

                                DataSnapshot snapshot =
                                        task.getResult();

                                // Existing FlowQ account
                                if (snapshot != null && snapshot.exists()) {

                                    mAuth.signOut();

                                    showError(
                                            "This Google account is already registered. Please log in instead."
                                    );

                                    return;
                                }

                                // New Google account
                                String name = user.getDisplayName();

                                if (TextUtils.isEmpty(name)) {

                                    name = etFullName.getText()
                                            .toString()
                                            .trim();
                                }

                                String email = user.getEmail();

                                if (TextUtils.isEmpty(name)
                                        || TextUtils.isEmpty(email)) {

                                    mAuth.signOut();

                                    showError(
                                            "Google account details are incomplete."
                                    );

                                    return;
                                }

                                saveUserProfile(
                                        user.getUid(),
                                        name,
                                        email,
                                        phone,
                                        requestedRole,
                                        adminNumber
                                );
                            }
                        });
    }

    // --------------------------------------------------
    // NORMALIZE PHONE NUMBER
    // --------------------------------------------------

    private String normalizePhoneNumber(String input) {

        String phone = input.replaceAll("[\\s()\\-]", "");

        if (phone.startsWith("00")) {

            phone = "+" + phone.substring(2);

        } else if (!phone.startsWith("+")) {

            phone = phone.startsWith("0")
                    ? "+91" + phone.substring(1)
                    : "+91" + phone;
        }

        return phone.matches("\\+[1-9][0-9]{7,14}")
                ? phone
                : null;
    }

    // --------------------------------------------------
    // SAVE USER PROFILE TO FIREBASE
    // --------------------------------------------------

    private void saveUserProfile(
            String uid,
            String name,
            String email,
            String phone,
            String role,
            String adminNumber) {

        Map<String, Object> userData = new HashMap<>();

        userData.put("name", name);
        userData.put("email", email);
        userData.put("phone", phone);
        userData.put("role", role);

        if ("Admin".equalsIgnoreCase(role)) {

            userData.put("adminNumber", adminNumber);
        }

        usersRef.child(uid)
                .setValue(userData)
                .addOnCompleteListener(this,
                        new OnCompleteListener<Void>() {

                            @Override
                            public void onComplete(
                                    @NonNull Task<Void> task) {

                                if (task.isSuccessful()) {

                                    Toast.makeText(
                                            RegisterActivity.this,
                                            "Account created successfully!",
                                            Toast.LENGTH_SHORT
                                    ).show();

                                    openDashboard(role);

                                } else {

                                    showError(
                                            "Account authentication succeeded, but the FlowQ profile could not be saved. Check your connection and Firebase permissions."
                                    );
                                }
                            }
                        });
    }

    // --------------------------------------------------
    // OPEN DASHBOARD
    // --------------------------------------------------

    private void openDashboard(String role) {

        Intent intent;

        if ("Admin".equalsIgnoreCase(role)) {

            intent = new Intent(
                    RegisterActivity.this,
                    AdminDashboardActivity.class
            );

        } else {

            intent = new Intent(
                    RegisterActivity.this,
                    UserDashboardActivity.class
            );
        }

        startActivity(intent);
        finish();
    }

    // --------------------------------------------------
    // LOADING STATE
    // --------------------------------------------------

    private void setRegisterLoading(boolean loading) {

        isLoading = loading;

        btnPrimary.setEnabled(!loading);
        btnGoogleSignIn.setEnabled(!loading);

        rgRole.setEnabled(!loading);
        rbUser.setEnabled(!loading);
        rbAdmin.setEnabled(!loading);

        if (loading) {

            btnPrimary.setText("Please wait...");

        } else {

            updatePrimaryButtonText();
        }
    }

    private void updatePrimaryButtonText() {

        if ("Admin".equals(selectedRole)) {

            btnPrimary.setText("Create Admin Account");

        } else {

            btnPrimary.setText("Create Account");
        }
    }

    // --------------------------------------------------
    // ERROR MESSAGE
    // --------------------------------------------------

    private void showError(String message) {

        setRegisterLoading(false);

        Toast.makeText(
                RegisterActivity.this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }
}
