package com.example.laurierpathway.ui.planner;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Planner tab: a searchable list of every program with the student's progress in each.
 * Tapping a program opens its checklist (PlannerActivity).
 *
 * The progress is loaded again in onResume, so ticks made in a checklist show up
 * when the student comes back to this list.
 */
public class ProgramPickerActivity extends AppCompatActivity implements ProgramPickerAdapter.Listener {

    private static final String TAG = ProgramPickerActivity.class.getSimpleName();

    private PathwaysRepository repository;
    private ProgramPickerAdapter adapter;
    private EditText searchBox;
    private ChipGroup typeChips;
    private TextView countText;

    /** Every program, sorted. Null until loaded. */
    private List<Program> programs;

    /** How many students are in each program. Empty until loaded. */
    private Map<String, Integer> studentCounts = new HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_program_picker);
        BackNav.install(this);
        BottomNavHelper.setup(this, BottomNavHelper.TAB_PLANNER);

        repository = PathwaysApp.getRepository(this);
        searchBox = findViewById(R.id.et_picker_search);
        typeChips = findViewById(R.id.cg_picker_types);
        countText = findViewById(R.id.tv_picker_count);

        RecyclerView list = findViewById(R.id.rv_programs);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProgramPickerAdapter(this);
        list.setAdapter(adapter);

        // Filter the list every time the search text changes.
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                applyFilter();
            }
        });

        // Filter the list every time a type chip is picked.
        typeChips.setOnCheckedStateChangeListener((group, checkedIds) -> applyFilter());
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_PLANNER);
        loadPrograms();
    }

    /** Step 1: load the programs. */
    private void loadPrograms() {
        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                programs = sortPrograms(result);
                loadStudentCounts();
            }

            @Override
            public void onError(Exception e) {
                showError(e);
            }
        });
    }

    /** Step 2: load how many students are in each program. */
    private void loadStudentCounts() {
        repository.getProgramStudentCounts(new DataCallback<Map<String, Integer>>() {
            @Override
            public void onSuccess(Map<String, Integer> counts) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                studentCounts = counts;
                loadProgress();
            }

            @Override
            public void onError(Exception e) {
                // The list still works without the student counts.
                Log.w(TAG, "Could not load student counts", e);
                loadProgress();
            }
        });
    }

    /** Step 3: load the student's progress in every program, then show the list. */
    private void loadProgress() {
        repository.getAllProgramProgress(new DataCallback<List<ProgramProgress>>() {
            @Override
            public void onSuccess(List<ProgramProgress> result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Map<String, ProgramProgress> progressById = new HashMap<>();
                if (result != null) {
                    for (ProgramProgress progress : result) {
                        progressById.put(progress.programId, progress);
                    }
                }
                adapter.setData(programs, progressById, studentCounts);
                applyFilter();
            }

            @Override
            public void onError(Exception e) {
                showError(e);
            }
        });
    }

    private void showError(Exception e) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        Log.e(TAG, "Failed to load programs", e);
        Toast.makeText(this, R.string.planner_error_load, Toast.LENGTH_LONG).show();
    }

    /** Majors first, then minors, options and concentrations. A to Z inside each type. */
    private static List<Program> sortPrograms(List<Program> unsorted) {
        List<Program> sorted = new ArrayList<>();
        if (unsorted != null) {
            sorted.addAll(unsorted);
        }

        Collections.sort(sorted, new Comparator<Program>() {
            @Override
            public int compare(Program a, Program b) {
                int typeA = typeRank(a.type);
                int typeB = typeRank(b.type);
                if (typeA != typeB) {
                    return typeA - typeB;
                }
                String titleA = String.valueOf(a.title);
                String titleB = String.valueOf(b.title);
                return titleA.compareToIgnoreCase(titleB);
            }
        });
        return sorted;
    }

    /** The order types are listed in. Unknown types go last. */
    private static int typeRank(String type) {
        if ("MAJOR".equals(type)) {
            return 0;
        }
        if ("MINOR".equals(type)) {
            return 1;
        }
        if ("OPTION".equals(type)) {
            return 2;
        }
        if ("CONCENTRATION".equals(type)) {
            return 3;
        }
        return 4;
    }

    /** Shows only the programs that match the search text and the chosen type. */
    private void applyFilter() {
        if (programs == null) {
            return;
        }

        String type = null;   // null means every type
        int checkedChip = typeChips.getCheckedChipId();
        if (checkedChip == R.id.chip_type_major) {
            type = "MAJOR";
        } else if (checkedChip == R.id.chip_type_minor) {
            type = "MINOR";
        } else if (checkedChip == R.id.chip_type_option) {
            type = "OPTION";
        } else if (checkedChip == R.id.chip_type_concentration) {
            type = "CONCENTRATION";
        }

        String searchText = searchBox.getText().toString();
        int shownCount = adapter.filter(searchText, type);
        countText.setText(getResources().getQuantityString(R.plurals.picker_count, shownCount, shownCount));
    }

    @Override
    public void onProgramPicked(Program program) {
        Intent intent = new Intent(this, PlannerActivity.class);
        intent.putExtra(NavContract.EXTRA_PROGRAM_ID, program.programId);
        startActivity(intent);
    }
}
