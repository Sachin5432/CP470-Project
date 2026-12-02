package com.example.laurierpathway.ui.admin;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.SessionRoleManager;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.QuizInsights;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.example.laurierpathway.ui.detail.MinorDetailActivity;
import com.example.laurierpathway.ui.welcome.WelcomeActivity;
import com.google.android.material.snackbar.Snackbar;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * The admin dashboard. Only admins can open it (checked first thing in onCreate).
 *
 * It shows ranked lists of most viewed, recommended and bookmarked programs,
 * interactive filter searching, reset demo data with a custom dialog & Snackbar notifications,
 * and a "Quiz insights" section built from saved quiz attempts. Tapping any program row opens
 * MinorDetailActivity.
 */
public class AdminAnalyticsActivity extends AppCompatActivity {

    private static final String TAG = AdminAnalyticsActivity.class.getSimpleName();

    private ArrayAdapter<AnalyticsItem> analyticsAdapter;
    private final List<AnalyticsItem> analyticsItemList = new ArrayList<>();

    public static class AnalyticsItem {
        public final String programId;
        public final String title;
        public final String subtitle;

        public AnalyticsItem(String programId, String title, String subtitle) {
            this.programId = programId;
            this.title = title;
            this.subtitle = subtitle;
        }

        @Override
        public String toString() {
            return title + " " + subtitle;
        }
    }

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

        setupAnalyticsListView();
        setupFilterEditText();

        Button resetButton = findViewById(R.id.btn_admin_reset_demo);
        if (resetButton != null) {
            resetButton.setOnClickListener(v -> confirmResetDemoData());
        }

        Button logoutButton = findViewById(R.id.btn_admin_logout);
        if (logoutButton != null) {
            logoutButton.setOnClickListener(v -> {
                roleManager.setRole(SessionRoleManager.ROLE_STUDENT);
                Intent intent = new Intent(this, WelcomeActivity.class);
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                startActivity(intent);
                finish();
            });
        }

