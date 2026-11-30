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

import java.util.List;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.os.BundleCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.model.PlannerData;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;

/**
 * Degree Path Planner (course checklist) for one program.
 *
 * <p>Shows each requirement with what is needed, what the student has done toward it and
 * what is left, under a header of credits earned vs required. No prerequisite graph: this
 * answers <i>what is left</i>, not <i>what order</i>.
 *
 * <p><b>Data flow.</b> One repository call loads the program's rules, the catalogue and the
 * completed set ({@link PlannerData}) on the IO executor. After that, ticking a course
 * updates the completed set, re-runs the calculator locally and rebinds - instant - while
 * the tick is saved in the background through {@code toggleCourseCompletion}. A failed save
 * rolls the tick back.
 *
 * <p><b>Rotation.</b> The expanded row and the list's scroll position go into
 * {@code onSaveInstanceState} and are re-applied once the data has reloaded. Ticks need no
 * saving: each one is already in the database.
 */
public class PlannerActivity extends AppCompatActivity implements RequirementAdapter.Listener {

    private static final String TAG = PlannerActivity.class.getSimpleName();

    private static final String STATE_EXPANDED = "state_expanded_group";
    private static final String STATE_SCROLL   = "state_scroll";
    private static final String STATE_YEAR     = "state_year";

    /** Chip ids in year order: index 0 is "All years", then years 1..4. */
    private static final int[] YEAR_CHIPS = {
            R.id.chip_year_all, R.id.chip_year_1, R.id.chip_year_2, R.id.chip_year_3, R.id.chip_year_4
    };

    private PathwaysRepository repository;
    private String programId;

    private RecyclerView list;
    private LinearLayoutManager layoutManager;
    private RequirementAdapter adapter;

    private PlannerData data;
    private String expandedGroupId;
    /** 0 = all years (the requirement checklist), otherwise 1..4. */
    private int year;
    private Parcelable pendingScrollState;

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
        adapter = new RequirementAdapter(this);
        list.setAdapter(adapter);

        if (savedInstanceState != null) {
            expandedGroupId = savedInstanceState.getString(STATE_EXPANDED);
            pendingScrollState = BundleCompat.getParcelable(
                    savedInstanceState, STATE_SCROLL, Parcelable.class);
            year = savedInstanceState.getInt(STATE_YEAR, 0);
        }
        setUpYearChips();

        if (programId == null) {
            Log.w(TAG, "Launched without a program id");
            Toast.makeText(this, R.string.planner_error_load, Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        load();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_EXPANDED, adapter.getExpandedGroupId());
        outState.putInt(STATE_YEAR, year);
        // Before the data arrives the layout manager has nothing to save; keep what we had.
        outState.putParcelable(STATE_SCROLL, data != null
                ? layoutManager.onSaveInstanceState() : pendingScrollState);
    }

    private void load() {
        repository.getPlannerData(programId, new DataCallback<PlannerData>() {
            @Override
            public void onSuccess(PlannerData result) {
                if (isFinishing() || isDestroyed()) return;
                data = result;
                ((TextView) findViewById(R.id.tv_planner_title)).setText(
                        data.program.title == null ? data.program.programId : data.program.title);
                render();
                if (pendingScrollState != null) {
                    layoutManager.onRestoreInstanceState(pendingScrollState);
                    pendingScrollState = null;
                }
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Log.e(TAG, "Failed to load planner for " + programId, e);
                Toast.makeText(PlannerActivity.this, R.string.planner_error_load,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void setUpYearChips() {
        ChipGroup chips = findViewById(R.id.cg_planner_years);
        chips.check(YEAR_CHIPS[year]);
        chips.setOnCheckedStateChangeListener(new ChipGroup.OnCheckedStateChangeListener() {
            @Override
            public void onCheckedChanged(@NonNull ChipGroup group, @NonNull List<Integer> checkedIds) {
                if (checkedIds.isEmpty()) return;
                int picked = 0;
                for (int i = 0; i < YEAR_CHIPS.length; i++) {
                    if (YEAR_CHIPS[i] == checkedIds.get(0)) picked = i;
                }
                if (picked == year) return;
                year = picked;
                if (data != null) {
                    render();
                    list.scrollToPosition(0);
                }
            }
        });
    }

    /** Recomputes from {@link #data} and rebinds the header and every row. */
    private void render() {
        ProgramProgress progress = data.calculate();
        renderHeader(progress);
        adapter.submit(data, progress, expandedGroupId, year);

        TextView hint = findViewById(R.id.tv_planner_year_hint);
        findViewById(R.id.hsv_planner_years).setVisibility(
                progress.requirementsVerified ? View.VISIBLE : View.GONE);
        if (year == 0 || !progress.requirementsVerified) {
            hint.setVisibility(View.GONE);
        } else {
            hint.setVisibility(View.VISIBLE);
            hint.setText(adapter.visibleRowCount() == 0
                    ? getString(R.string.planner_year_none, year)
                    : getResources().getQuantityString(R.plurals.planner_year_hint,
                            adapter.visibleRowCount(), year, adapter.visibleRowCount()));
        }
    }

    private void renderHeader(ProgramProgress p) {
        boolean verified = p.requirementsVerified;
        findViewById(R.id.tv_planner_caution).setVisibility(verified ? View.GONE : View.VISIBLE);
        findViewById(R.id.ll_planner_summary).setVisibility(verified ? View.VISIBLE : View.GONE);
        if (!verified) return;

        ((TextView) findViewById(R.id.tv_planner_credits)).setText(getString(
                R.string.planner_credits_format,
                RequirementText.credits(p.creditsEarned), RequirementText.credits(p.creditsRequired)));
        ((TextView) findViewById(R.id.tv_planner_percent))
                .setText(getString(R.string.planner_percent_format, p.percent()));
        ((ProgressBar) findViewById(R.id.pb_planner)).setProgress(p.percent());
        ((TextView) findViewById(R.id.tv_planner_groups)).setText(p.isComplete()
                ? getString(R.string.planner_complete)
                : getString(R.string.planner_groups_format, p.groupsComplete, p.groupsTotal,
                        RequirementText.credits(p.creditsRemaining())));
    }

    // ------------------------------------------------------------ adapter callbacks

    @Override
    public void onRowToggled(String groupId) {
        expandedGroupId = groupId.equals(expandedGroupId) ? null : groupId;
        adapter.setExpandedGroupId(expandedGroupId);
    }

    @Override
    public void onCourseToggled(final String courseCode, final boolean completed) {
        if (data == null) return;
        setCompleted(courseCode, completed);
        // Post: the tapped checkbox is rebuilt by the rebind, so don't do it inside its callback.
        mainHandler.post(this::render);

        repository.toggleCourseCompletion(courseCode, completed, new DataCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                // Already shown.
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Log.e(TAG, "Saving completion failed for " + courseCode, e);
                setCompleted(courseCode, !completed);
                render();
                Toast.makeText(PlannerActivity.this, R.string.planner_error_save,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void setCompleted(String code, boolean completed) {
        if (completed) data.completed.add(code);
        else data.completed.remove(code);
    }
}
