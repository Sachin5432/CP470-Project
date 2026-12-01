package com.example.laurierpathway.ui.detail;

import android.os.Bundle;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.R;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;

public class MinorDetailActivity extends AppCompatActivity {

    private static final String TAG = MinorDetailActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_minor_detail);
        BottomNavHelper.applySystemBarInsets(this);

        String programId = getIntent().getStringExtra(NavContract.EXTRA_PROGRAM_ID);
        TextView status = findViewById(R.id.tv_detail_status);
        if (status != null && programId != null) {
            status.setText("Program ID: " + programId);
        }
    }
}
