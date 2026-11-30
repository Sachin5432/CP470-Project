package com.example.laurierpathway.ui.detail;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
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
 * Program detail: what the program is, how far the student is through it, and the way into
 * the full Degree Path Planner checklist ({@link PlannerActivity}).
 *
 * <p>The progress summary reloads in {@code onResume}, so it reflects ticks made in the
 * checklist as soon as the student comes back.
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
        programId  = getIntent().getStringExtra(NavContract.EXTRA_PROGRAM_ID);

        if (programId == null) {
            Log.w(TAG, "Launched without a program id");
            Toast.makeText(this, R.string.planner_error_load, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        findViewById(R.id.btn_view_checklist).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(MinorDetailActivity.this, PlannerActivity.class);
                intent.putExtra(NavContract.EXTRA_PROGRAM_ID, programId);
                startActivity(intent);
            }
        });

        // Count a view once per visit, not once per rotation.
        if (savedInstanceState == null) {
            repository.incrementViewCount(programId);
        }
        loadProgram();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (programId != null) loadProgress();
    }

    private void loadProgram() {
        repository.getProgramWithDetails(programId, new DataCallback<ProgramWithDetails>() {
            @Override
            public void onSuccess(ProgramWithDetails details) {
                if (isFinishing() || isDestroyed()) return;
                if (details == null || details.program == null) {
                    Toast.makeText(MinorDetailActivity.this, R.string.planner_error_load,
                            Toast.LENGTH_LONG).show();
                    return;
                }
                renderHeader(details.program);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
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
                if (isFinishing() || isDestroyed()) return;
                renderProgress(progress);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Log.e(TAG, "Failed to load progress for " + programId, e);
            }
        });
    }

    private void renderHeader(Program program) {
        String type = program.type == null ? "" : program.type;
        ((TextView) findViewById(R.id.tv_detail_type)).setText(getString(
                R.string.planner_detail_type, type, RequirementText.credits(program.totalCreditsRequired)));
        ((TextView) findViewById(R.id.tv_detail_title))
                .setText(program.title == null ? program.programId : program.title);
        ((TextView) findViewById(R.id.tv_detail_department))
                .setText(program.department == null ? "" : program.department);
        TextView description = findViewById(R.id.tv_detail_description);
        boolean has = program.description != null && !program.description.isEmpty();
        description.setText(has ? program.description : "");
        description.setVisibility(has ? View.VISIBLE : View.GONE);
    }

    private void renderProgress(ProgramProgress p) {
        TextView summary = findViewById(R.id.tv_detail_progress);
        ProgressBar bar = findViewById(R.id.pb_detail_progress);
        TextView groups = findViewById(R.id.tv_detail_groups);

        if (!p.requirementsVerified) {
            summary.setVisibility(View.GONE);
            bar.setVisibility(View.GONE);
            groups.setText(R.string.planner_unverified);
            return;
        }
        summary.setVisibility(View.VISIBLE);
        bar.setVisibility(View.VISIBLE);
        summary.setText(getString(R.string.planner_detail_summary,
                RequirementText.credits(p.creditsEarned), RequirementText.credits(p.creditsRequired),
                p.percent()));
        bar.setProgress(p.percent());
        groups.setText(p.isComplete()
                ? getString(R.string.planner_complete)
                : getString(R.string.planner_groups_format, p.groupsComplete, p.groupsTotal,
                        RequirementText.credits(p.creditsRemaining())));
    }
}
