package com.example.laurierpathway.ui.planner;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcelable;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.os.BundleCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.model.PlannerData;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.google.android.material.chip.ChipGroup;

import java.util.List;

/**
 * The Degree Path Planner checklist for one program.
 *
 * At the top: credits earned out of credits needed, and a progress bar.
 * Below: one row per requirement, showing what is done and what is left.
 *
 * All the data is loaded once. When the student ticks a course, the screen
 * works out the progress again straight away, and saves the tick in the
 * background. If saving fails, the tick is undone.
 *
 * When the phone is rotated, the open row, the chosen year and the scroll
 * position are saved and put back.
 */
public class PlannerActivity extends AppCompatActivity implements RequirementAdapter.Listener {

    private static final String TAG = PlannerActivity.class.getSimpleName();

    // Keys for saving the state when the phone is rotated.
    private static final String STATE_OPEN_ROW = "state_expanded_group";
    private static final String STATE_SCROLL = "state_scroll";
    private static final String STATE_YEAR = "state_year";

    /** The year filter chips: position 0 is "All years", then years 1 to 4. */
    private static final int[] YEAR_CHIP_IDS = {
            R.id.chip_year_all, R.id.chip_year_1, R.id.chip_year_2, R.id.chip_year_3, R.id.chip_year_4
    };

    private PathwaysRepository repository;
    private String programId;

    private RecyclerView list;
    private LinearLayoutManager layoutManager;
    private RequirementAdapter adapter;

    /** Everything loaded from the database. Null until it arrives. */
    private PlannerData data;

    /** The id of the open row, or null if none is open. */
    private String openGroupId;

    /** 0 means "All years", otherwise the chosen year (1 to 4). */
    private int year = 0;

