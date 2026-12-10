package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.text.TextUtils;
import android.util.Log;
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
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.GoogleAuthProvider;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.MutableData;
import com.google.firebase.database.Transaction;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;

import java.util.HashMap;
import java.util.Map;

import static com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL;

public class RegisterActivity extends AppCompatActivity {

    private FirebaseAuth mAuth;
    private DatabaseReference usersRef;
    private DatabaseReference adminCodesRef;
    private DatabaseReference adminRef;
    private CredentialManager credentialManager;

    private RadioGroup rgRole;

    private RadioButton rbUser;
    private RadioButton rbAdmin;

    private EditText etAdminNumber;
    private EditText etFullName;
    private EditText etEmailAddress;
    private EditText etMobileNumber;
    private EditText etPassword;
    private EditText etConfirmPassword;

    // =========================================
    // BUTTONS
    // =========================================

    private Button btnPrimary;
    private Button btnGoogleSignIn;

    // =========================================
    // TEXT VIEWS
    // =========================================

    private TextView tvSecondary;
    private TextView tvTitle;
    private TextView tvSubtitle;

    // =========================================
    // VARIABLES
    // =========================================

    private String selectedRole = "Customer";

    private boolean isLoading = false;


    // =========================================
    // ON CREATE
    // =========================================

    @Override
    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_register);

        // Firebase initialization
        mAuth = FirebaseAuth.getInstance();

        usersRef = FirebaseDatabase.getInstance()
                .getReference("Users");

        adminCodesRef = FirebaseDatabase.getInstance()
                .getReference("AdminCodes");

        adminRef = FirebaseDatabase.getInstance()
                .getReference("Admin");

        credentialManager = CredentialManager.create(this);

        // Role selector
        rgRole = findViewById(R.id.rgRole);

        rbUser = findViewById(R.id.rbUser);
        rbAdmin = findViewById(R.id.rbAdmin);

        // Input fields
        etAdminNumber = findViewById(R.id.et_admin_number);

        etFullName = findViewById(R.id.et_full_name);

        etEmailAddress = findViewById(R.id.et_email_address);

        etMobileNumber = findViewById(R.id.et_mobile_number);

        etPassword = findViewById(R.id.et_password);

        etConfirmPassword = findViewById(R.id.et_confirm_password);

        // Buttons
        btnPrimary = findViewById(R.id.btnPrimary);

        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn);

        // Text views
        tvSecondary = findViewById(R.id.tvSecondary);

        tvTitle = findViewById(R.id.tvTitle);

        tvSubtitle = findViewById(R.id.tvSubtitle);

        // Initial state
        selectedRole = "Customer";

        rbUser.setChecked(true);

        etAdminNumber.setVisibility(View.GONE);

        updateRoleAppearance(false);

        updatePrimaryButtonText();

        // Listeners
        setupListeners();
    }


    // =========================================
    // SETUP LISTENERS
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

                            etAdminNumber.setVisibility(View.VISIBLE);

                            updateRoleAppearance(true);

                        } else if (checkedId == R.id.rbUser) {

                            selectedRole = "Customer";

                            etAdminNumber.setText("");

                            etAdminNumber.setVisibility(View.GONE);

                            updateRoleAppearance(false);
                        }

                        updatePrimaryButtonText();
                    }
                }
        );


        // Create account button
        btnPrimary.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {

                        registerUser();
                    }
                }
        );


        // Google registration
        btnGoogleSignIn.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {

                        signInWithGoogle();
                    }
                }
        );


        // Already have account - Login
        tvSecondary.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {

                        Intent intent = new Intent(
                                RegisterActivity.this,
                                LoginActivity.class
                        );

                        startActivity(intent);

                        finish();
                    }
                }
        );
    }


    // =========================================
    // ROLE CARD APPEARANCE
    // =========================================

    private void updateRoleAppearance(boolean adminSelected) {

        int selectedTextColor =
                ContextCompat.getColor(this, R.color.white);

        int unselectedTextColor =
                android.graphics.Color.parseColor("#555C85");

        int unselectedIconColor =
                android.graphics.Color.parseColor("#6254D9");


        if (adminSelected) {

            // Admin selected
            rbAdmin.setBackgroundResource(
                    R.drawable.bg_role_selected
            );

            rbAdmin.setTextColor(selectedTextColor);

            rbAdmin.setCompoundDrawableTintList(
                    android.content.res.ColorStateList.valueOf(
                            selectedTextColor
                    )
            );


            // Customer unselected
            rbUser.setBackgroundResource(
                    R.drawable.bg_role_unselected
            );

            rbUser.setTextColor(unselectedTextColor);

            rbUser.setCompoundDrawableTintList(
                    android.content.res.ColorStateList.valueOf(
                            unselectedIconColor
                    )
            );


            tvTitle.setText("Admin Registration");

            tvSubtitle.setText(
                    "Create your account to manage FlowQ operations."
            );

        } else {

            // Customer selected
            rbUser.setBackgroundResource(
                    R.drawable.bg_role_selected
            );

            rbUser.setTextColor(selectedTextColor);

            rbUser.setCompoundDrawableTintList(
                    android.content.res.ColorStateList.valueOf(
                            selectedTextColor
                    )
            );


            // Admin unselected
            rbAdmin.setBackgroundResource(
                    R.drawable.bg_role_unselected
            );

            rbAdmin.setTextColor(unselectedTextColor);

            rbAdmin.setCompoundDrawableTintList(
                    android.content.res.ColorStateList.valueOf(
                            unselectedIconColor
                    )
            );


            tvTitle.setText("Create Your Account");

            tvSubtitle.setText(
                    "Join FlowQ and make every minute count."
            );
        }
    }


    // =========================================
    // ADMIN NUMBER VALIDATION
    // =========================================

    private boolean validateAdminNumberFormat() {

        if (!"Admin".equals(selectedRole)) {

            return true;
        }

        String adminNumber = etAdminNumber.getText()
                .toString()
                .trim();

        if (TextUtils.isEmpty(adminNumber)
                || !adminNumber.matches("[A-Za-z0-9]{24,64}")) {

            etAdminNumber.setError(
                    "Enter a valid Admin Number"
            );

            etAdminNumber.requestFocus();

            return false;
        }

        return true;
    }


    // =========================================
    // EMAIL REGISTRATION
    // =========================================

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


        // Admin number validation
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
        final String finalMobile =
                normalizePhoneNumber(mobile);

        if (finalMobile == null) {

            etMobileNumber.setError(
                    "Enter a valid mobile number"
            );

            etMobileNumber.requestFocus();

            return;
        }


        // Password validation
        if (TextUtils.isEmpty(password)
                || password.length() < 6) {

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


        // Store selected role
        final String finalRole = selectedRole;

        final String finalFullName = fullName;

        final String finalEmail = email;

        final String finalAdminNumber = adminNumber;


        setRegisterLoading(true);


        // Firebase email registration
        mAuth.createUserWithEmailAndPassword(
                finalEmail,
                password
        ).addOnCompleteListener(
                this,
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

                        } else if (task.getException()
                                instanceof FirebaseAuthUserCollisionException) {

                            // Authentication may already exist from an earlier
                            // attempt where the Realtime Database profile failed.
                            recoverExistingAuthAccount(
                                    finalFullName,
                                    finalEmail,
                                    finalMobile,
                                    finalRole,
                                    finalAdminNumber,
                                    password
                            );

                        } else {

                            String message =
                                    task.getException() != null
                                            ? task.getException().getMessage()
                                            : "Registration failed.";

                            showError(message);
                        }
                    }
                }
        );
    }


    // =========================================
    // GOOGLE REGISTRATION
    // =========================================

    private void signInWithGoogle() {

        if (isLoading) {
            return;
        }


        // Admin validation
        if (!validateAdminNumberFormat()) {
            return;
        }


        // Phone validation
        final String phone = normalizePhoneNumber(
                etMobileNumber.getText()
                        .toString()
                        .trim()
        );

        if (phone == null) {

            etMobileNumber.setError(
                    "Enter a valid mobile number"
            );

            etMobileNumber.requestFocus();

            return;
        }


        final String requestedRole = selectedRole;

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


    // =========================================
    // HANDLE GOOGLE CREDENTIAL
    // =========================================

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


    // =========================================
    // FIREBASE GOOGLE AUTHENTICATION
    // =========================================

    private void firebaseAuthWithGoogle(
            String idToken,
            final String phone,
            final String adminNumber,
            final String requestedRole) {


        AuthCredential credential =
                GoogleAuthProvider.getCredential(
                        idToken,
                        null
                );


        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(
                        this,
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
                        }
                );
    }


    // =========================================
    // CHECK EXISTING GOOGLE USER
    // =========================================

    private void checkGoogleUserProfile(
            final FirebaseUser user,
            final String phone,
            final String adminNumber,
            final String requestedRole) {


        usersRef.child(user.getUid())
                .get()
                .addOnCompleteListener(
                        this,
                        new OnCompleteListener<DataSnapshot>() {

                            @Override
                            public void onComplete(
                                    @NonNull Task<DataSnapshot> task) {


                                if (!task.isSuccessful()) {

                                    mAuth.signOut();

                                    showError(
                                            "Could not load your FlowQ profile."
                                    );

                                    return;
                                }


                                DataSnapshot snapshot =
                                        task.getResult();


                                // Existing FlowQ profile
                                if (snapshot != null
                                        && snapshot.exists()) {

                                    mAuth.signOut();

                                    showError(
                                            "This Google account is already registered. Please log in instead."
                                    );

                                    return;
                                }


                                // New Google registration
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
                        }
                );
    }


    // =========================================
    // PHONE NUMBER NORMALIZATION
    // =========================================

    private String normalizePhoneNumber(String input) {

        if (TextUtils.isEmpty(input)) {
            return null;
        }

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
    // RECOVER AN AUTH ACCOUNT WITHOUT A PROFILE
    // =========================================

    private void recoverExistingAuthAccount(
            final String name,
            final String email,
            final String phone,
            final String role,
            final String adminNumber,
            String password) {

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this,
                        new OnCompleteListener<AuthResult>() {
                            @Override
                            public void onComplete(
                                    @NonNull Task<AuthResult> task) {

                                if (!task.isSuccessful()) {
                                    showError(
                                            "An account already exists with this email. "
                                                    + "Sign in using its correct password or reset it."
                                    );
                                    return;
                                }

                                FirebaseUser user = mAuth.getCurrentUser();

                                if (user == null) {
                                    showError("Unable to recover the existing account.");
                                    return;
                                }

                                usersRef.child(user.getUid()).get()
                                        .addOnCompleteListener(
                                                RegisterActivity.this,
                                                new OnCompleteListener<DataSnapshot>() {
                                                    @Override
                                                    public void onComplete(
                                                            @NonNull Task<DataSnapshot> profileTask) {

                                                        if (!profileTask.isSuccessful()) {
                                                            showError(
                                                                    "Could not check your existing profile: "
                                                                            + (profileTask.getException() != null
                                                                            ? profileTask.getException().getMessage()
                                                                            : "Unknown database error")
                                                            );
                                                            return;
                                                        }

                                                        DataSnapshot snapshot =
                                                                profileTask.getResult();

                                                        if (snapshot != null && snapshot.exists()) {
                                                            String savedRole =
                                                                    snapshot.child("role").getValue(String.class);
                                                            String savedAdminNumber =
                                                                    snapshot.child("adminNumber").getValue(String.class);

                                                            if ("Admin".equals(role)
                                                                    && "Admin".equals(savedRole)
                                                                    && adminNumber.equals(savedAdminNumber)) {

                                                                adminRef.child(user.getUid())
                                                                        .child("active")
                                                                        .setValue(true)
                                                                        .addOnCompleteListener(
                                                                                RegisterActivity.this,
                                                                                new OnCompleteListener<Void>() {
                                                                                    @Override
                                                                                    public void onComplete(
                                                                                            @NonNull Task<Void> activationTask) {
                                                                                        if (activationTask.isSuccessful()) {
                                                                                            finishRegistration("Admin");
                                                                                        } else {
                                                                                            showError(
                                                                                                    "Admin profile exists, but activation could not be completed: "
                                                                                                            + (activationTask.getException() != null
                                                                                                            ? activationTask.getException().getMessage()
                                                                                                            : "Unknown database error")
                                                                                            );
                                                                                        }
                                                                                    }
                                                                                }
                                                                        );
                                                                return;
                                                            }

                                                            mAuth.signOut();
                                                            showError(
                                                                    "This account already has a FlowQ profile. "
                                                                            + "Please log in instead."
                                                            );
                                                            return;
                                                        }

                                                        saveUserProfile(
                                                                user.getUid(),
                                                                name,
                                                                email,
                                                                phone,
                                                                role,
                                                                adminNumber
                                                        );
                                                    }
                                                }
                                        );
                            }
                        }
                );
    }


    // =========================================
    // SAVE PROFILE TO FIREBASE
    // =========================================

    private void saveUserProfile(
            final String uid,
            final String name,
            final String email,
            final String phone,
            final String role,
            final String adminNumber) {

        final Map<String, Object> userData = new HashMap<>();

        userData.put("name", name);
        userData.put("email", email);
        userData.put("phone", phone);
        userData.put("role", role);

        if ("Admin".equalsIgnoreCase(role)) {

            if (TextUtils.isEmpty(adminNumber)
                    || !adminNumber.matches("[A-Za-z0-9]{24,64}")) {
                showError("Enter a valid Admin Number.");
                return;
            }

            userData.put("adminNumber", adminNumber);

            // A one-time Admin Number must be claimed before the profile
            // can be written. The Firebase rules must protect AdminCodes.
            claimAdminNumber(
                    adminNumber,
                    uid,
                    new Runnable() {
                        @Override
                        public void run() {
                            writeUserProfile(uid, userData, role);
                        }
                    }
            );

        } else {
            writeUserProfile(uid, userData, role);
        }
    }


    // =========================================
    // CLAIM ADMIN NUMBER (ONE ACCOUNT ONLY)
    // =========================================

    private void claimAdminNumber(
            final String adminNumber,
            final String uid,
            final Runnable onClaimed) {

        adminCodesRef.child(adminNumber).runTransaction(
                new Transaction.Handler() {

                    @NonNull
                    @Override
                    public Transaction.Result doTransaction(
                            @NonNull MutableData currentData) {

                        if (!currentData.exists()) {
                            return Transaction.abort();
                        }

                        Boolean active =
                                currentData.child("active")
                                        .getValue(Boolean.class);

                        if (active == null || !active) {
                            return Transaction.abort();
                        }

                        String claimedBy =
                                currentData.child("claimedBy")
                                        .getValue(String.class);

                        // Allow the same UID to retry after an interrupted
                        // profile save, but never allow another UID to reuse it.
                        if (claimedBy != null && !uid.equals(claimedBy)) {
                            return Transaction.abort();
                        }

                        currentData.child("claimedBy").setValue(uid);
                        return Transaction.success(currentData);
                    }

                    @Override
                    public void onComplete(
                            DatabaseError error,
                            boolean committed,
                            DataSnapshot currentData) {

                        if (error != null) {
                            Log.e("FLOWQ_REGISTER",
                                    "Admin Number claim failed", error.toException());

                            showError(
                                    "Admin verification failed: "
                                            + error.getMessage()
                            );
                            return;
                        }

                        if (!committed) {
                            showError(
                                    "Invalid or already-used Admin Number. "
                                            + "Contact the FlowQ administrator."
                            );
                            return;
                        }

                        onClaimed.run();
                    }
                },
                false
        );
    }


    // =========================================
    // WRITE PROFILE AND ACTIVATE ADMIN
    // =========================================

    private void writeUserProfile(
            final String uid,
            Map<String, Object> userData,
            final String role) {

        usersRef.child(uid)
                .setValue(userData)
                .addOnCompleteListener(
                        this,
                        new OnCompleteListener<Void>() {

                            @Override
                            public void onComplete(
                                    @NonNull Task<Void> task) {

                                if (!task.isSuccessful()) {

                                    String reason =
                                            task.getException() != null
                                                    ? task.getException().getMessage()
                                                    : "Unknown database error";

                                    Log.e("FLOWQ_REGISTER",
                                            "Profile save failed: " + reason,
                                            task.getException());

                                    showError(
                                            "Profile save failed: " + reason
                                    );
                                    return;
                                }

                                if ("Admin".equalsIgnoreCase(role)) {

                                    // The profile now exists, so rules can
                                    // verify its Admin role and claimed code.
                                    adminRef.child(uid)
                                            .child("active")
                                            .setValue(true)
                                            .addOnCompleteListener(
                                                    RegisterActivity.this,
                                                    new OnCompleteListener<Void>() {
                                                        @Override
                                                        public void onComplete(
                                                                @NonNull Task<Void> adminTask) {

                                                            if (!adminTask.isSuccessful()) {
                                                                String reason =
                                                                        adminTask.getException() != null
                                                                                ? adminTask.getException().getMessage()
                                                                                : "Unknown database error";

                                                                Log.e("FLOWQ_REGISTER",
                                                                        "Admin activation failed: " + reason,
                                                                        adminTask.getException());

                                                                showError(
                                                                        "Profile saved, but Admin activation failed: "
                                                                                + reason
                                                                );
                                                                return;
                                                            }

                                                            finishRegistration(role);
                                                        }
                                                    }
                                            );

                                } else {
                                    finishRegistration(role);
                                }
                            }
                        }
                );
    }


    private void finishRegistration(String role) {

        Toast.makeText(
                RegisterActivity.this,
                "Account created and profile saved!",
                Toast.LENGTH_SHORT
        ).show();

        openDashboard(role);
    }


    // =========================================
    // DASHBOARD NAVIGATION
    // =========================================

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


    // =========================================
    // LOADING STATE
    // =========================================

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


    // =========================================
    // DYNAMIC BUTTON TEXT
    // =========================================

    private void updatePrimaryButtonText() {

        if ("Admin".equals(selectedRole)) {

            btnPrimary.setText(
                    "Create Admin Account  →"
            );

        } else {

            btnPrimary.setText(
                    "Create Account  →"
            );
        }
    }


    // =========================================
    // ERROR HANDLING
    // =========================================

    private void showError(String message) {

        setRegisterLoading(false);


        Toast.makeText(
                RegisterActivity.this,
                message,
                Toast.LENGTH_LONG
        ).show();
    }

}
