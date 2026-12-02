package com.example.laurierpathway.ui.dashboard;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.example.laurierpathway.ui.detail.MinorDetailActivity;
import com.example.laurierpathway.ui.explore.BookmarkedProgramAdapter;

import java.util.List;

public class DashboardActivity extends AppCompatActivity {

    private static final String TAG = DashboardActivity.class.getSimpleName();

    private BookmarkedProgramAdapter bookmarkedAdapter;
    private TextView savedSummary;
    private TextView emptySavedState;
    private RecyclerView savedProgramsList;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);
        BackNav.install(this);

        BottomNavHelper.setup(this, BottomNavHelper.TAB_HOME);

        savedSummary = findViewById(R.id.tv_dashboard_summary);
        emptySavedState = findViewById(R.id.tv_saved_programs_empty);
        savedProgramsList = findViewById(R.id.rv_saved_programs);
        bookmarkedAdapter = new BookmarkedProgramAdapter(this::openProgram);
        savedProgramsList.setLayoutManager(new LinearLayoutManager(this));
        savedProgramsList.setAdapter(bookmarkedAdapter);

        findViewById(R.id.btn_explore_all).setOnClickListener(v -> openExplore("ALL"));
        findViewById(R.id.btn_explore_minors).setOnClickListener(v -> openExplore("MINOR"));
        findViewById(R.id.btn_explore_options).setOnClickListener(v -> openExplore("OPTION"));
        findViewById(R.id.btn_explore_concentrations).setOnClickListener(v -> openExplore("CONCENTRATION"));

    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_HOME);
        loadBookmarkedPrograms();
    }

    private void loadBookmarkedPrograms() {
        PathwaysApp.getRepository(this).getBookmarkedPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    List<Program> programs = result == null ? java.util.Collections.emptyList() : result;
                    bookmarkedAdapter.submitList(programs);
                    savedSummary.setText(getString(R.string.dashboard_saved_summary, programs.size()));
                    emptySavedState.setVisibility(programs.isEmpty() ? View.VISIBLE : View.GONE);
                    savedProgramsList.setVisibility(programs.isEmpty() ? View.GONE : View.VISIBLE);
                });
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Could not load saved programs", e);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        savedSummary.setText(R.string.dashboard_saved_error);
                        savedProgramsList.setVisibility(View.GONE);
                        emptySavedState.setVisibility(View.VISIBLE);
                    }
                });
            }
        });
    }

    private void openExplore(String type) {
        Intent intent = new Intent(this, com.example.laurierpathway.ui.explore.ExploreActivity.class);
        intent.putExtra(NavContract.EXTRA_INITIAL_TYPE, type);
        intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        overridePendingTransition(0, 0);
    }

    private void openProgram(String programId) {
        if (programId == null || programId.trim().isEmpty()) {
            return;
        }
        Intent intent = new Intent(this, MinorDetailActivity.class);
        intent.putExtra(NavContract.EXTRA_PROGRAM_ID, programId);
        startActivity(intent);
    }
}
