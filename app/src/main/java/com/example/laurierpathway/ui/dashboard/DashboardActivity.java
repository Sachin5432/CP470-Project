package com.example.laurierpathway.ui.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.welcome.WelcomeActivity;

import java.util.List;

public class DashboardActivity extends AppCompatActivity {

    private static final String TAG = DashboardActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);
        BackNav.install(this);

        BottomNavHelper.setup(this, BottomNavHelper.TAB_HOME);

        Button switchRoleBtn = findViewById(R.id.btn_switch_role);
        if (switchRoleBtn != null) {
            switchRoleBtn.setOnClickListener(v -> {
                Intent intent = new Intent(this, WelcomeActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            });
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_HOME);
        TextView subtitle = findViewById(R.id.tv_screen_subtitle);
        PathwaysApp.getRepository(this).getBookmarkedPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {
                if (subtitle != null) {
                    subtitle.setText("Saved Pathways: " + result.size()
                            + " (Pre-seeded: 3 CS courses completed, Data Analytics Minor saved)");
                }
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Error loading bookmarked programs", e);
            }
        });
    }
}
