package com.example.laurierpathway.ui.quiz;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.R;
import com.example.laurierpathway.ui.common.BottomNavHelper;

public class QuizResultsActivity extends AppCompatActivity {

    private static final String TAG = QuizResultsActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz_results);
        BottomNavHelper.applySystemBarInsets(this);
    }
}
