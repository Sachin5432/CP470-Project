package com.example.laurierpathway.ui.detail;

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
import com.example.laurierpathway.controller.DegreeProgressCalculator;
import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.PlannerData;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Detail screen with bookmarking, the Degree Path Planner checklist, and career outcomes. */
public class MinorDetailActivity extends AppCompatActivity
        implements CourseChecklistAdapter.Listener {

    private static final String TAG = MinorDetailActivity.class.getSimpleName();

    private PathwaysRepository repository;
    private String programId;
    private PlannerData plannerData;

    private Button bookmarkButton;
    private CareerOutcomeAdapter careerAdapter;
    private CourseChecklistAdapter checklistAdapter;
    private final Set<String> pendingCourseUpdates = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_minor_detail);
        BackNav.install(this);
        BottomNavHelper.applySystemBarInsets(this);

        repository = PathwaysApp.getRepository(this);
        programId = getIntent().getStringExtra(NavContract.EXTRA_PROGRAM_ID);
        if (programId == null || programId.trim().isEmpty()) {
            Log.w(TAG, "Opened without a program id");
            Toast.makeText(this, R.string.planner_error_load, Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        bookmarkButton = findViewById(R.id.btn_detail_bookmark);
        bookmarkButton.setOnClickListener(view -> toggleBookmark());

        RecyclerView checklist = findViewById(R.id.rv_detail_course_checklist);
        checklist.setLayoutManager(new LinearLayoutManager(this));
        checklist.setNestedScrollingEnabled(false);
        checklistAdapter = new CourseChecklistAdapter(this);
        checklist.setAdapter(checklistAdapter);

        RecyclerView careerList = findViewById(R.id.rv_career_outcomes);
        careerList.setLayoutManager(new LinearLayoutManager(this));
        careerList.setNestedScrollingEnabled(false);
        careerAdapter = new CareerOutcomeAdapter();
        careerList.setAdapter(careerAdapter);

        if (savedInstanceState == null) {
            repository.incrementViewCount(programId);
        }
        loadProgram();
        loadPlannerData();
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

    private void loadPlannerData() {
        repository.getPlannerData(programId, new DataCallback<PlannerData>() {
            @Override
            public void onSuccess(PlannerData result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (result == null || result.program == null) {
                    showChecklistEmpty();
                    return;
                }
                plannerData = result;
                List<Course> courses = DegreeProgressCalculator.checklistCourses(result);
                checklistAdapter.submitData(courses, result.completed);
                TextView empty = findViewById(R.id.tv_detail_checklist_empty);
                empty.setVisibility(courses.isEmpty() ? View.VISIBLE : View.GONE);
                refreshProgress();
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Log.e(TAG, "Failed to load planner data for " + programId, e);
                showChecklistEmpty();
            }
        });
    }

    private void showChecklistEmpty() {
        findViewById(R.id.tv_detail_checklist_empty).setVisibility(View.VISIBLE);
        findViewById(R.id.rv_detail_course_checklist).setVisibility(View.GONE);
        findViewById(R.id.tv_detail_progress).setVisibility(View.GONE);
        findViewById(R.id.pb_detail_progress).setVisibility(View.GONE);
    }

    private void refreshProgress() {
        if (plannerData == null) {
            return;
        }
        ProgramProgress progress = DegreeProgressCalculator.calculate(plannerData);
        TextView summary = findViewById(R.id.tv_detail_progress);
        ProgressBar progressBar = findViewById(R.id.pb_detail_progress);
        TextView remaining = findViewById(R.id.tv_detail_groups);

        if (!progress.requirementsVerified) {
            summary.setVisibility(View.GONE);
            progressBar.setVisibility(View.GONE);
            remaining.setText(R.string.planner_unverified);
            return;
        }

        summary.setVisibility(View.VISIBLE);
        progressBar.setVisibility(View.VISIBLE);
        String earned = RequirementText.credits(progress.creditsEarned);
        String required = RequirementText.credits(progress.creditsRequired);
        summary.setText(getString(R.string.planner_detail_summary,
                earned, required, progress.percent()));
        progressBar.setProgress(progress.percent());
        remaining.setText(getString(R.string.detail_remaining_courses,
                DegreeProgressCalculator.estimateRemainingCourses(plannerData, progress),
                RequirementText.credits(progress.creditsRemaining())));
    }

    /** Shows the program's type, title, department and description. */
    private void showProgram(Program program) {
        TextView typeText = findViewById(R.id.tv_detail_type);
        TextView titleText = findViewById(R.id.tv_detail_title);
        TextView departmentText = findViewById(R.id.tv_detail_department);
        TextView descriptionText = findViewById(R.id.tv_detail_description);

        String type = program.type == null ? "" : program.type;
        String credits = RequirementText.credits(program.totalCreditsRequired);
        typeText.setText(getString(R.string.planner_detail_type, type, credits));
        titleText.setText(program.title == null ? program.programId : program.title);
        departmentText.setText(program.department == null ? "" : program.department);

        boolean hasDescription = program.description != null && !program.description.isEmpty();
        descriptionText.setText(hasDescription ? program.description : "");
        descriptionText.setVisibility(hasDescription ? View.VISIBLE : View.GONE);
    }

    private void loadStudentCount() {
        repository.getProgramStudentCounts(new DataCallback<Map<String, Integer>>() {
            @Override
            public void onSuccess(Map<String, Integer> counts) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Integer students = counts == null ? null : counts.get(programId);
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

    private void showBookmark(boolean isBookmarked) {
        bookmarkButton.setText(isBookmarked ? R.string.detail_bookmarked : R.string.detail_bookmark);
    }

    private void toggleBookmark() {
        bookmarkButton.setEnabled(false);
        repository.toggleBookmark(programId, new DataCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean isBookmarked) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                bookmarkButton.setEnabled(true);
                boolean saved = isBookmarked != null && isBookmarked;
                showBookmark(saved);
                Toast.makeText(MinorDetailActivity.this,
                        saved ? R.string.detail_bookmark_added : R.string.detail_bookmark_removed,
                        Toast.LENGTH_SHORT).show();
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

    private void showCareers(List<CareerOutcome> outcomes) {
        TextView emptyText = findViewById(R.id.tv_detail_careers_empty);
        RecyclerView careerList = findViewById(R.id.rv_career_outcomes);
        careerAdapter.setData(outcomes);

        boolean isEmpty = outcomes == null || outcomes.isEmpty();
        emptyText.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        careerList.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
    }

    @Override
    public void onCourseChecked(String courseCode, boolean completed) {
        if (plannerData == null) {
            return;
        }
        if (!pendingCourseUpdates.add(courseCode)) {
            checklistAdapter.setCourseCompleted(courseCode,
                    plannerData.completed.contains(courseCode));
            return;
        }

        boolean wasCompleted = plannerData.completed.contains(courseCode);
        setCourseCompleted(courseCode, completed);
        checklistAdapter.setCourseCompleted(courseCode, completed);
        refreshProgress();

        repository.toggleCourseCompletion(courseCode, completed, new DataCallback<Void>() {
            @Override
            public void onSuccess(Void ignored) {
                pendingCourseUpdates.remove(courseCode);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                pendingCourseUpdates.remove(courseCode);
                setCourseCompleted(courseCode, wasCompleted);
                checklistAdapter.setCourseCompleted(courseCode, wasCompleted);
                refreshProgress();
                Log.e(TAG, "Could not save course progress for " + courseCode, e);
                Toast.makeText(MinorDetailActivity.this, R.string.planner_error_save,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setCourseCompleted(String courseCode, boolean completed) {
        if (completed) {
            plannerData.completed.add(courseCode);
        } else {
            plannerData.completed.remove(courseCode);
        }
    }
}
