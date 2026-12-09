package com.example.flowq;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.Task;

import com.bumptech.glide.Glide;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

public class ProfileActivity extends AppCompatActivity {

    // Views
    private ImageView btnBack, btnEditProfile;
    private ImageView ivProfileImage, btnChangePhoto;

    private TextView tvProfileName, tvProfileEmail;
    private TextView tvEditDetails, btnLogout;

    private View rowMyTokens;
    private View rowTerms, rowPrivacy, rowAboutFlowQ;

    private Switch switchNotifications;

    // Firebase
    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;
    private DatabaseReference userRef;

    // Image picker
    private ActivityResultLauncher<String[]> imagePicker;

    private String userName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        initializeViews();

        if (!initializeFirebase()) {
            return;
        }

        initializeImagePicker();

        loadUserProfile();

        setupClickListeners();
    }

    // Initialize XML views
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
        rowTerms = findViewById(R.id.rowTerms);
        rowPrivacy = findViewById(R.id.rowPrivacy);
        rowAboutFlowQ = findViewById(R.id.rowAboutFlowQ);

        switchNotifications = findViewById(R.id.switchNotifications);
    }

    // Initialize Firebase
    private boolean initializeFirebase() {

        mAuth = FirebaseAuth.getInstance();
        currentUser = mAuth.getCurrentUser();

        userRef = FirebaseDatabase.getInstance()
                .getReference("Users")
                .child(currentUser.getUid());

        return true;
    }

    // Load logged-in user's profile
    private void loadUserProfile() {

        if (currentUser == null || userRef == null) {
            return;
        }

        // Display email from Firebase Authentication
        String authEmail = currentUser.getEmail();

        if (authEmail != null) {
            tvProfileEmail.setText(authEmail);
        }

        // Display name from Firebase Authentication
        String authName = currentUser.getDisplayName();

        if (authName != null && !authName.isEmpty()) {
            userName = authName;
            tvProfileName.setText(authName);
        }

        // Load additional profile details from Realtime Database
        userRef.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(DataSnapshot snapshot) {

                        if (!snapshot.exists()) {

                            attachNotificationListener(true);
                            return;
                        }

                        String name = snapshot.child("fullName")
                                .getValue(String.class);

                        String email = snapshot.child("email")
                                .getValue(String.class);

                        Boolean notifications = snapshot.child(
                                "notificationsEnabled"
                        ).getValue(Boolean.class);

                        String imageUri = snapshot.child(
                                "profileImageUri"
                        ).getValue(String.class);

                        // Profile name
                        if (name != null && !name.trim().isEmpty()) {

                            userName = name;
                            tvProfileName.setText(name);
                        }

                        // Profile email
                        if (email != null && !email.trim().isEmpty()) {
                            tvProfileEmail.setText(email);
                        }

                        // Profile image (Cloudinary HTTPS URL)
                        displayProfileImage(imageUri);

                        // Notifications
                        attachNotificationListener(
                                notifications == null || notifications
                        );
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {

                        Toast.makeText(
                                ProfileActivity.this,
                                "Unable to load profile",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }

    // Notification ON/OFF functionality
    private void attachNotificationListener(boolean enabled) {

        switchNotifications.setOnCheckedChangeListener(null);

        switchNotifications.setChecked(enabled);

        switchNotifications.setOnCheckedChangeListener(
                new CompoundButton.OnCheckedChangeListener() {

                    @Override
                    public void onCheckedChanged(
                            CompoundButton buttonView,
                            boolean isChecked) {

                        if (userRef == null) {
                            return;
                        }

                        userRef.child("notificationsEnabled")
                                .setValue(isChecked)
                                .addOnFailureListener(
                                        new OnFailureListener() {

                                            @Override
                                            public void onFailure(
                                                    Exception e) {

                                                Toast.makeText(
                                                        ProfileActivity.this,
                                                        "Unable to update notification settings",
                                                        Toast.LENGTH_SHORT
                                                ).show();
                                            }
                                        }
                                );
                    }
                }
        );
    }

    // Initialize gallery image picker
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

                        } catch (Exception e) {
                            // Continue with the selected image.
                        }

                        ivProfileImage.setImageURI(uri);
                        uploadAndSaveProfileImage(uri);
                    }
                }
        );
    }

    // Open gallery
    private void openGallery() {

        imagePicker.launch(new String[]{"image/*"});
    }

    // Upload selected image to Cloudinary and save its secure URL in Firebase.
    private void uploadAndSaveProfileImage(Uri imageUri) {

        if (userRef == null) {
            Toast.makeText(
                    ProfileActivity.this,
                    "Unable to access your profile",
                    Toast.LENGTH_SHORT
            ).show();
            return;
        }

        CloudinaryUploader.uploadImage(
                ProfileActivity.this,
                imageUri,
                new CloudinaryUploader.UploadCallback() {

                    @Override
                    public void onSuccess(String secureUrl) {

                        userRef.child("profileImageUri")
                                .setValue(secureUrl)
                                .addOnCompleteListener(
                                        new OnCompleteListener<Void>() {

                                            @Override
                                            public void onComplete(Task<Void> task) {

                                                if (task.isSuccessful()) {
                                                    displayProfileImage(secureUrl);

                                                    Toast.makeText(
                                                            ProfileActivity.this,
                                                            "Profile picture updated",
                                                            Toast.LENGTH_SHORT
                                                    ).show();
                                                } else {
                                                    loadSavedProfileImage();
                                                    Toast.makeText(
                                                            ProfileActivity.this,
                                                            "Image uploaded, but profile could not be updated",
                                                            Toast.LENGTH_SHORT
                                                    ).show();
                                                }
                                            }
                                        }
                                );
                    }

                    @Override
                    public void onFailure(String message) {
                        loadSavedProfileImage();
                        Toast.makeText(
                                ProfileActivity.this,
                                message,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
    }

    // Display a saved Cloudinary image URL.
    private void displayProfileImage(String imageUrl) {

        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            ivProfileImage.setImageResource(R.drawable.ic_person);
            return;
        }

        Glide.with(ProfileActivity.this)
                .load(imageUrl)
                .placeholder(R.drawable.ic_person)
                .error(R.drawable.ic_person)
                .centerCrop()
                .into(ivProfileImage);
    }

    // Reload the saved image if an upload or database update fails.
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

    // Refresh profile details when returning from Edit Profile.
    @Override
    protected void onResume() {
        super.onResume();

        if (currentUser != null && userRef != null) {
            currentUser.reload().addOnCompleteListener(
                    new OnCompleteListener<Void>() {

                        @Override
                        public void onComplete(Task<Void> task) {
                            if (task.isSuccessful()) {
                                currentUser = mAuth.getCurrentUser();
                            }
                            loadUserProfile();
                        }
                    }
            );
        }
    }

    // Setup all click listeners
    private void setupClickListeners() {

        // Back button
        btnBack.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                finish();
            }
        });

        // Edit profile icon
        btnEditProfile.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                showEditProfileDialog();
            }
        });

        // Edit profile text
        tvEditDetails.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                showEditProfileDialog();
            }
        });

        // Change profile picture
        btnChangePhoto.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                openGallery();
            }
        });

        // My Tokens
        rowMyTokens.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                openMyTokens();
            }
        });

        // Terms and Conditions
        rowTerms.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                showTermsAndConditions();
            }
        });

        // Privacy Policy
        rowPrivacy.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                showPrivacyPolicy();
            }
        });

        // About FlowQ
        rowAboutFlowQ.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                showAboutFlowQ();
            }
        });

        // Separate Logout screen
        btnLogout.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                openLogoutScreen();
            }
        });
    }

    // Edit profile dialog
    private void showEditProfileDialog() {

        EditText etName = new EditText(this);

        etName.setHint("Enter your full name");
        etName.setSingleLine(true);
        etName.setText(userName);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(50, 20, 50, 10);

        layout.addView(etName);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Edit Profile")
                .setMessage("Update your profile name")
                .setView(layout)
                .setPositiveButton("Save", null)
                .setNegativeButton("Cancel", null)
                .create();

        dialog.setOnShowListener(
                new android.content.DialogInterface.OnShowListener() {

                    @Override
                    public void onShow(
                            android.content.DialogInterface dialogInterface) {

                        dialog.getButton(
                                AlertDialog.BUTTON_POSITIVE
                        ).setOnClickListener(new View.OnClickListener() {

                            @Override
                            public void onClick(View v) {

                                String updatedName = etName.getText()
                                        .toString().trim();

                                if (updatedName.isEmpty()) {

                                    etName.setError(
                                            "Please enter your name"
                                    );

                                    return;
                                }

                                updateProfileName(updatedName);

                                dialog.dismiss();
                            }
                        });
                    }
                }
        );

        dialog.show();
    }

    // Update name in Firebase Authentication and Realtime Database
    private void updateProfileName(String updatedName) {

        if (currentUser == null || userRef == null) {
            return;
        }

        UserProfileChangeRequest profileUpdates =
                new UserProfileChangeRequest.Builder()
                        .setDisplayName(updatedName)
                        .build();

        currentUser.updateProfile(profileUpdates)
                .addOnCompleteListener(
                        new OnCompleteListener<Void>() {

                            @Override
                            public void onComplete(Task<Void> task) {

                                if (!task.isSuccessful()) {

                                    Toast.makeText(
                                            ProfileActivity.this,
                                            "Unable to update profile",
                                            Toast.LENGTH_SHORT
                                    ).show();

                                    return;
                                }

                                userRef.child("fullName")
                                        .setValue(updatedName)
                                        .addOnCompleteListener(
                                                new OnCompleteListener<Void>() {

                                                    @Override
                                                    public void onComplete(
                                                            Task<Void> dbTask) {

                                                        if (dbTask.isSuccessful()) {

                                                            userName = updatedName;

                                                            tvProfileName.setText(
                                                                    updatedName
                                                            );

                                                            Toast.makeText(
                                                                    ProfileActivity.this,
                                                                    "Profile updated successfully",
                                                                    Toast.LENGTH_SHORT
                                                            ).show();

                                                        } else {

                                                            Toast.makeText(
                                                                    ProfileActivity.this,
                                                                    "Unable to save profile",
                                                                    Toast.LENGTH_SHORT
                                                            ).show();
                                                        }
                                                    }
                                                }
                                        );
                            }
                        }
                );
    }

    // Open My Tokens screen
    private void openMyTokens() {

       // Intent intent = new Intent(
       //         ProfileActivity.this,
      //          MyTokensActivity.class
      //  );
      //  startActivity(intent);
    }

    // Open Terms and Conditions
    private void showTermsAndConditions() {

        Intent intent = new Intent(
                ProfileActivity.this,
                TermsActivity.class
        );

        startActivity(intent);
    }

    // Open Privacy Policy
    private void showPrivacyPolicy() {

        Intent intent = new Intent(
                ProfileActivity.this,
                PrivacyActivity.class
        );

        startActivity(intent);
    }

    // Open About FlowQ
    private void showAboutFlowQ() {

        Intent intent = new Intent(
                ProfileActivity.this,
                AboutActivity.class
        );
        startActivity(intent);
    }

    // Open separate Logout screen
    private void openLogoutScreen() {

        Intent intent = new Intent(
                ProfileActivity.this,
                LogoutActivity.class
        );
        startActivity(intent);
    }
}