package com.example.laurierpathway.ui.admin;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.SessionRoleManager;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.EnrollmentOverview;
import com.example.laurierpathway.data.model.ProgramTag;
import com.example.laurierpathway.data.model.QuizInsights;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.welcome.WelcomeActivity;

import java.text.DateFormat;
import java.util.Date;

/**
 * The admin dashboard. Only admins can open it (checked first thing in onCreate).
 *
 * It shows the most viewed, recommended and bookmarked programs, and a
 * "Quiz insights" section built from the saved quiz attempts.
 */
public class AdminAnalyticsActivity extends AppCompatActivity {

    private static final String TAG = AdminAnalyticsActivity.class.getSimpleName();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Block anyone who is not an admin before showing anything.
        SessionRoleManager roleManager = new SessionRoleManager(this);
        if (!roleManager.isAdmin()) {
            Log.w(TAG, "A non admin tried to open the admin dashboard");
            Toast.makeText(this, R.string.admin_unauthorized, Toast.LENGTH_SHORT).show();
            Intent intent = new Intent(this, WelcomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
            return;
        }

        setContentView(R.layout.activity_admin_analytics);
        BackNav.install(this);
        BottomNavHelper.applySystemBarInsets(this);

        Button resetButton = findViewById(R.id.btn_admin_reset_demo);
        resetButton.setOnClickListener(v -> resetDemoData());

        Button logoutButton = findViewById(R.id.btn_admin_logout);
        logoutButton.setOnClickListener(v -> {
            roleManager.setRole(SessionRoleManager.ROLE_STUDENT);
            Intent intent = new Intent(this, WelcomeActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });

        loadSummary();
        loadQuizInsights();
    }

    private void resetDemoData() {
        PathwaysApp.getRepository(this).resetDemoData(new DataCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                Toast.makeText(AdminAnalyticsActivity.this,
                        R.string.admin_reset_success, Toast.LENGTH_SHORT).show();
                loadSummary();
                loadQuizInsights();
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Error resetting demo data", e);
            }
        });
    }

    /** The top viewed, recommended and bookmarked programs. */
    private void loadSummary() {
        TextView summaryText = findViewById(R.id.tv_admin_summary);
        PathwaysApp.getRepository(this).getAnalyticsSummary(new DataCallback<AnalyticsSummary>() {
            @Override
            public void onSuccess(AnalyticsSummary result) {
                if (result.mostViewed.isEmpty()) {
                    return;
                }
                summaryText.setText("Top Viewed: " + result.mostViewed.get(0).title
                        + " (" + result.mostViewed.get(0).viewCount + " views)\n"
                        + "Top Recommended: " + result.mostRecommended.get(0).title
                        + " (" + result.mostRecommended.get(0).recommendCount + " recs)\n"
                        + "Top Bookmarked: " + result.mostBookmarked.get(0).title
                        + " (" + result.mostBookmarked.get(0).bookmarkCount + " saves)");
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Failed to load analytics summary", e);
            }
        });
    }

    // Quiz insights

    private void loadQuizInsights() {
        TextView summaryText = findViewById(R.id.tv_admin_quiz_summary);
        PathwaysApp.getRepository(this).getQuizInsights(new DataCallback<QuizInsights>() {
            @Override
            public void onSuccess(QuizInsights insights) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showQuizInsights(insights);
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Failed to load quiz insights", e);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                summaryText.setText(R.string.admin_quiz_error);
            }
        });
    }

    private void showQuizInsights(QuizInsights insights) {
        TextView summaryText = findViewById(R.id.tv_admin_quiz_summary);
        TextView averagesHeading = findViewById(R.id.tv_admin_quiz_averages_heading);
        LinearLayout barList = findViewById(R.id.ll_admin_tag_averages);
        barList.removeAllViews();

        if (insights.isEmpty()) {
            loadEnrollmentPlaceholder();
            return;
        }

        // The text lines at the top of the card.
        DateFormat dateFormat = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT);
        String lastQuizDate = dateFormat.format(new Date(insights.lastTakenAt));

        String text = getString(R.string.admin_quiz_total,
                insights.totalAttempts, insights.presetAttempts);
        text = text + "\n" + getString(R.string.admin_quiz_last, lastQuizDate);

        if (insights.mostCommonStrongestTag != null) {
            text = text + "\n" + getString(R.string.admin_quiz_top_interest,
                    tagName(insights.mostCommonStrongestTag),
                    insights.mostCommonStrongestTagCount, insights.totalAttempts);
        }
        if (insights.mostCommonTopProgramId != null) {
            text = text + "\n" + getString(R.string.admin_quiz_top_program,
                    insights.mostCommonTopProgramTitle,
                    insights.mostCommonTopProgramCount, insights.totalAttempts);
        }
        summaryText.setText(text);

        // One bar for each interest tag.
        averagesHeading.setVisibility(View.VISIBLE);
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            int average = 0;
            Integer value = insights.averageTagScores.get(tag);
            if (value != null) {
                average = value;
            }
            barList.addView(makeTagBar(tag, average));
        }
    }

    private void loadEnrollmentPlaceholder() {
        PathwaysApp.getRepository(this).getEnrollmentOverview(new DataCallback<EnrollmentOverview>() {
            @Override
            public void onSuccess(EnrollmentOverview overview) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showEnrollmentPlaceholder(overview);
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Failed to load enrollment overview placeholder", e);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                TextView summaryText = findViewById(R.id.tv_admin_quiz_summary);
                if (summaryText != null) {
                    summaryText.setText(R.string.admin_quiz_empty);
                }
            }
        });
    }

    private void showEnrollmentPlaceholder(EnrollmentOverview overview) {
        TextView summaryText = findViewById(R.id.tv_admin_quiz_summary);
        TextView averagesHeading = findViewById(R.id.tv_admin_quiz_averages_heading);
        LinearLayout barList = findViewById(R.id.ll_admin_tag_averages);
        barList.removeAllViews();

        if (overview == null || overview.isEmpty()) {
            summaryText.setText(R.string.admin_quiz_empty);
            averagesHeading.setVisibility(View.GONE);
            return;
        }

        String topMajorTitle = overview.popularMajors.isEmpty() ? "BBA" : overview.popularMajors.get(0).title;
        int topMajorStudents = overview.popularMajors.isEmpty() ? 0 : overview.popularMajors.get(0).students;

        String text = "University Enrollment Overview (Preset Placeholder Data):\n"
                + "Total Enrolled: " + EnrollmentStats.withCommas(overview.totalStudents) + " students ("
                + EnrollmentStats.withCommas(overview.undergradStudents) + " Undergrad, "
                + EnrollmentStats.withCommas(overview.graduateStudents) + " Grad)\n"
                + "Most Popular Major: " + topMajorTitle + " ("
                + EnrollmentStats.withCommas(topMajorStudents) + " students)\n"
                + "(Local quiz results syncing disabled until cloud database deployment)";
        summaryText.setText(text);

        averagesHeading.setVisibility(View.VISIBLE);
        averagesHeading.setText("Estimated interest distribution (from Registrar Report)");

        java.util.Map<String, Integer> presetScores = new java.util.LinkedHashMap<>();
        presetScores.put(ProgramTag.BUSINESS, 82);
        presetScores.put(ProgramTag.TECH, 74);
        presetScores.put(ProgramTag.DATA, 68);
        presetScores.put(ProgramTag.SCIENCE, 63);
        presetScores.put(ProgramTag.ARTS, 58);
        presetScores.put(ProgramTag.DESIGN, 52);
        presetScores.put(ProgramTag.HEALTH, 45);

        for (String tag : QuizQuestionBank.TAG_ORDER) {
            Integer percent = presetScores.get(tag);
            if (percent == null) {
                percent = 50;
            }
            barList.addView(makeTagBar(tag, percent));
        }
    }

    /** Builds one row: the tag name, a progress bar, and the percent. For example "Tech [====  ] 68%". */
    private LinearLayout makeTagBar(String tag, int percent) {
        float density = getResources().getDisplayMetrics().density;

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int padding = (int) (4 * density);
        row.setPadding(0, padding, 0, padding);

        TextView nameText = new TextView(this);
        nameText.setText(tagName(tag));
        nameText.setTextColor(getColor(R.color.on_surface));
        nameText.setTextSize(13);
        int nameWidth = (int) (84 * density);
        row.addView(nameText, new LinearLayout.LayoutParams(nameWidth,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgress(percent);
        bar.setProgressTintList(ColorStateList.valueOf(getColor(R.color.laurier_gold)));
        bar.setContentDescription(tagName(tag) + " " + percent + "%");
        row.addView(bar, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView percentText = new TextView(this);
        percentText.setText(getString(R.string.admin_percent, percent));
        percentText.setTextColor(getColor(R.color.on_surface_variant));
        percentText.setTextSize(13);
        percentText.setGravity(Gravity.END);
        int percentWidth = (int) (44 * density);
        row.addView(percentText, new LinearLayout.LayoutParams(percentWidth,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        return row;
    }

    /** Turns "TECH" into "Tech". */
    private static String tagName(String tag) {
        if (tag == null || tag.isEmpty()) {
            return "";
        }
        String firstLetter = tag.substring(0, 1);
        String rest = tag.substring(1).toLowerCase();
        return firstLetter + rest;
    }
}
