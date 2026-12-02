package com.example.laurierpathway.ui.explore;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.example.laurierpathway.ui.detail.MinorDetailActivity;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ExploreActivity extends AppCompatActivity {

    private static final String TAG = ExploreActivity.class.getSimpleName();
    private static final String STATE_FILTER_TYPE = "explore.filter.type";
    private static final String STATE_SEARCH_QUERY = "explore.search.query";

    private final List<Program> allPrograms = new ArrayList<>();
    private ProgramCatalogAdapter adapter;
    private ChipGroup filterChipGroup;
    private TextInputEditText searchInput;
    private TextView emptyState;
    private String activeType;
    private String searchQuery = "";
    private boolean isNavigatingToDetail;
    private boolean hasLoadedPrograms;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_explore);

        BottomNavHelper.setup(this, BottomNavHelper.TAB_EXPLORE);

        RecyclerView recyclerView = findViewById(R.id.rv_explore_programs);
        filterChipGroup = findViewById(R.id.chip_group_explore_filters);
        searchInput = findViewById(R.id.et_explore_search);
        emptyState = findViewById(R.id.tv_explore_empty);

        adapter = new ProgramCatalogAdapter(this::openProgram);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setAdapter(adapter);

        if (savedInstanceState != null) {
            activeType = savedInstanceState.getString(STATE_FILTER_TYPE);
            searchQuery = savedInstanceState.getString(STATE_SEARCH_QUERY, "");
        } else {
            activeType = normalizeType(getIntent().getStringExtra(NavContract.EXTRA_INITIAL_TYPE));
        }

        filterChipGroup.check(chipIdForType(activeType));
        searchInput.setText(searchQuery);

        filterChipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            activeType = typeForChipId(group.getCheckedChipId());
            applyFilters();
        });
        searchInput.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString();
                applyFilters();
            }

            @Override
            public void afterTextChanged(android.text.Editable s) { }
        });

        loadPrograms();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        activeType = normalizeType(intent.getStringExtra(NavContract.EXTRA_INITIAL_TYPE));
        filterChipGroup.check(chipIdForType(activeType));
        applyFilters();
    }

    private void loadPrograms() {
        PathwaysRepository repository = PathwaysApp.getRepository(this);
        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {
                runOnUiThread(() -> {
                    allPrograms.clear();
                    if (result != null) {
                        allPrograms.addAll(result);
                    }
                    hasLoadedPrograms = true;
                    applyFilters();
                });
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Failed to load program catalog", e);
                runOnUiThread(() -> Snackbar.make(
                        findViewById(R.id.explore_root),
                        R.string.explore_load_error,
                        Snackbar.LENGTH_LONG
                ).show());
            }
        });
    }

    private void applyFilters() {
        if (adapter == null) {
            return;
        }
        if (!hasLoadedPrograms) {
            emptyState.setVisibility(TextView.GONE);
            return;
        }

        String query = searchQuery == null ? "" : searchQuery.trim().toLowerCase(Locale.ROOT);
        List<Program> filtered = new ArrayList<>();
        for (Program program : allPrograms) {
            if (program == null) {
                continue;
            }
            boolean matchesType = activeType == null || activeType.equalsIgnoreCase(program.type);
            boolean matchesSearch = query.isEmpty()
                    || containsIgnoreCase(program.title, query)
                    || containsIgnoreCase(program.department, query)
                    || containsIgnoreCase(program.tags, query);
            if (matchesType && matchesSearch) {
                filtered.add(program);
            }
        }

        adapter.submitList(filtered);
        boolean isEmpty = filtered.isEmpty();
        emptyState.setVisibility(isEmpty ? TextView.VISIBLE : TextView.GONE);
        emptyState.setText(allPrograms.isEmpty()
                ? R.string.explore_empty
                : (query.isEmpty() ? R.string.explore_no_filter_matches : R.string.explore_no_search_matches));
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    @Override
    protected void onResume() {
        super.onResume();
        isNavigatingToDetail = false;
    }

    private void openProgram(String programId) {
        if (isNavigatingToDetail || programId == null || programId.trim().isEmpty()) {
            return;
        }
        isNavigatingToDetail = true;
        Intent intent = new Intent(this, MinorDetailActivity.class);
        intent.putExtra(NavContract.EXTRA_PROGRAM_ID, programId);
        startActivity(intent);
    }

    private int chipIdForType(String type) {
        if ("MINOR".equals(type)) {
            return R.id.chip_explore_minors;
        }
        if ("OPTION".equals(type)) {
            return R.id.chip_explore_options;
        }
        if ("CONCENTRATION".equals(type)) {
            return R.id.chip_explore_concentrations;
        }
        return R.id.chip_explore_all;
    }

    private String typeForChipId(int chipId) {
        if (chipId == R.id.chip_explore_minors) {
            return "MINOR";
        }
        if (chipId == R.id.chip_explore_options) {
            return "OPTION";
        }
        if (chipId == R.id.chip_explore_concentrations) {
            return "CONCENTRATION";
        }
        return null;
    }

    private String normalizeType(String type) {
        if (type == null) {
            return null;
        }
        String normalized = type.trim().toUpperCase(Locale.ROOT);
        if ("MINOR".equals(normalized) || "OPTION".equals(normalized) || "CONCENTRATION".equals(normalized)) {
            return normalized;
        }
        return null;
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_FILTER_TYPE, activeType);
        outState.putString(STATE_SEARCH_QUERY, searchQuery);
    }
}
