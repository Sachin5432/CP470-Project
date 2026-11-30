package com.example.laurierpathway.ui.explore;

import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;

import java.util.List;

public class ExploreActivity extends AppCompatActivity {

    private static final String TAG = ExploreActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_explore);
        BackNav.install(this);

        BottomNavHelper.setup(this, BottomNavHelper.TAB_EXPLORE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_EXPLORE);
        TextView status = findViewById(R.id.tv_explore_status);
        PathwaysApp.getRepository(this).getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {
                if (status != null) {
                    status.setText("Catalog loaded: " + result.size() + " Laurier programs ready for Issue #6.");
                }
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Failed to load catalog", e);
            }
        });
    }
}
