package com.example.flowq;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.FragmentActivity;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;

public class LocationActivity extends FragmentActivity
        implements OnMapReadyCallback {

    private GoogleMap mMap;
    private TextView txtLatitude, txtLongitude;
    private Button btnLocation;

    private FusedLocationProviderClient fusedLocationProviderClient;

    private static final int LOCATION_PERMISSION_REQUEST = 100;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_location);

        // Initialize views
        txtLatitude = findViewById(R.id.txtLatitude);
        txtLongitude = findViewById(R.id.txtLongitude);
        btnLocation = findViewById(R.id.btnLocation);

        // Initialize location client
        fusedLocationProviderClient =
                LocationServices.getFusedLocationProviderClient(this);

        // Initialize Google Map
        SupportMapFragment mapFragment =
                (SupportMapFragment) getSupportFragmentManager()
                        .findFragmentById(R.id.map);

        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        // Location button click
        btnLocation.setOnClickListener(v -> checkLocationPermission());
    }

    // Check location permission
    private void checkLocationPermission() {

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                &&
                ActivityCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION)
                        != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(
                    this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST
            );

            return;
        }

        getCurrentLocation();
    }

    // Get current GPS location
    private void getCurrentLocation() {

        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                &&
                ActivityCompat.checkSelfPermission(
                        this,
                        Manifest.permission.ACCESS_COARSE_LOCATION)
                        != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        Toast.makeText(
                this,
                "Getting your location...",
                Toast.LENGTH_SHORT
        ).show();

        fusedLocationProviderClient
                .getLastLocation()
                .addOnSuccessListener(this, location -> {

                    if (location != null) {
                        updateLocation(location);
                    } else {
                        Toast.makeText(
                                this,
                                "Location unavailable. Please enable GPS.",
                                Toast.LENGTH_LONG
                        ).show();
                    }

                })
                .addOnFailureListener(e ->
                        Toast.makeText(
                                this,
                                "Unable to get location: " + e.getMessage(),
                                Toast.LENGTH_LONG
                        ).show()
                );
    }

    // Google Map ready
    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {

        mMap = googleMap;

        // Default location: Pune
        LatLng pune = new LatLng(18.5204, 73.8567);

        mMap.addMarker(
                new MarkerOptions()
                        .position(pune)
                        .title("Pune")
        );

        mMap.moveCamera(
                CameraUpdateFactory.newLatLngZoom(pune, 12)
        );

        // Check permission and get location
        checkLocationPermission();
    }

    // Update coordinates and map
    private void updateLocation(Location location) {

        double latitude = location.getLatitude();
        double longitude = location.getLongitude();

        txtLatitude.setText("Latitude: " + latitude);
        txtLongitude.setText("Longitude: " + longitude);

        LatLng currentLocation =
                new LatLng(latitude, longitude);

        if (mMap != null) {

            mMap.clear();

            mMap.addMarker(
                    new MarkerOptions()
                            .position(currentLocation)
                            .title("My Current Location")
            );

            mMap.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                            currentLocation, 16
                    )
            );
        }

        Toast.makeText(
                this,
                "Location updated successfully!",
                Toast.LENGTH_SHORT
        ).show();
    }

    // Permission result
    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == LOCATION_PERMISSION_REQUEST) {

            if (grantResults.length > 0
                    && (grantResults[0]
                    == PackageManager.PERMISSION_GRANTED
                    || (grantResults.length > 1
                    && grantResults[1]
                    == PackageManager.PERMISSION_GRANTED))) {

                getCurrentLocation();

            } else {

                Toast.makeText(
                        this,
                        "Location permission is required.",
                        Toast.LENGTH_LONG
                ).show();
            }
        }
    }
}