    /** A scroll position saved before a rotation, put back once the data has loaded. */
    private Parcelable savedScrollPosition;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_planner);
        BackNav.install(this);
        BottomNavHelper.applySystemBarInsets(this);

        repository = PathwaysApp.getRepository(this);
        programId = getIntent().getStringExtra(NavContract.EXTRA_PROGRAM_ID);

        list = findViewById(R.id.rv_requirements);
        layoutManager = new LinearLayoutManager(this);
        list.setLayoutManager(layoutManager);
        adapter = new RequirementAdapter(this, this);
        list.setAdapter(adapter);

        if (savedInstanceState != null) {
            openGroupId = savedInstanceState.getString(STATE_OPEN_ROW);
            savedScrollPosition = BundleCompat.getParcelable(
                    savedInstanceState, STATE_SCROLL, Parcelable.class);
            year = savedInstanceState.getInt(STATE_YEAR, 0);
        }
        setUpYearChips();

        if (programId == null) {
            Log.w(TAG, "Opened without a program id");
            Toast.makeText(this, R.string.planner_error_load, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        loadData();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_OPEN_ROW, adapter.getExpandedGroupId());
        outState.putInt(STATE_YEAR, year);

        // If the data has not loaded yet, keep the scroll position we were given.
        if (data != null) {
            outState.putParcelable(STATE_SCROLL, layoutManager.onSaveInstanceState());
        } else {
            outState.putParcelable(STATE_SCROLL, savedScrollPosition);
        }
    }

    private void loadData() {
        repository.getPlannerData(programId, new DataCallback<PlannerData>() {
            @Override
            public void onSuccess(PlannerData result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                data = result;

                TextView title = findViewById(R.id.tv_planner_title);
                if (data.program.title != null) {
                    title.setText(data.program.title);
                } else {
                    title.setText(data.program.programId);
                }

                // How many students are in this program, from the Registrar's Report.
                TextView studentsText = findViewById(R.id.tv_planner_students);
                if (data.programStudents > 0) {
                    studentsText.setText(getString(R.string.planner_students,
                            EnrollmentStats.withCommas(data.programStudents),
                            DatabaseSeeder.ENROLLMENT_TERM));
                    studentsText.setVisibility(View.VISIBLE);
                }

                refresh();

                if (savedScrollPosition != null) {
                    layoutManager.onRestoreInstanceState(savedScrollPosition);
                    savedScrollPosition = null;
                }
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Log.e(TAG, "Failed to load planner for " + programId, e);
                Toast.makeText(PlannerActivity.this, R.string.planner_error_load,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setUpYearChips() {
        ChipGroup chips = findViewById(R.id.cg_planner_years);
        chips.check(YEAR_CHIP_IDS[year]);

        chips.setOnCheckedStateChangeListener((group, checkedIds) -> onYearChipChanged(checkedIds));
    }

    private void onYearChipChanged(List<Integer> checkedIds) {
        if (checkedIds.isEmpty()) {
            return;
        }

        int chosenYear = 0;
        for (int i = 0; i < YEAR_CHIP_IDS.length; i++) {
            if (YEAR_CHIP_IDS[i] == checkedIds.get(0)) {
                chosenYear = i;
            }
        }
        if (chosenYear == year) {
            return;
        }

        year = chosenYear;
        if (data != null) {
            refresh();
            list.scrollToPosition(0);
        }
    }

    /** Works out the progress again and redraws the whole screen. */
    private void refresh() {
        ProgramProgress progress = data.calculate();
        showSummary(progress);
        adapter.submit(data, progress, openGroupId, year);

        // The year chips only make sense when the program has real requirements.
        View yearChips = findViewById(R.id.hsv_planner_years);
        if (progress.requirementsVerified) {
            yearChips.setVisibility(View.VISIBLE);
        } else {
            yearChips.setVisibility(View.GONE);
        }

        // With a year chosen, say how many requirements that year has.
        TextView yearHint = findViewById(R.id.tv_planner_year_hint);
        if (year == 0 || !progress.requirementsVerified) {
            yearHint.setVisibility(View.GONE);
            return;
        }
        yearHint.setVisibility(View.VISIBLE);
        int rows = adapter.visibleRowCount();
        if (rows == 0) {
            yearHint.setText(getString(R.string.planner_year_none, year));
        } else {
            yearHint.setText(getResources().getQuantityString(
                    R.plurals.planner_year_hint, rows, year, rows));
        }
    }

    /** The credits, percent and progress bar at the top of the screen. */
    private void showSummary(ProgramProgress progress) {
        View cautionText = findViewById(R.id.tv_planner_caution);
        View summary = findViewById(R.id.ll_planner_summary);

        if (!progress.requirementsVerified) {
            // This program has no requirements from the calendar yet.
            cautionText.setVisibility(View.VISIBLE);
            summary.setVisibility(View.GONE);
            return;
        }
        cautionText.setVisibility(View.GONE);
        summary.setVisibility(View.VISIBLE);

        String earned = RequirementText.credits(progress.creditsEarned);
        String required = RequirementText.credits(progress.creditsRequired);
        String remaining = RequirementText.credits(progress.creditsRemaining());

        TextView creditsText = findViewById(R.id.tv_planner_credits);
        TextView percentText = findViewById(R.id.tv_planner_percent);
        TextView groupsText = findViewById(R.id.tv_planner_groups);
        ProgressBar progressBar = findViewById(R.id.pb_planner);

        creditsText.setText(getString(R.string.planner_credits_format, earned, required));
        percentText.setText(getString(R.string.planner_percent_format, progress.percent()));
        progressBar.setProgress(progress.percent());

        if (progress.isComplete()) {
            groupsText.setText(getString(R.string.planner_complete));
        } else {
            groupsText.setText(getString(R.string.planner_groups_format,
                    progress.groupsComplete, progress.groupsTotal, remaining));
        }
    }

    // Taps from the list

    /** A row was tapped: open it, or close it if it was already open. */
    @Override
    public void onRowToggled(String groupId) {
        if (groupId.equals(openGroupId)) {
            openGroupId = null;
        } else {
            openGroupId = groupId;
        }
        adapter.setExpandedGroupId(openGroupId);
    }

    /** A course was ticked or unticked. */
    @Override
    public void onCourseToggled(final String courseCode, final boolean completed) {
        if (data == null) {
            return;
        }

        // Update the screen straight away. This is posted to run a moment later, because
        // the list is rebuilt and the checkbox that was tapped is still handling its click.
        setCompleted(courseCode, completed);
        mainHandler.post(() -> refresh());

        // Save it in the background. If that fails, undo the tick.
        repository.toggleCourseCompletion(courseCode, completed, new DataCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                // Nothing to do, the screen already shows it.
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Log.e(TAG, "Saving failed for " + courseCode, e);
                setCompleted(courseCode, !completed);
                refresh();
                Toast.makeText(PlannerActivity.this, R.string.planner_error_save,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setCompleted(String courseCode, boolean completed) {
        if (completed) {
            data.completed.add(courseCode);
        } else {
            data.completed.remove(courseCode);
        }
    }
}
