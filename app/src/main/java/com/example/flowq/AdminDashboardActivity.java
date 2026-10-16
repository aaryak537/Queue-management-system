package com.example.flowq;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.*;

public class AdminDashboardActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private DatabaseReference usersRef;
    private TextView tvAdminName, tvCustomerCount;
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dashboard);
        auth=FirebaseAuth.getInstance();
        usersRef=FirebaseDatabase.getInstance().getReference("Users");
        tvAdminName=findViewById(R.id.tvAdminName);
        tvCustomerCount=findViewById(R.id.tvCustomerCount);
        FirebaseUser user=auth.getCurrentUser();
        if(user==null){
            goToLogin();
            return;
        }
        loadAdminProfile();
        loadCustomerCount();
        Button queue=findViewById(R.id.btnQueueManagement);
        Button analytics=findViewById(R.id.btnAnalytics);
        Button refresh=findViewById(R.id.btnRefresh);
        TextView logout=findViewById(R.id.btnLogout);
        queue.setOnClickListener(new View.OnClickListener(){
            @Override public void onClick(View v){
                startActivity(new Intent(AdminDashboardActivity
                        .this,QueueManagementActivity.class));
            }
        });
        analytics.setOnClickListener(new View.OnClickListener(){
            @Override public void onClick(View v){
                startActivity(new Intent(AdminDashboardActivity
                        .this,AnalyticsActivity.class));
            }
        });
        refresh.setOnClickListener(new View.OnClickListener(){
            @Override public void onClick(View v){
                loadAdminProfile();
                loadCustomerCount();
            }
        });
        logout.setOnClickListener(new View.OnClickListener(){
            @Override public void onClick(View v){
                auth.signOut();
                goToLogin();
            }
        });
    }
    private void loadAdminProfile(){
        FirebaseUser u=auth.getCurrentUser();
        if(u==null)return;
        usersRef.child(u.getUid()).addListenerForSingleValueEvent(new ValueEventListener(){
            @Override public void onDataChange(@NonNull DataSnapshot s){
                String n=s.child("name").getValue(String.class);
                tvAdminName.setText(n==null||n.trim().isEmpty()?"Welcome, Admin":"Welcome, "+n);
            }
            @Override public void onCancelled(@NonNull DatabaseError e){
                tvAdminName.setText("Welcome, Admin");
            }
        });
    }
    private void loadCustomerCount(){
        usersRef.addListenerForSingleValueEvent(new ValueEventListener(){
            @Override public void onDataChange(@NonNull DataSnapshot s){
                int count=0;
                for(DataSnapshot c:s.getChildren()){
                    String r=c.child("role").getValue(String.class);
                    if("Customer".equalsIgnoreCase(r)||"User".equalsIgnoreCase(r))count++;
                }
                tvCustomerCount.setText(String.valueOf(count));
            }
            @Override public void onCancelled(@NonNull DatabaseError e){
                tvCustomerCount.setText("—");
            }
        });
    }
    private void goToLogin(){
        Intent i=new Intent(this,LoginActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();}
}
