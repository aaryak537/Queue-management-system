package com.example.flowq;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;
import java.util.Map;

public class ProfileActivity extends AppCompatActivity {

    private ImageView ivProfileImage, btnBack, btnEditProfile, btnChangePhoto;
    private TextView tvProfileName, tvProfileEmail, tvEditDetails, btnLogout;
    private LinearLayout rowMyTokens, rowNotificationSettings, rowAppSettings,
            rowHelpSupport, rowAboutFlowQ;

    private FirebaseAuth auth;
    private DatabaseReference userRef;
    private FirebaseUser currentUser;

    private Uri selectedImageUri;

    // Opens the Android photo picker. The selected image is previewed immediately.
    private final ActivityResultLauncher<String> imagePicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    Glide.with(this)
                            .load(uri)
                            .placeholder(R.drawable.ic_person)
                            .error(R.drawable.ic_person)
                            .centerCrop()
                            .into(ivProfileImage);


                    Toast.makeText(this,
                            "Photo selected. Upload it to Cloudinary to save it to your account.",
                            Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_profile);

        auth = FirebaseAuth.getInstance();
        currentUser = auth.getCurrentUser();

        bindViews();
        setClickListeners();

        if (currentUser == null) {
            goToLogin();
            return;
        }

        userRef = FirebaseDatabase.getInstance()
                .getReference()
                .child(currentUser.getUid());

