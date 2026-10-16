package com.example.flowq;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
public class QueueManagementActivity extends AppCompatActivity {
    private TextView serving,next;
    @Override protected void onCreate(Bundle savedInstanceState){super.onCreate(savedInstanceState);setContentView(R.layout.activity_queue_management); serving=findViewById(R.id.tvServingToken);next=findViewById(R.id.tvNextToken); TextView back=findViewById(R.id.btnBack);Button serve=findViewById(R.id.btnServe),skip=findViewById(R.id.btnSkip);back.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){finish();}});serve.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){serving.setText("A19");next.setText("A20  •  General Consultation");Toast.makeText(QueueManagementActivity.this,"Next customer served.",Toast.LENGTH_SHORT).show();}});skip.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){Toast.makeText(QueueManagementActivity.this,"Token skipped.",Toast.LENGTH_SHORT).show();}});}
}
