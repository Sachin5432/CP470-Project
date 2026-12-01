package com.example.laurierpathway.ui.welcome;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.SessionRoleManager;
import com.example.laurierpathway.ui.admin.AdminAnalyticsActivity;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.dashboard.DashboardActivity;

public class WelcomeActivity extends AppCompatActivity {

    private static final String TAG = WelcomeActivity.class.getSimpleName();
    private SessionRoleManager roleManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_welcome);
        BottomNavHelper.applySystemBarInsets(this);

        roleManager = new SessionRoleManager(this);
        // Start loading the database in the background so it is ready sooner.
        PathwaysApp.getRepository(this).getAllPrograms(null);

        Button studentBtn = findViewById(R.id.btn_continue_student);
        EditText pinInput = findViewById(R.id.edit_admin_pin);
        Button adminBtn = findViewById(R.id.btn_enter_admin);

        studentBtn.setOnClickListener(v -> {
            roleManager.setRole(SessionRoleManager.ROLE_STUDENT);
            Log.d(TAG, "Entering student flow with role ROLE_STUDENT");
            startActivity(new Intent(this, DashboardActivity.class));
        });

        adminBtn.setOnClickListener(v -> {
            String pin = "";
            if (pinInput.getText() != null) {
                pin = pinInput.getText().toString();
            }
            if (roleManager.authenticateAdmin(pin)) {
                Log.d(TAG, "Admin PIN verified; entering AdminAnalyticsActivity");
                pinInput.setText("");
                startActivity(new Intent(this, AdminAnalyticsActivity.class));
            } else {
                Log.w(TAG, "Invalid Admin PIN attempt");
                pinInput.setError(getString(R.string.welcome_invalid_pin));
                Toast.makeText(this, R.string.welcome_invalid_pin, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