        loadProfile();
    }

    private void bindViews() {
        btnBack = findViewById(R.id.btnBack);
        btnEditProfile = findViewById(R.id.btnEditProfile);
        btnChangePhoto = findViewById(R.id.btnChangePhoto);

        ivProfileImage = findViewById(R.id.ivProfileImage);
        tvProfileName = findViewById(R.id.tvProfileName);
        tvProfileEmail = findViewById(R.id.tvProfileEmail);
        tvEditDetails = findViewById(R.id.tvEditDetails);
        btnLogout = findViewById(R.id.btnLogout);

        rowMyTokens = findViewById(R.id.rowMyTokens);
        rowNotificationSettings = findViewById(R.id.rowNotificationSettings);
        rowAppSettings = findViewById(R.id.rowAppSettings);
        rowHelpSupport = findViewById(R.id.rowHelpSupport);
        rowAboutFlowQ = findViewById(R.id.rowAboutFlowQ);
    }

    private void setClickListeners() {
        btnBack.setOnClickListener(v -> finish());

        btnEditProfile.setOnClickListener(v -> showEditProfileDialog());
        tvEditDetails.setOnClickListener(v -> showEditProfileDialog());

        btnChangePhoto.setOnClickListener(v -> imagePicker.launch("image/*"));
        ivProfileImage.setOnClickListener(v -> imagePicker.launch("image/*"));

        rowMyTokens.setOnClickListener(v ->
                showNotConnectedMessage("My Tokens"));

        rowNotificationSettings.setOnClickListener(v ->
                showNotConnectedMessage("Notification Settings"));

        rowAppSettings.setOnClickListener(v ->
                showNotConnectedMessage("App Settings"));

        rowHelpSupport.setOnClickListener(v -> openHelpSupport());
        rowAboutFlowQ.setOnClickListener(v -> showAboutDialog());

        btnLogout.setOnClickListener(v -> confirmLogout());
    }

    private void loadProfile() {
        // Show Firebase Authentication values first, so the screen is not blank
        // while the Realtime Database request is running.
        if (currentUser.getDisplayName() != null
                && !currentUser.getDisplayName().trim().isEmpty()) {
            tvProfileName.setText(currentUser.getDisplayName());
        } else {
            tvProfileName.setText("FlowQ User");
        }

        if (currentUser.getEmail() != null) {
            tvProfileEmail.setText(currentUser.getEmail());
        }

        if (currentUser.getPhotoUrl() != null) {
            loadProfileImage(currentUser.getPhotoUrl().toString());
        }

        userRef.get().addOnSuccessListener(snapshot -> {
            if (!snapshot.exists()) {
                return;
            }

            // Supports common profile-name keys used in Firebase projects.
            String name = firstNonEmpty(
                    snapshot.child("name").getValue(String.class),
                    snapshot.child("fullName").getValue(String.class),
                    snapshot.child("displayName").getValue(String.class)
            );

            String email = snapshot.child("email").getValue(String.class);

            // Supports common photo URL keys. Store a Cloudinary secure_url here.
            String photoUrl = firstNonEmpty(
                    snapshot.child("photoUrl").getValue(String.class),
                    snapshot.child("profileImage").getValue(String.class),
                    snapshot.child("profileImageUrl").getValue(String.class)
            );

            if (name != null) {
                tvProfileName.setText(name);
            }

            if (email != null && !email.trim().isEmpty()) {
                tvProfileEmail.setText(email);
            }

            if (photoUrl != null) {
                loadProfileImage(photoUrl);
            }
        }).addOnFailureListener(error ->
                Toast.makeText(this,
                        "Could not load profile: " + error.getMessage(),
                        Toast.LENGTH_LONG).show());
    }

    private String firstNonEmpty(String... values) {
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }

    private void loadProfileImage(String imageUrl) {
        Glide.with(this)
                .load(imageUrl)
                .placeholder(R.drawable.ic_person)
                .error(R.drawable.ic_person)
                .centerCrop()
                .into(ivProfileImage);
    }

    private void showEditProfileDialog() {
        EditText nameInput = new EditText(this);
        nameInput.setSingleLine(true);
        nameInput.setHint("Enter your name");
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameInput.setText(tvProfileName.getText().toString());
        nameInput.setSelection(nameInput.getText().length());

        int padding = (int) (20 * getResources().getDisplayMetrics().density);
        nameInput.setPadding(padding, padding, padding, padding);

        new AlertDialog.Builder(this)
                .setTitle("Edit profile")
                .setMessage("Update your display name")
                .setView(nameInput)
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Save", (dialog, which) -> {
                    String newName = nameInput.getText().toString().trim();

                    if (newName.isEmpty()) {
                        Toast.makeText(this, "Name cannot be empty",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    saveProfileName(newName);
                })
                .show();
    }

    private void saveProfileName(String newName) {
        Map<String, Object> updates = new HashMap<>();
        updates.put("name", newName);
        updates.put("fullName", newName);

        userRef.updateChildren(updates)
                .addOnSuccessListener(unused -> {
                    tvProfileName.setText(newName);

                    UserProfileChangeRequest request =
                            new UserProfileChangeRequest.Builder()
                                    .setDisplayName(newName)
                                    .build();

                    currentUser.updateProfile(request)
                            .addOnFailureListener(error ->
                                    Toast.makeText(this,
                                            "Name saved in database, but authentication profile "
                                                    + "could not be updated.",
                                            Toast.LENGTH_LONG).show());

                    Toast.makeText(this, "Profile updated",
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error ->
                        Toast.makeText(this,
                                "Could not update profile: " + error.getMessage(),
                                Toast.LENGTH_LONG).show());
    }

    /*
     * Call this after your Cloudinary upload succeeds.
     * Pass the HTTPS secure_url returned by Cloudinary, not the local Uri.
     */
    private void saveProfilePhotoUrl(String cloudinarySecureUrl) {
        if (cloudinarySecureUrl == null || cloudinarySecureUrl.trim().isEmpty()) {
            Toast.makeText(this, "Invalid profile photo URL",
                    Toast.LENGTH_SHORT).show();
            return;
        }

        userRef.child("photoUrl").setValue(cloudinarySecureUrl)
                .addOnSuccessListener(unused -> {
                    loadProfileImage(cloudinarySecureUrl);
                    Toast.makeText(this, "Profile photo saved",
                            Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(error ->
                        Toast.makeText(this,
                                "Could not save photo: " + error.getMessage(),
                                Toast.LENGTH_LONG).show());
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout from FlowQ?")
                .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Logout", (dialog, which) -> {
                    auth.signOut();
                    goToLogin();
                })
                .show();
    }

    private void goToLogin() {
        // Change LoginActivity.class if your login screen has a different class name.
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void openHelpSupport() {
        Intent emailIntent = new Intent(Intent.ACTION_SENDTO);
        emailIntent.setData(Uri.parse("mailto:"));
        emailIntent.putExtra(Intent.EXTRA_SUBJECT, "FlowQ Help & Support");

        try {
            startActivity(Intent.createChooser(emailIntent, "Contact support"));
        } catch (Exception e) {
            Toast.makeText(this, "No email app found",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void showAboutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("About FlowQ")
                .setMessage("FlowQ helps users join queues, track tokens and "
                        + "manage waiting time more conveniently.")
                .setPositiveButton("OK", (dialog, which) -> dialog.dismiss())
                .show();
    }

    private void showNotConnectedMessage(String feature) {
        Toast.makeText(this,
                feature + " screen needs to be connected to its Activity.",
                Toast.LENGTH_SHORT).show();
    }
}
