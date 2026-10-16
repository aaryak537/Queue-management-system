package com.example.flowq;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class QueueDetailsActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_queue_details);
        TextView back = findViewById(R.id.btnBack);
        Button notify = findViewById(R.id.btnNotify);
        Button leave = findViewById(R.id.btnLeave);
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { finish(); } });
        notify.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { notify.setText("✓ Notifications enabled"); Toast.makeText(QueueDetailsActivity.this, "We’ll notify you when your turn is close.", Toast.LENGTH_SHORT).show(); } });
        leave.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Toast.makeText(QueueDetailsActivity.this, "You left the demo queue.", Toast.LENGTH_SHORT).show(); finish(); } });
    }
}
