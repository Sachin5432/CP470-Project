package com.example.laurierpathway.ui.quiz;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.R;
import com.example.laurierpathway.ui.common.BottomNavHelper;

public class QuizActivity extends AppCompatActivity {

    private static final String TAG = QuizActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        BottomNavHelper.setup(this, BottomNavHelper.TAB_QUIZ);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_QUIZ);
    }
}