        loadSummary();
        loadQuizInsights();
    }

    private void setupAnalyticsListView() {
        ListView listView = findViewById(R.id.lv_admin_analytics);
        if (listView == null) {
            return;
        }

        analyticsAdapter = new ArrayAdapter<AnalyticsItem>(this, R.layout.item_admin_analytics_row, analyticsItemList) {
            @NonNull
            @Override
            public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
                if (convertView == null) {
                    convertView = LayoutInflater.from(getContext()).inflate(R.layout.item_admin_analytics_row, parent, false);
                }
                AnalyticsItem item = getItem(position);
                if (item != null) {
                    TextView title = convertView.findViewById(R.id.tv_admin_item_title);
                    TextView subtitle = convertView.findViewById(R.id.tv_admin_item_subtitle);
                    if (title != null) {
                        title.setText(item.title);
                    }
                    if (subtitle != null) {
                        subtitle.setText(item.subtitle);
                    }
                }
                return convertView;
            }
        };
        listView.setAdapter(analyticsAdapter);

        listView.setOnItemClickListener((parent, view, position, id) -> {
            if (analyticsAdapter == null) {
                return;
            }
            AnalyticsItem item = analyticsAdapter.getItem(position);
            if (item != null && item.programId != null && !item.programId.isEmpty()) {
                Intent intent = new Intent(this, MinorDetailActivity.class);
                intent.putExtra(NavContract.EXTRA_PROGRAM_ID, item.programId);
                startActivity(intent);
            }
        });
    }

    private void setupFilterEditText() {
        EditText filterInput = findViewById(R.id.edit_admin_filter);
        if (filterInput == null) {
            return;
        }

        filterInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (analyticsAdapter != null) {
                    analyticsAdapter.getFilter().filter(s);
                }
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void confirmResetDemoData() {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_reset_demo, null, false);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(dialogView)
                .create();

        Button btnCancel = dialogView.findViewById(R.id.btn_dialog_cancel);
        Button btnConfirm = dialogView.findViewById(R.id.btn_dialog_confirm);

        if (btnCancel != null) {
            btnCancel.setOnClickListener(v -> dialog.dismiss());
        }

        if (btnConfirm != null) {
            btnConfirm.setOnClickListener(v -> {
                dialog.dismiss();
                executeResetDemoData();
            });
        }

        dialog.show();
    }

    private void executeResetDemoData() {
        PathwaysApp.getRepository(this).resetDemoData(new DataCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                View root = findViewById(R.id.admin_root_layout);
                if (root != null) {
                    Snackbar.make(root, R.string.admin_reset_success, Snackbar.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(AdminAnalyticsActivity.this, R.string.admin_reset_success, Toast.LENGTH_SHORT).show();
                }
                loadSummary();
                loadQuizInsights();
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Error resetting demo data", e);
                View root = findViewById(R.id.admin_root_layout);
                if (root != null) {
                    Snackbar.make(root, R.string.admin_reset_error, Snackbar.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(AdminAnalyticsActivity.this, R.string.admin_reset_error, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    /** Ranked lists of top viewed, recommended and bookmarked programs. */
    private void loadSummary() {
        PathwaysApp.getRepository(this).getAnalyticsSummary(new DataCallback<AnalyticsSummary>() {
            @Override
            public void onSuccess(AnalyticsSummary result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showSummary(result);
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Failed to load analytics summary", e);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                View root = findViewById(R.id.admin_root_layout);
                if (root != null) {
                    Snackbar.make(root, R.string.admin_summary_empty, Snackbar.LENGTH_SHORT).show();
                }
            }
        });
    }

    private void showSummary(AnalyticsSummary summary) {
        List<AnalyticsItem> newItems = new ArrayList<>();

        if (summary != null) {
            appendCategoryItems(newItems, getString(R.string.admin_top_viewed_heading), summary.mostViewed, getString(R.string.admin_views_unit), 1);
            appendCategoryItems(newItems, getString(R.string.admin_top_recommended_heading), summary.mostRecommended, getString(R.string.admin_recs_unit), 2);
            appendCategoryItems(newItems, getString(R.string.admin_top_bookmarked_heading), summary.mostBookmarked, getString(R.string.admin_bookmarks_unit), 3);
        }

        if (analyticsAdapter != null) {
            analyticsAdapter.clear();
            analyticsAdapter.addAll(newItems);
            analyticsAdapter.notifyDataSetChanged();
        }
    }

    private void appendCategoryItems(List<AnalyticsItem> dest, String heading, List<Program> list, String unitLabel, int metricType) {
        if (list == null || list.isEmpty()) {
            dest.add(new AnalyticsItem(null, heading, getString(R.string.admin_none_recorded)));
            return;
        }
        int count = Math.min(list.size(), 3);
        for (int i = 0; i < count; i++) {
            Program p = list.get(i);
            int countValue;
            if (metricType == 1) {
                countValue = p.viewCount;
            } else if (metricType == 2) {
                countValue = p.recommendCount;
            } else {
                countValue = p.bookmarkCount;
            }
            String title = (i + 1) + ". " + p.title;
            String subtitle = heading + " · " + countValue + " " + unitLabel;
            dest.add(new AnalyticsItem(p.programId, title, subtitle));
        }
    }

    // Quiz insights

    private void loadQuizInsights() {
        TextView summaryText = findViewById(R.id.tv_admin_quiz_summary);
        if (summaryText == null) {
            return;
        }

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

        if (barList != null) {
            barList.removeAllViews();
        }

        if (insights == null || insights.isEmpty()) {
            if (summaryText != null) {
                summaryText.setText(R.string.admin_quiz_empty);
            }
            if (averagesHeading != null) {
                averagesHeading.setVisibility(View.GONE);
            }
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
        if (summaryText != null) {
            summaryText.setText(text);
        }

        // One bar for each interest tag.
        if (averagesHeading != null) {
            averagesHeading.setVisibility(View.VISIBLE);
        }
        if (barList != null) {
            for (String tag : QuizQuestionBank.TAG_ORDER) {
                int average = 0;
                Integer value = insights.averageTagScores.get(tag);
                if (value != null) {
                    average = value;
                }
                barList.addView(makeTagBar(tag, average));
            }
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
    public static String tagName(String tag) {
        if (tag == null || tag.isEmpty()) {
            return "";
        }
        String firstLetter = tag.substring(0, 1);
        String rest = tag.substring(1).toLowerCase();
        return firstLetter + rest;
    }
}
