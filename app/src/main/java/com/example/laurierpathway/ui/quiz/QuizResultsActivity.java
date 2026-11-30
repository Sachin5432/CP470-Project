package com.example.laurierpathway.ui.quiz;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.model.CourseMatch;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.example.laurierpathway.ui.detail.MinorDetailActivity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Quiz results (Issue #5): the top three program matches, the student's strongest interest
 * tags, and a few courses the same scoring formula likes.
 *
 * <p>Reporting the strongest tags alongside the percentages mirrors how published interest
 * inventories present a profile - the O*NET Interest Profiler lists each person's three
 * highest-scoring types in rank order - and it stops the match numbers looking arbitrary.
 */
public class QuizResultsActivity extends AppCompatActivity {

    private static final String TAG = QuizResultsActivity.class.getSimpleName();

    private static final int SUGGESTED_COURSE_COUNT = 6;

    private int[] responses;
    private ArrayList<String> matchIds;
    private int[] matchScores;

    private LinearLayout matchContainer;
    private TextView strengthsView;
    private TextView subjectsView;
    private TextView coursesView;

    private PathwaysRepository repository;
    private final Set<String> bookmarked = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz_results);
        BackNav.install(this);

        matchContainer = findViewById(R.id.ll_results_matches);
        strengthsView  = findViewById(R.id.tv_results_strengths);
        subjectsView   = findViewById(R.id.tv_results_subjects);
        coursesView    = findViewById(R.id.tv_results_courses);
        repository     = PathwaysApp.getRepository(this);

        Intent intent = getIntent();
        matchIds    = intent.getStringArrayListExtra(NavContract.EXTRA_MATCH_IDS);
        matchScores = intent.getIntArrayExtra(NavContract.EXTRA_MATCH_SCORES);
        responses   = intent.getIntArrayExtra(NavContract.EXTRA_QUIZ_RESPONSES);

        findViewById(R.id.btn_results_retake).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(QuizResultsActivity.this, QuizActivity.class));
                finish();
            }
        });

        if (matchIds == null || matchIds.isEmpty() || matchScores == null
                || matchScores.length != matchIds.size()) {
            Log.w(TAG, "Launched without a usable match list");
            showEmptyState();
        } else {
            renderStrengths();
            loadPrograms();
            loadSuggestedCourses();
        }

        BottomNavHelper.setup(this, BottomNavHelper.TAB_QUIZ);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_QUIZ);
    }

    private void showEmptyState() {
        TextView subtitle = findViewById(R.id.tv_results_subtitle);
        subtitle.setText(R.string.quiz_results_empty);
        strengthsView.setText("-");
        subjectsView.setText("-");
        coursesView.setText("-");
    }

    // ------------------------------------------------------------ strengths

    private void renderStrengths() {
        if (responses == null) {
            strengthsView.setText("-");
            subjectsView.setText("-");
            return;
        }
        try {
            Map<String, Integer> interest = QuizScorer.toInterest(responses);
            List<String> strongest = QuizScorer.strongestTags(responses, 3);
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < strongest.size(); i++) {
                String tag = strongest.get(i);
                if (i > 0) sb.append("   ·   ");
                sb.append(tag)
                  .append(' ')
                  .append(QuizScorer.tagPercent(interest, tag))
                  .append('%');
            }
            strengthsView.setText(sb.toString());

            List<String> subjects = QuizScorer.strongSubjects(responses, 4);
            if (subjects.isEmpty()) {
                subjectsView.setText(R.string.quiz_results_no_strong_subjects);
            } else {
                subjectsView.setText(join(subjects));
            }
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "Bad response array passed to results", e);
            strengthsView.setText("-");
            subjectsView.setText("-");
        }
    }

    // ------------------------------------------------------------ matches

    private void loadPrograms() {
        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> programs) {
                if (isFinishing() || isDestroyed()) return;
                if (programs == null) {
                    showEmptyState();
                    return;
                }
                // Keep the ranked order from the quiz, not the database order.
                List<Program> ordered = new ArrayList<>();
                for (String id : matchIds) {
                    for (Program p : programs) {
                        if (p != null && id.equals(p.programId)) {
                            ordered.add(p);
                            break;
                        }
                    }
                }
                renderMatches(ordered);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Log.e(TAG, "Failed to load matched programs", e);
                Toast.makeText(QuizResultsActivity.this, R.string.quiz_error_results,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void renderMatches(List<Program> programs) {
        matchContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);

        for (int i = 0; i < programs.size(); i++) {
            final Program program = programs.get(i);
            int percent = i < matchScores.length ? matchScores[i] : 0;

            View card = inflater.inflate(R.layout.item_program_match, matchContainer, false);

            ((TextView) card.findViewById(R.id.tv_match_badge))
                    .setText(getString(R.string.quiz_match_percent, percent));
            ((TextView) card.findViewById(R.id.tv_match_type))
                    .setText(program.type == null ? "" : program.type);
            ((TextView) card.findViewById(R.id.tv_match_title))
                    .setText(program.title == null ? program.programId : program.title);
            ((TextView) card.findViewById(R.id.tv_match_department))
                    .setText(program.department == null ? "" : program.department);
            ((ProgressBar) card.findViewById(R.id.pb_match_strength)).setProgress(percent);

            // Say why, in the student's terms: which of their interests this program covers.
            List<String> tags = QuizScorer.parseTags(program.tags);
            ((TextView) card.findViewById(R.id.tv_match_reason))
                    .setText(getString(R.string.quiz_match_reason, join(tags)));

            final Button bookmarkButton = card.findViewById(R.id.btn_match_bookmark);
            bookmarkButton.setText(bookmarked.contains(program.programId)
                    ? R.string.quiz_saved : R.string.quiz_save);
            bookmarkButton.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    bookmarkButton.setEnabled(false);   // guard against a double tap
                    repository.toggleBookmark(program.programId, new DataCallback<Boolean>() {
                        @Override
                        public void onSuccess(Boolean nowBookmarked) {
                            if (isFinishing() || isDestroyed()) return;
                            bookmarkButton.setEnabled(true);
                            boolean saved = nowBookmarked != null && nowBookmarked;
                            if (saved) bookmarked.add(program.programId);
                            else bookmarked.remove(program.programId);
                            bookmarkButton.setText(saved ? R.string.quiz_saved : R.string.quiz_save);
                        }

                        @Override
                        public void onError(Exception e) {
                            if (isFinishing() || isDestroyed()) return;
                            bookmarkButton.setEnabled(true);
                            Log.e(TAG, "Bookmark toggle failed for " + program.programId, e);
                            Toast.makeText(QuizResultsActivity.this,
                                    R.string.quiz_error_bookmark, Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });

            card.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Intent detail = new Intent(QuizResultsActivity.this, MinorDetailActivity.class);
                    detail.putExtra(NavContract.EXTRA_PROGRAM_ID, program.programId);
                    if (responses != null) {
                        detail.putExtra(NavContract.EXTRA_QUIZ_RESPONSES, responses);
                    }
                    startActivity(detail);
                }
            });

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = (int) (12 * getResources().getDisplayMetrics().density);
            card.setLayoutParams(params);

            matchContainer.addView(card);
        }
    }

    private static String join(List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(values.get(i));
        }
        return sb.length() == 0 ? "-" : sb.toString();
    }

    // ------------------------------------------------------------ courses

    /**
     * Pulls the courses attached to the best-matching program and ranks them with the same
     * formula. The repository exposes courses through {@code getProgramWithDetails}, so this
     * reads the top match rather than the whole catalogue - no new repository method needed.
     */
    private void loadSuggestedCourses() {
        if (responses == null || matchIds.isEmpty()) {
            coursesView.setText("-");
            return;
        }
        final String topProgramId = matchIds.get(0);
        repository.getProgramWithDetails(topProgramId, new DataCallback<ProgramWithDetails>() {
            @Override
            public void onSuccess(ProgramWithDetails details) {
                if (isFinishing() || isDestroyed()) return;
                if (details == null || details.courses == null || details.courses.isEmpty()) {
                    coursesView.setText(R.string.quiz_results_no_courses);
                    return;
                }
                Set<String> completed = details.completedCourseCodes == null
                        ? new HashSet<String>() : details.completedCourseCodes;

                List<CourseMatch> suggested = QuizScorer.suggestNextCourses(
                        responses, details.courses, completed, SUGGESTED_COURSE_COUNT);

                if (suggested.isEmpty()) {
                    coursesView.setText(R.string.quiz_results_all_done);
                    return;
                }
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < suggested.size(); i++) {
                    CourseMatch m = suggested.get(i);
                    if (i > 0) sb.append('\n');
                    sb.append(m.courseCode)
                      .append("  —  ")
                      .append(m.title == null ? "" : m.title)
                      .append("  (")
                      .append(m.matchPercent)
                      .append("%)");
                }
                coursesView.setText(sb.toString());
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                Log.e(TAG, "Failed to load courses for " + topProgramId, e);
                coursesView.setText(R.string.quiz_results_no_courses);
            }
        });
    }
}
