package com.example.laurierpathway.ui.detail;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.example.laurierpathway.ui.planner.PlannerActivity;

/**
 * The detail screen for one program: what it is, how far the student is through it,
 * and a button that opens the full checklist (PlannerActivity).
 *
 * The progress is loaded again in onResume, so it is up to date when the student
 * comes back from the checklist.
 */
public class MinorDetailActivity extends AppCompatActivity {

    private static final String TAG = MinorDetailActivity.class.getSimpleName();

    private PathwaysRepository repository;
    private String programId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_minor_detail);
        BackNav.install(this);
        BottomNavHelper.applySystemBarInsets(this);

        repository = PathwaysApp.getRepository(this);
        programId = getIntent().getStringExtra(NavContract.EXTRA_PROGRAM_ID);

        if (programId == null) {
            Log.w(TAG, "Opened without a program id");
            Toast.makeText(this, R.string.planner_error_load, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        Button checklistButton = findViewById(R.id.btn_view_checklist);
        checklistButton.setOnClickListener(v -> {
            Intent intent = new Intent(this, PlannerActivity.class);
            intent.putExtra(NavContract.EXTRA_PROGRAM_ID, programId);
            startActivity(intent);
        });

        // Count one view per visit. savedInstanceState is only set after a rotation,
        // so this stops a rotation from counting as a second view.
        if (savedInstanceState == null) {
            repository.incrementViewCount(programId);
        }
        loadProgram();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (programId != null) {
            loadProgress();
        }
    }

    private void loadProgram() {
        repository.getProgramWithDetails(programId, new DataCallback<ProgramWithDetails>() {
            @Override
            public void onSuccess(ProgramWithDetails details) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (details == null || details.program == null) {
                    Toast.makeText(MinorDetailActivity.this, R.string.planner_error_load,
                            Toast.LENGTH_LONG).show();
                    return;
                }
                showProgram(details.program);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Log.e(TAG, "Failed to load program " + programId, e);
                Toast.makeText(MinorDetailActivity.this, R.string.planner_error_load,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadProgress() {
        repository.getProgramProgress(programId, new DataCallback<ProgramProgress>() {
            @Override
            public void onSuccess(ProgramProgress progress) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showProgress(progress);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Log.e(TAG, "Failed to load progress for " + programId, e);
            }
        });
    }

    /** Shows the program's type, title, department and description. */
    private void showProgram(Program program) {
        TextView typeText = findViewById(R.id.tv_detail_type);
        TextView titleText = findViewById(R.id.tv_detail_title);
        TextView departmentText = findViewById(R.id.tv_detail_department);
        TextView descriptionText = findViewById(R.id.tv_detail_description);

        String type = "";
        if (program.type != null) {
            type = program.type;
        }
        String credits = RequirementText.credits(program.totalCreditsRequired);
        typeText.setText(getString(R.string.planner_detail_type, type, credits));

        if (program.title != null) {
            titleText.setText(program.title);
        } else {
            titleText.setText(program.programId);
        }

        if (program.department != null) {
            departmentText.setText(program.department);
        } else {
            departmentText.setText("");
        }

        boolean hasDescription = program.description != null && !program.description.isEmpty();
        if (hasDescription) {
            descriptionText.setText(program.description);
            descriptionText.setVisibility(View.VISIBLE);
        } else {
            descriptionText.setText("");
            descriptionText.setVisibility(View.GONE);
        }
    }

    /** Shows how far the student is through the program. */
    private void showProgress(ProgramProgress progress) {
        TextView summaryText = findViewById(R.id.tv_detail_progress);
        ProgressBar progressBar = findViewById(R.id.pb_detail_progress);
        TextView groupsText = findViewById(R.id.tv_detail_groups);

        if (!progress.requirementsVerified) {
            summaryText.setVisibility(View.GONE);
            progressBar.setVisibility(View.GONE);
            groupsText.setText(R.string.planner_unverified);
            return;
        }

        summaryText.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.VISIBLE);

        String earned = RequirementText.credits(progress.creditsEarned);
        String required = RequirementText.credits(progress.creditsRequired);
        summaryText.setText(getString(R.string.planner_detail_summary, earned, required, progress.percent()));
        progressBar.setProgress(progress.percent());

        if (progress.isComplete()) {
            groupsText.setText(getString(R.string.planner_complete));
        } else {
            String remaining = RequirementText.credits(progress.creditsRemaining());
            groupsText.setText(getString(R.string.planner_groups_format,
                    progress.groupsComplete, progress.groupsTotal, remaining));
        }
    }
}
