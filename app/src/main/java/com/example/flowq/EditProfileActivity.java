package com.example.flowq;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.tasks.OnCompleteListener;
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

import java.util.HashMap;
import java.util.Map;

public class EditProfileActivity extends AppCompatActivity {

    private ImageButton btnBack;

    private ImageView ivEditProfileImage;

    private TextView btnChangePhoto;
    private TextView tvEditEmail;

    private EditText etFullName;

    private Button btnSaveChanges;

    private FirebaseAuth mAuth;
    private FirebaseUser currentUser;
    private DatabaseReference userRef;

    private ActivityResultLauncher<String[]> imagePicker;

    private Uri selectedImageUri;

    private String originalImageUri = "";
    private String originalName = "";

    private boolean isSaving = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);

        initializeViews();

        if (!initializeFirebase()) {
            return;
        }

        initializeImagePicker();

        loadUserDetails();

        setupClickListeners();
    }

    // Initialize XML views
    private void initializeViews() {

        btnBack = findViewById(R.id.btnBack);

        ivEditProfileImage = findViewById(
                R.id.ivEditProfileImage
        );

        btnChangePhoto = findViewById(
                R.id.btnChangePhoto
        );

        etFullName = findViewById(
                R.id.etFullName
        );

        tvEditEmail = findViewById(
                R.id.tvEditEmail
        );

        btnSaveChanges = findViewById(
                R.id.btnSaveChanges
        );
    }

    // Initialize Firebase
    private boolean initializeFirebase() {

        mAuth = FirebaseAuth.getInstance();

        currentUser = mAuth.getCurrentUser();

        if (currentUser == null) {

            navigateToLogin();

            return false;
        }

        userRef = FirebaseDatabase.getInstance("https://queue-73708-default-rtdb.asia-southeast1.firebasedatabase.app")
                .getReference("Users")
                .child(currentUser.getUid());

        return true;
    }

    // Load existing user details
    private void loadUserDetails() {

        if (currentUser == null || userRef == null) {
            return;
        }

        // Email from Firebase Authentication
        String email = currentUser.getEmail();

        if (email != null) {
            tvEditEmail.setText(email);
        }

        // Name from Firebase Authentication
        String authName = currentUser.getDisplayName();

        if (authName != null) {

            originalName = authName;

            etFullName.setText(authName);
        }

        userRef.addListenerForSingleValueEvent(
                new ValueEventListener() {

                    @Override
                    public void onDataChange(DataSnapshot snapshot) {

                        if (!snapshot.exists()) {
                            return;
                        }

                        String name = snapshot.child("fullName")
                                .getValue(String.class);

                        String imageUri = snapshot.child(
                                "profileImageUri"
                        ).getValue(String.class);

                        // Load database name
                        if (name != null && !name.trim().isEmpty()) {

                            originalName = name;

                            etFullName.setText(name);
                        }

                        // Load saved profile image
                        if (imageUri != null && !imageUri.isEmpty()) {

                            originalImageUri = imageUri;

                            Glide.with(EditProfileActivity.this)
                                    .load(imageUri)
                                    .placeholder(R.drawable.ic_person)
                                    .error(R.drawable.ic_person)
                                    .centerCrop()
                                    .into(ivEditProfileImage);
                        }
                    }

                    @Override
                    public void onCancelled(DatabaseError error) {

                        Toast.makeText(
                                EditProfileActivity.this,
                                "Unable to load profile details",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }

    // Initialize image picker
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

                            Toast.makeText(
                                    EditProfileActivity.this,
                                    "Unable to access selected image",
                                    Toast.LENGTH_SHORT
                            ).show();

                            return;
                        }

                        selectedImageUri = uri;

                        ivEditProfileImage.setImageURI(uri);
                    }
                }
        );
    }

    // Open gallery
    private void openGallery() {

        imagePicker.launch(new String[]{"image/*"});
    }

    // Setup click listeners
    private void setupClickListeners() {

        btnBack.setOnClickListener(new View.OnClickListener() {

            @Override
            public void onClick(View v) {
                finish();
            }
        });

        btnChangePhoto.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {
                        openGallery();
                    }
                }
        );

        ivEditProfileImage.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {
                        openGallery();
                    }
                }
        );

        btnSaveChanges.setOnClickListener(
                new View.OnClickListener() {

                    @Override
                    public void onClick(View v) {
                        saveProfileChanges();
                    }
                }
        );
    }

    // Save profile changes
    private void saveProfileChanges() {

        if (isSaving) {
            return;
        }

        String updatedName = etFullName.getText()
                .toString()
                .trim();

        if (updatedName.isEmpty()) {

            etFullName.setError("Please enter your full name");

            etFullName.requestFocus();

            return;
        }

        if (currentUser == null || userRef == null) {

            Toast.makeText(
                    this,
                    "User session expired. Please login again.",
                    Toast.LENGTH_SHORT
            ).show();

            navigateToLogin();

            return;
        }

        isSaving = true;

        btnSaveChanges.setEnabled(false);
        btnSaveChanges.setText("Saving...");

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

                                    showSaveError(
                                            "Unable to update profile name"
                                    );

                                    return;
                                }

                                updateDatabase(updatedName);
                            }
                        }
                );
    }

    // Upload selected photo first, then save the secure Cloudinary URL.
    // If no new photo was selected, only the name is updated.
    private void updateDatabase(String updatedName) {

        if (selectedImageUri != null) {

            CloudinaryUploader.uploadImage(
                    EditProfileActivity.this,
                    selectedImageUri,
                    new CloudinaryUploader.UploadCallback() {

                        @Override
                        public void onSuccess(String secureUrl) {
                            saveProfileData(updatedName, secureUrl);
                        }

                        @Override
                        public void onFailure(String message) {
                            showSaveError(message);
                        }
                    }
            );

        } else {
            saveProfileData(updatedName, null);
        }
    }

    // Save only the fields that have changed.
    private void saveProfileData(String updatedName, String imageUrl) {

        Map<String, Object> updates = new HashMap<>();
        updates.put("fullName", updatedName);

        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            updates.put("profileImageUri", imageUrl);
        }

        userRef.updateChildren(updates)
                .addOnCompleteListener(
                        new OnCompleteListener<Void>() {

                            @Override
                            public void onComplete(Task<Void> task) {

                                if (!task.isSuccessful()) {
                                    showSaveError("Unable to save profile details");
                                    return;
                                }

                                originalName = updatedName;

                                if (imageUrl != null) {
                                    originalImageUri = imageUrl;
                                }

                                Toast.makeText(
                                        EditProfileActivity.this,
                                        "Profile updated successfully",
                                        Toast.LENGTH_SHORT
                                ).show();

                                finish();
                            }
                        }
                );
    }

    // Handle save errors
    private void showSaveError(String message) {

        isSaving = false;

        btnSaveChanges.setEnabled(true);
        btnSaveChanges.setText("Save Changes  →");

        Toast.makeText(
                EditProfileActivity.this,
                message,
                Toast.LENGTH_SHORT
        ).show();
    }

    // Navigate to login
    private void navigateToLogin() {

        Intent intent = new Intent(
                EditProfileActivity.this,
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