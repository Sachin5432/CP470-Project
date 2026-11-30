package com.example.laurierpathway.ui.admin;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.SessionRoleManager;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.welcome.WelcomeActivity;

public class AdminAnalyticsActivity extends AppCompatActivity {

    private static final String TAG = AdminAnalyticsActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        SessionRoleManager roleManager = new SessionRoleManager(this);
        if (!roleManager.isAdmin()) {
            Log.w(TAG, "Unauthorized non-admin launch blocked in AdminAnalyticsActivity.onCreate()");
            Toast.makeText(this, R.string.admin_unauthorized, Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, WelcomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_admin_analytics);
        BackNav.install(this);
        BottomNavHelper.applySystemBarInsets(this);

        Button resetBtn = findViewById(R.id.btn_admin_reset_demo);
        if (resetBtn != null) {
            resetBtn.setOnClickListener(v -> {
                PathwaysApp.getRepository(this).resetDemoData(new DataCallback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        Toast.makeText(AdminAnalyticsActivity.this,
                                R.string.admin_reset_success, Toast.LENGTH_SHORT).show();
                        loadSummary();
                    }

                    @Override
                    public void onError(Exception e) {
                        Log.e(TAG, "Error resetting demo data", e);
                    }
                });
            });
        }

        Button logoutBtn = findViewById(R.id.btn_admin_logout);
        if (logoutBtn != null) {
            logoutBtn.setOnClickListener(v -> {
                roleManager.setRole(SessionRoleManager.ROLE_STUDENT);
                Intent intent = new Intent(this, WelcomeActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            });
        }

        loadSummary();
    }

    private void loadSummary() {
        TextView summaryView = findViewById(R.id.tv_admin_summary);
        PathwaysApp.getRepository(this).getAnalyticsSummary(new DataCallback<AnalyticsSummary>() {
            @Override
            public void onSuccess(AnalyticsSummary result) {
                if (summaryView != null && !result.mostViewed.isEmpty()) {
                    summaryView.setText("Top Viewed: " + result.mostViewed.get(0).title
                            + " (" + result.mostViewed.get(0).viewCount + " views)\n"
                            + "Top Recommended: " + result.mostRecommended.get(0).title
                            + " (" + result.mostRecommended.get(0).recommendCount + " recs)\n"
                            + "Top Bookmarked: " + result.mostBookmarked.get(0).title
                            + " (" + result.mostBookmarked.get(0).bookmarkCount + " saves)");
                }
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Failed to load analytics summary", e);
            }
        });
    }
}
