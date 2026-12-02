package com.example.laurierpathway.ui.dashboard;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.data.model.EnrollmentOverview;
import com.example.laurierpathway.data.model.FacultyEnrollment;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.welcome.WelcomeActivity;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The home screen. It shows the student's saved programs and Laurier's enrollment
 * numbers from the Registrar's Report: total students, students in each faculty,
 * and the most popular majors and minors. Includes real-time search filtering
 * and Snackbar user notifications.
 */
public class DashboardActivity extends AppCompatActivity {

    private static final String TAG = DashboardActivity.class.getSimpleName();

    private EnrollmentOverview cachedOverview;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);
        BackNav.install(this);

        BottomNavHelper.setup(this, BottomNavHelper.TAB_HOME);

        Button switchRoleBtn = findViewById(R.id.btn_switch_role);
        if (switchRoleBtn != null) {
            switchRoleBtn.setOnClickListener(v -> {
                Intent intent = new Intent(this, WelcomeActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            });
        }

        setupSearchEditText();
        loadEnrollment();
    }

    private void setupSearchEditText() {
        EditText searchInput = findViewById(R.id.edit_home_search);
        if (searchInput == null) {
            return;
        }

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterPrograms(s != null ? s.toString() : "");
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void filterPrograms(String query) {
        if (cachedOverview == null) {
            return;
        }

        TextView majorsText = findViewById(R.id.tv_home_popular_majors);
        TextView minorsText = findViewById(R.id.tv_home_popular_minors);

        if (majorsText != null) {
            majorsText.setText(numberedList(filterProgramCounts(cachedOverview.popularMajors, query)));
        }
        if (minorsText != null) {
            minorsText.setText(numberedList(filterProgramCounts(cachedOverview.popularMinors, query)));
        }
    }

    public static List<EnrollmentOverview.ProgramCount> filterProgramCounts(
            List<EnrollmentOverview.ProgramCount> list, String query) {
        if (list == null) {
            return new ArrayList<>();
        }
        if (query == null || query.trim().isEmpty()) {
            return list;
        }

        String lowerQuery = query.trim().toLowerCase(Locale.US);
        List<EnrollmentOverview.ProgramCount> filtered = new ArrayList<>();
        for (EnrollmentOverview.ProgramCount item : list) {
            if (item != null && item.title != null && item.title.toLowerCase(Locale.US).contains(lowerQuery)) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_HOME);
        TextView subtitle = findViewById(R.id.tv_screen_subtitle);
        PathwaysApp.getRepository(this).getBookmarkedPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {
                if (subtitle != null && result != null) {
                    subtitle.setText(getString(R.string.home_saved_pathways_subtitle, result.size()));
                }
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Error loading bookmarked programs", e);
            }
        });
    }

    // Enrollment numbers

    private void loadEnrollment() {
        PathwaysApp.getRepository(this).getEnrollmentOverview(new DataCallback<EnrollmentOverview>() {
            @Override
            public void onSuccess(EnrollmentOverview overview) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                cachedOverview = overview;
                showEnrollment(overview);
                Snackbar.make(findViewById(android.R.id.content), R.string.home_welcome_snackbar, Snackbar.LENGTH_SHORT).show();
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Could not load enrollment numbers", e);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                TextView totalText = findViewById(R.id.tv_home_total);
                if (totalText != null) {
                    totalText.setText(R.string.home_error);
                }
            }
        });
    }

    private void showEnrollment(EnrollmentOverview overview) {
        TextView heading = findViewById(R.id.tv_home_heading);
        TextView totalText = findViewById(R.id.tv_home_total);
        TextView breakdownText = findViewById(R.id.tv_home_breakdown);
        LinearLayout facultyBars = findViewById(R.id.ll_home_faculties);
        TextView majorsText = findViewById(R.id.tv_home_popular_majors);
        TextView minorsText = findViewById(R.id.tv_home_popular_minors);
        TextView sourceText = findViewById(R.id.tv_home_source);

        if (overview == null || overview.isEmpty()) {
            if (totalText != null) {
                totalText.setText(R.string.home_error);
            }
            return;
        }

        if (heading != null) {
            heading.setText(getString(R.string.home_enrollment_heading_term, overview.term.toUpperCase()));
        }
        if (totalText != null) {
            totalText.setText(getString(R.string.home_total, EnrollmentStats.withCommas(overview.totalStudents)));
        }
        if (breakdownText != null) {
            breakdownText.setText(getString(R.string.home_breakdown,
                    EnrollmentStats.withCommas(overview.undergradStudents),
                    EnrollmentStats.withCommas(overview.graduateStudents),
                    EnrollmentStats.withCommas(overview.undergradFullTime),
                    EnrollmentStats.withCommas(overview.undergradPartTime)));
        }

        // One bar for each faculty. The biggest faculty fills the whole bar.
        if (facultyBars != null) {
            facultyBars.removeAllViews();
            int biggest = 1;
            for (FacultyEnrollment faculty : overview.faculties) {
                if (faculty.total > biggest) {
                    biggest = faculty.total;
                }
            }
            for (FacultyEnrollment faculty : overview.faculties) {
                facultyBars.addView(makeFacultyBar(faculty, biggest));
            }
        }

        if (majorsText != null) {
            majorsText.setText(numberedList(overview.popularMajors));
        }
        if (minorsText != null) {
            minorsText.setText(numberedList(overview.popularMinors));
        }
        if (sourceText != null) {
            sourceText.setText(getString(R.string.home_source, overview.term));
        }
    }

    /** "1. Honours Business Administration BBA: 3,467 students", one per line. */
    public static String numberedList(List<EnrollmentOverview.ProgramCount> programs) {
        if (programs == null || programs.isEmpty()) {
            return "• None found";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < programs.size(); i++) {
            EnrollmentOverview.ProgramCount program = programs.get(i);
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(i + 1).append(". ").append(program.title).append(": ")
                    .append(EnrollmentStats.withCommas(program.students)).append(" students");
        }
        return sb.toString();
    }

    /** One row: the faculty name, then a bar, then the number of students. */
    private LinearLayout makeFacultyBar(FacultyEnrollment faculty, int biggest) {
        float density = getResources().getDisplayMetrics().density;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        int padding = (int) (4 * density);
        row.setPadding(0, padding, 0, padding);

        // The name and number on one line.
        LinearLayout labels = new LinearLayout(this);
        labels.setOrientation(LinearLayout.HORIZONTAL);

        TextView nameText = new TextView(this);
        nameText.setText(faculty.faculty);
        nameText.setTextColor(getColor(R.color.on_surface));
        nameText.setTextSize(13);
        labels.addView(nameText, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView countText = new TextView(this);
        countText.setText(EnrollmentStats.withCommas(faculty.total));
        countText.setTextColor(getColor(R.color.on_surface_variant));
        countText.setTextSize(13);
        countText.setGravity(Gravity.END);
        labels.addView(countText, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        row.addView(labels);

        // The bar under it.
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(biggest);
        bar.setProgress(faculty.total);
        bar.setProgressTintList(ColorStateList.valueOf(getColor(R.color.laurier_gold)));
        bar.setContentDescription(faculty.faculty + ", " + faculty.total + " students");
        row.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        return row;
    }
}
