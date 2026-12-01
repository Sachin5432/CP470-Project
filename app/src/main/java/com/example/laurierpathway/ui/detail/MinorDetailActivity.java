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
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.example.laurierpathway.ui.planner.PlannerActivity;

import java.util.List;
import java.util.Map;

/**
 * The detail screen for one program. It shows:
 *   what the program is, with a Bookmark button,
 *   how far the student is through it, with a button that opens the full checklist,
 *   example jobs the program can lead to (career outcomes).
 *
 * The progress is loaded again in onResume, so it is up to date when the student
 * comes back from the checklist.
 */
public class MinorDetailActivity extends AppCompatActivity {

    private static final String TAG = MinorDetailActivity.class.getSimpleName();

    private PathwaysRepository repository;
    private String programId;

    private Button bookmarkButton;
    private CareerOutcomeAdapter careerAdapter;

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

        bookmarkButton = findViewById(R.id.btn_detail_bookmark);
        bookmarkButton.setOnClickListener(v -> toggleBookmark());

        // The career outcomes list.
        careerAdapter = new CareerOutcomeAdapter();
        RecyclerView careerList = findViewById(R.id.rv_career_outcomes);
        careerList.setLayoutManager(new LinearLayoutManager(this));
        careerList.setAdapter(careerAdapter);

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
                loadStudentCount();
                showBookmark(details.isBookmarked);
                showCareers(details.careerOutcomes);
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

    // Number of students

    /** Adds "1,166 students in this program (Fall 2026)" under the department. */
    private void loadStudentCount() {
        repository.getProgramStudentCounts(new DataCallback<Map<String, Integer>>() {
            @Override
            public void onSuccess(Map<String, Integer> counts) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Integer students = counts.get(programId);
                if (students == null || students <= 0) {
                    return;
                }
                TextView departmentText = findViewById(R.id.tv_detail_department);
                String line = getString(R.string.planner_students,
                        EnrollmentStats.withCommas(students), DatabaseSeeder.ENROLLMENT_TERM);
                departmentText.setText(departmentText.getText() + "\n" + line);
            }

            @Override
            public void onError(Exception e) {
                Log.w(TAG, "Could not load the number of students", e);
            }
        });
    }

    // Bookmark

    /** Sets the button text to "Bookmark" or "Bookmarked". */
    private void showBookmark(boolean isBookmarked) {
        if (isBookmarked) {
            bookmarkButton.setText(R.string.detail_bookmarked);
        } else {
            bookmarkButton.setText(R.string.detail_bookmark);
        }
    }

    /** Adds or removes the bookmark when the button is pressed. */
    private void toggleBookmark() {
        bookmarkButton.setEnabled(false);   // stops a double tap while saving

        repository.toggleBookmark(programId, new DataCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean isBookmarked) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bookmarkButton.setEnabled(true);
                boolean saved = isBookmarked != null && isBookmarked;
                showBookmark(saved);

                int message = R.string.detail_bookmark_removed;
                if (saved) {
                    message = R.string.detail_bookmark_added;
                }
                Toast.makeText(MinorDetailActivity.this, message, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bookmarkButton.setEnabled(true);
                Log.e(TAG, "Could not change bookmark for " + programId, e);
                Toast.makeText(MinorDetailActivity.this, R.string.detail_bookmark_error,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    // Career outcomes

    /** Shows the job cards, or a message if the program has none. */
    private void showCareers(List<CareerOutcome> outcomes) {
        TextView emptyText = findViewById(R.id.tv_detail_careers_empty);
        RecyclerView careerList = findViewById(R.id.rv_career_outcomes);

        careerAdapter.setData(outcomes);

        if (outcomes == null || outcomes.isEmpty()) {
            emptyText.setVisibility(View.VISIBLE);
            careerList.setVisibility(View.GONE);
        } else {
            emptyText.setVisibility(View.GONE);
            careerList.setVisibility(View.VISIBLE);
        }
    }
}
