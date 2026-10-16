package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class FindQueueActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_find_queue);
        TextView back = findViewById(R.id.btnBack);
        Button joinHospital = findViewById(R.id.btnJoinHospital);
        Button joinSalon = findViewById(R.id.btnJoinSalon);
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        joinHospital.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openQueue(); } });
        joinSalon.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { openQueue(); } });
    }
    private void openQueue() { startActivity(new Intent(this, QueueDetailsActivity.class)); }
}
