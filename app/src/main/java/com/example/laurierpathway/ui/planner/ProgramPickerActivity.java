package com.example.laurierpathway.ui.planner;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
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
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Degree Path Planner entry point, reachable from the bottom bar without taking the quiz:
 * pick a minor, option or concentration and open its checklist.
 *
 * <p>Each program shows the student's progress in it, so the list doubles as an overview.
 * Progress reloads in {@code onResume}, so ticks made in a checklist show up on return.
 *
 * <p>Rotation: the search box and the type chip keep their state through the framework
 * (both have ids); the list is re-filtered from them once the data reloads.
 */
public class ProgramPickerActivity extends AppCompatActivity implements ProgramPickerAdapter.Listener {

    private static final String TAG = ProgramPickerActivity.class.getSimpleName();
    private static final List<String> TYPE_ORDER =
            Arrays.asList("MAJOR", "MINOR", "OPTION", "CONCENTRATION");

    private PathwaysRepository repository;
    private ProgramPickerAdapter adapter;
    private EditText search;
    private ChipGroup types;
    private TextView count;

    private List<Program> programs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_program_picker);
        BackNav.install(this);
        BottomNavHelper.setup(this, BottomNavHelper.TAB_PLANNER);

        repository = PathwaysApp.getRepository(this);
        search = findViewById(R.id.et_picker_search);
        types = findViewById(R.id.cg_picker_types);
        count = findViewById(R.id.tv_picker_count);

        RecyclerView list = findViewById(R.id.rv_programs);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new ProgramPickerAdapter(this);
        list.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { applyFilter(); }
        });
        types.setOnCheckedStateChangeListener(new ChipGroup.OnCheckedStateChangeListener() {
            @Override
            public void onCheckedChanged(@NonNull ChipGroup group, @NonNull List<Integer> ids) {
                applyFilter();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_PLANNER);
        load();
    }

    private void load() {
        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {
                if (isFinishing() || isDestroyed()) return;
                programs = sorted(result);
                loadProgress();
            }

            @Override
            public void onError(Exception e) {
                showError(e);
            }
        });
    }

    private void loadProgress() {
        repository.getAllProgramProgress(new DataCallback<List<ProgramProgress>>() {
            @Override
            public void onSuccess(List<ProgramProgress> result) {
                if (isFinishing() || isDestroyed()) return;
                Map<String, ProgramProgress> byId = new HashMap<>();
                if (result != null) {
                    for (ProgramProgress p : result) byId.put(p.programId, p);
                }
                adapter.setData(programs, byId);
                applyFilter();
            }

            @Override
            public void onError(Exception e) {
                showError(e);
            }
        });
    }

    private void showError(Exception e) {
        if (isFinishing() || isDestroyed()) return;
        Log.e(TAG, "Failed to load programs", e);
        Toast.makeText(this, R.string.planner_error_load, Toast.LENGTH_LONG).show();
    }

    /** Majors, then minors, options and concentrations; alphabetical within each. */
    private static List<Program> sorted(List<Program> in) {
        List<Program> out = in == null ? new ArrayList<Program>() : new ArrayList<>(in);
        Collections.sort(out, new Comparator<Program>() {
            @Override
            public int compare(Program a, Program b) {
                int ta = rank(a.type), tb = rank(b.type);
                if (ta != tb) return ta - tb;
                return String.valueOf(a.title).compareToIgnoreCase(String.valueOf(b.title));
            }
        });
        return out;
    }

    private static int rank(String type) {
        int i = TYPE_ORDER.indexOf(type);
        return i < 0 ? TYPE_ORDER.size() : i;
    }

    private void applyFilter() {
        if (programs == null) return;
        String type = null;
        int checked = types.getCheckedChipId();
        if (checked == R.id.chip_type_major) type = "MAJOR";
        else if (checked == R.id.chip_type_minor) type = "MINOR";
        else if (checked == R.id.chip_type_option) type = "OPTION";
        else if (checked == R.id.chip_type_concentration) type = "CONCENTRATION";
        int shown = adapter.filter(search.getText().toString(), type);
        count.setText(getResources().getQuantityString(R.plurals.picker_count, shown, shown));
    }

    @Override
    public void onProgramPicked(Program program) {
        Intent intent = new Intent(this, PlannerActivity.class);
        intent.putExtra(NavContract.EXTRA_PROGRAM_ID, program.programId);
        startActivity(intent);
    }
}
