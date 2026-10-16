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

public class ProfileActivity extends AppCompatActivity {
    private FirebaseAuth auth;
    private TextView nameView, emailView;
    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState); setContentView(R.layout.activity_profile);
        auth=FirebaseAuth.getInstance(); nameView=findViewById(R.id.tvProfileName); emailView=findViewById(R.id.tvProfileEmail);
        TextView back=findViewById(R.id.btnBack); Button logout=findViewById(R.id.btnLogout);
        back.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){finish();}});
        logout.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){auth.signOut(); Intent i=new Intent(ProfileActivity.this,LoginActivity.class); i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK); startActivity(i); finish();}});
        loadProfile();
    }
    private void loadProfile(){ FirebaseUser user=auth.getCurrentUser(); if(user==null)return; emailView.setText(user.getEmail()==null?"Phone account":user.getEmail()); FirebaseDatabase.getInstance().getReference("Users").child(user.getUid()).addListenerForSingleValueEvent(new ValueEventListener(){@Override public void onDataChange(@NonNull DataSnapshot s){String n=s.child("name").getValue(String.class); nameView.setText(n==null||n.isEmpty()?"FlowQ User":n); } @Override public void onCancelled(@NonNull DatabaseError e){nameView.setText("FlowQ User");}}); }
}
