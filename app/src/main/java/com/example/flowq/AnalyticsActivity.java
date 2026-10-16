package com.example.flowq;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
public class AnalyticsActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle savedInstanceState){
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analytics);
        TextView back=findViewById(R.id.btnBack);
        back.setOnClickListener(new View.OnClickListener(){
            @Override public void onClick(View v){
                finish();
            }
        });
    }
}
