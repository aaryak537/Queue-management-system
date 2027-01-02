package com.example.flowq;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.ImageView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.Task;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class ProfileActivity extends AppCompatActivity {

    private ImageView btnBack;
    private ImageView btnEditProfile;
    private ImageView ivProfileImage;
    private ImageView btnChangePhoto;

    private TextView tvProfileName;
    private TextView tvProfileEmail;
    private TextView tvEditDetails;
    private TextView btnLogout;

    private View rowMyTokens;
    private View rowNotificationSettings;
    private View rowTerms;
    private View rowPrivacy;
    private View rowAboutFlowQ;

    private Switch switchNotifications;

    private FirebaseAuth auth;
    private FirebaseUser currentUser;
    private DatabaseReference userRef;

    private ActivityResultLauncher<String[]> imagePicker;

    private boolean loadingNotificationPreference = false;
    private boolean uploadingImage = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        initializeViews();

        if (!initializeFirebase()) {
            return;
        }

        initializeImagePicker();
        setupClickListeners();
    }

    private void initializeViews() {
        btnBack = findViewById(R.id.btnBack);
        btnEditProfile = findViewById(R.id.btnEditProfile);

        ivProfileImage = findViewById(R.id.ivProfileImage);
        btnChangePhoto = findViewById(R.id.btnChangePhoto);

        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvEditDetails = findViewById(R.id.tvEditDetails);

        btnLogout = findViewById(R.id.btnLogout);

        rowMyTokens = findViewById(R.id.rowMyTokens);
        rowNotificationSettings =
                findViewById(R.id.rowNotificationSettings);

        rowTerms = findViewById(R.id.rowTerms);
        rowPrivacy = findViewById(R.id.rowPrivacy);
        rowAboutFlowQ = findViewById(R.id.rowAboutFlowQ);

        switchNotifications =
                findViewById(R.id.switchNotifications);
    }

    private boolean initializeFirebase() {
        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();

        if (currentUser == null) {
            Toast.makeText(
                    this,
                    "Please login again.",
                    Toast.LENGTH_SHORT
            ).show();

            navigateToLogin();
            return false;
        }

        userRef = FirebaseDatabase.getInstance("https://queue-73708-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Users")
                .child(currentUser.getUid());

        return true;
    }

    private void initializeImagePicker() {
        imagePicker = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                new ActivityResultCallback<Uri>() {
                    @Override
                    public void onActivityResult(Uri uri) {
                        if (uri == null) {
                            return;
                        }

                        try {
                            getContentResolver()
                                    .takePersistableUriPermission(
                                            uri,
                                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                                    );
                        } catch (Exception ignored) {
                            // The selected URI can still be used for this upload.
                        }

                        uploadAndSaveProfileImage(uri);
                    }
                }
        );
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (auth == null) {
            return;
        }

        currentUser = auth.getCurrentUser();

        if (currentUser == null) {
            navigateToLogin();
            return;
        }

        loadUserProfile();
    }

    private void loadUserProfile() {
        if (currentUser == null || userRef == null) {
            return;
        }

        String email = currentUser.getEmail();

        if (email != null) {
            tvProfileEmail.setText(email);
        }

        String authName = currentUser.getDisplayName();

        if (authName != null && !authName.trim().isEmpty()) {
            tvProfileName.setText(authName);
        }

        userRef.addListenerForSingleValueEvent(
                new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snapshot) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }

                        if (!snapshot.exists()) {
                            displayProfileImage(null);
                            setNotificationPreference(true);
                            return;
                        }

                        String name = snapshot.child("fullName")
                                .getValue(String.class);

                        String emailFromDatabase = snapshot.child("email")
                                .getValue(String.class);

                        String imageUrl = snapshot.child("profileImageUri")
                                .getValue(String.class);

                        Boolean notifications = snapshot.child(
                                "notificationsEnabled"
                        ).getValue(Boolean.class);

                        if (name != null && !name.trim().isEmpty()) {
                            tvProfileName.setText(name);
                        }

                        if (emailFromDatabase != null
                                && !emailFromDatabase.trim().isEmpty()) {
                            tvProfileEmail.setText(emailFromDatabase);
                        }

                        displayProfileImage(imageUrl);

                        setNotificationPreference(
                                notifications == null || notifications
                        );
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {
                        Toast.makeText(
                                ProfileActivity.this,
                                "Unable to load profile: "
                                        + error.getMessage(),
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }

    private void setNotificationPreference(boolean enabled) {
        loadingNotificationPreference = true;
        switchNotifications.setChecked(enabled);
        loadingNotificationPreference = false;
    }

    private void setupClickListeners() {
        btnBack.setOnClickListener(v -> finish());

        btnEditProfile.setOnClickListener(v -> openEditProfile());

        tvEditDetails.setOnClickListener(v -> openEditProfile());

        btnChangePhoto.setOnClickListener(v -> openGallery());

        rowMyTokens.setOnClickListener(v -> openMyTokens());

        rowNotificationSettings.setOnClickListener(v ->
                switchNotifications.setChecked(
                        !switchNotifications.isChecked()
                )
        );

        switchNotifications.setOnCheckedChangeListener(
                new CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(
                            CompoundButton buttonView,
                            boolean isChecked) {

                        if (loadingNotificationPreference
                                || userRef == null) {
                            return;
                        }

                        switchNotifications.setEnabled(false);

                        userRef.child("notificationsEnabled")
                                .setValue(isChecked)
                                .addOnCompleteListener(
                                        new OnCompleteListener<Void>() {
                                            @Override
                                            public void onComplete(
                                                    Task<Void> task) {

                                                switchNotifications.setEnabled(true);

                                                if (task.isSuccessful()) {
                                                    Toast.makeText(
                                                            ProfileActivity.this,
                                                            isChecked
                                                                    ? "Notifications enabled"
                                                                    : "Notifications disabled",
                                                            Toast.LENGTH_SHORT
                                                    ).show();
                                                } else {
                                                    loadingNotificationPreference = true;
                                                    switchNotifications.setChecked(
                                                            !isChecked
                                                    );
                                                    loadingNotificationPreference = false;

                                                    Toast.makeText(
                                                            ProfileActivity.this,
                                                            "Unable to update notification settings",
                                                            Toast.LENGTH_SHORT
                                                    ).show();
                                                }
                                            }
                                        }
                                );
                    }
                }
        );

        rowTerms.setOnClickListener(v -> {
            startActivity(new Intent(
                    ProfileActivity.this,
                    TermsActivity.class
            ));
        });

        rowPrivacy.setOnClickListener(v -> {
            startActivity(new Intent(
                    ProfileActivity.this,
                    PrivacyActivity.class
            ));
        });

        rowAboutFlowQ.setOnClickListener(v -> {
            startActivity(new Intent(
                    ProfileActivity.this,
                    AboutActivity.class
            ));
        });

        btnLogout.setOnClickListener(v -> {
            startActivity(new Intent(
                    ProfileActivity.this,
                    LogoutActivity.class
            ));
        });
    }

    private void openEditProfile() {
        startActivity(new Intent(
                ProfileActivity.this,
                EditProfileActivity.class
        ));
    }

    private void openMyTokens() {
        // The existing HistoryActivity displays the customer's token records.
        startActivity(new Intent(
                ProfileActivity.this,
                HistoryActivity.class
        ));
    }

    private void openGallery() {
        if (uploadingImage) {
            return;
        }

        imagePicker.launch(new String[]{"image/*"});
    }

    private void uploadAndSaveProfileImage(Uri imageUri) {
        if (userRef == null || uploadingImage) {
            return;
        }

        uploadingImage = true;

        btnChangePhoto.setEnabled(false);

        CloudinaryUploader.uploadImage(
                ProfileActivity.this,
                imageUri,
                new CloudinaryUploader.UploadCallback() {
                    @Override
                    public void onSuccess(String secureUrl) {
                        if (secureUrl == null
                                || secureUrl.trim().isEmpty()) {
                            finishImageUpload();

                            Toast.makeText(
                                    ProfileActivity.this,
                                    "Invalid image URL received.",
                                    Toast.LENGTH_SHORT
                            ).show();
                            return;
                        }

                        userRef.child("profileImageUri")
                                .setValue(secureUrl)
                                .addOnCompleteListener(task -> {
                                    finishImageUpload();

                                    if (task.isSuccessful()) {
                                        displayProfileImage(secureUrl);

                                        Toast.makeText(
                                                ProfileActivity.this,
                                                "Profile picture updated",
                                                Toast.LENGTH_SHORT
                                        ).show();
                                    } else {
                                        Toast.makeText(
                                                ProfileActivity.this,
                                                "Image uploaded, but profile could not be updated.",
                                                Toast.LENGTH_LONG
                                        ).show();
                                        loadSavedProfileImage();
                                    }
                                });
                    }

                    @Override
                    public void onFailure(String message) {
                        finishImageUpload();

                        Toast.makeText(
                                ProfileActivity.this,
                                message == null
                                        ? "Image upload failed."
                                        : message,
                                Toast.LENGTH_LONG
                        ).show();

                        loadSavedProfileImage();
                    }
                }
        );
    }

    private void finishImageUpload() {
        uploadingImage = false;
        btnChangePhoto.setEnabled(true);
    }

    private void displayProfileImage(String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            ivProfileImage.setImageResource(R.drawable.ic_person);
            return;
        }

        Glide.with(this)
                .load(imageUrl)
                .placeholder(R.drawable.ic_person)
                .error(R.drawable.ic_person)
                .centerCrop()
                .into(ivProfileImage);
    }

    private void loadSavedProfileImage() {
        if (userRef == null) {
            displayProfileImage(null);
            return;
        }

        userRef.child("profileImageUri")
                .addListenerForSingleValueEvent(
                        new ValueEventListener() {
                            @Override
                            public void onDataChange(DataSnapshot snapshot) {
                                displayProfileImage(
                                        snapshot.getValue(String.class)
                                );
                            }

                            @Override
                            public void onCancelled(DatabaseError error) {
                                displayProfileImage(null);
                            }
                        }
                );
    }

    private void navigateToLogin() {
        Intent intent = new Intent(
                ProfileActivity.this,
                LoginActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);
        finish();
    }
}