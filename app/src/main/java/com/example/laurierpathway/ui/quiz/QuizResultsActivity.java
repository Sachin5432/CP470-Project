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
 * The quiz results screen. It shows:
 *   the student's three strongest interests,
 *   the subjects they rated Strong or better,
 *   their top three program matches (each can be saved or opened),
 *   a few courses from the best match that they might like.
 */
public class QuizResultsActivity extends AppCompatActivity {

    private static final String TAG = QuizResultsActivity.class.getSimpleName();

    /** How many course suggestions to show. */
    private static final int SUGGESTED_COURSE_COUNT = 6;

    /** Shown when there is nothing to show in a section. */
    private static final String NOTHING = "None";

    // Sent here by the quiz screen.
    private int[] answers;
    private ArrayList<String> matchIds;
    private int[] matchScores;

    private LinearLayout matchList;
    private TextView strengthsText;
    private TextView subjectsText;
    private TextView coursesText;

    private PathwaysRepository repository;

    /** The programs the student saved on this screen. */
    private final Set<String> savedPrograms = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz_results);
        BackNav.install(this);

        matchList = findViewById(R.id.ll_results_matches);
        strengthsText = findViewById(R.id.tv_results_strengths);
        subjectsText = findViewById(R.id.tv_results_subjects);
        coursesText = findViewById(R.id.tv_results_courses);
        repository = PathwaysApp.getRepository(this);

        Intent intent = getIntent();
        matchIds = intent.getStringArrayListExtra(NavContract.EXTRA_MATCH_IDS);
        matchScores = intent.getIntArrayExtra(NavContract.EXTRA_MATCH_SCORES);
        answers = intent.getIntArrayExtra(NavContract.EXTRA_QUIZ_RESPONSES);

        Button retakeButton = findViewById(R.id.btn_results_retake);
        retakeButton.setOnClickListener(v -> {
            startActivity(new Intent(this, QuizActivity.class));
            finish();
        });

        boolean hasMatches = matchIds != null
                && !matchIds.isEmpty()
                && matchScores != null
                && matchScores.length == matchIds.size();

        if (hasMatches) {
            showStrengths();
            loadMatchedPrograms();
            loadSuggestedCourses();
        } else {
            Log.w(TAG, "Opened without any matches");
            showEmptyScreen();
        }

        BottomNavHelper.setup(this, BottomNavHelper.TAB_QUIZ);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_QUIZ);
    }

    private void showEmptyScreen() {
        TextView subtitle = findViewById(R.id.tv_results_subtitle);
        subtitle.setText(R.string.quiz_results_empty);
        strengthsText.setText(NOTHING);
        subjectsText.setText(NOTHING);
        coursesText.setText(NOTHING);
    }

    // Strongest interests and subjects

    private void showStrengths() {
        if (answers == null) {
            strengthsText.setText(NOTHING);
            subjectsText.setText(NOTHING);
            return;
        }

        try {
            // For example: "DESIGN 100%   ·   TECH 75%   ·   ARTS 46%"
            Map<String, Integer> tagScores = QuizScorer.toInterest(answers);
            List<String> topTags = QuizScorer.strongestTags(answers, 3);
            String text = "";
            for (int i = 0; i < topTags.size(); i++) {
                String tag = topTags.get(i);
                if (i > 0) {
                    text = text + "   ·   ";
                }
                text = text + tag + " " + QuizScorer.tagPercent(tagScores, tag) + "%";
            }
            strengthsText.setText(text);

            List<String> strongSubjects = QuizScorer.strongSubjects(answers, 4);
            if (strongSubjects.isEmpty()) {
                subjectsText.setText(R.string.quiz_results_no_strong_subjects);
            } else {
                subjectsText.setText(joinWithCommas(strongSubjects));
            }
        } catch (IllegalArgumentException e) {
            Log.w(TAG, "The answers sent to the results screen were not valid", e);
            strengthsText.setText(NOTHING);
            subjectsText.setText(NOTHING);
        }
    }

    // Program matches

    private void loadMatchedPrograms() {
        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> programs) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (programs == null) {
                    showEmptyScreen();
                    return;
                }

                // Put the programs in the same order as the quiz ranked them.
                List<Program> matchedPrograms = new ArrayList<>();
                for (String id : matchIds) {
                    Program program = findProgram(programs, id);
                    if (program != null) {
                        matchedPrograms.add(program);
                    }
                }
                showMatches(matchedPrograms);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Log.e(TAG, "Failed to load matched programs", e);
                Toast.makeText(QuizResultsActivity.this, R.string.quiz_error_results,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Finds a program by id in a list, or returns null. */
    private static Program findProgram(List<Program> programs, String programId) {
        for (Program program : programs) {
            if (program != null && programId.equals(program.programId)) {
                return program;
            }
        }
        return null;
    }

    private void showMatches(List<Program> programs) {
        matchList.removeAllViews();
        for (int i = 0; i < programs.size(); i++) {
            int percent = 0;
            if (i < matchScores.length) {
                percent = matchScores[i];
            }
            addMatchCard(programs.get(i), percent);
        }
    }

    /** Adds one program card to the list. */
    private void addMatchCard(final Program program, int percent) {
        View card = LayoutInflater.from(this).inflate(R.layout.item_program_match, matchList, false);

        TextView badge = card.findViewById(R.id.tv_match_badge);
        TextView typeText = card.findViewById(R.id.tv_match_type);
        TextView titleText = card.findViewById(R.id.tv_match_title);
        TextView departmentText = card.findViewById(R.id.tv_match_department);
        TextView reasonText = card.findViewById(R.id.tv_match_reason);
        ProgressBar strengthBar = card.findViewById(R.id.pb_match_strength);
        Button saveButton = card.findViewById(R.id.btn_match_bookmark);

        badge.setText(getString(R.string.quiz_match_percent, percent));
        typeText.setText(textOrBlank(program.type));
        departmentText.setText(textOrBlank(program.department));
        if (program.title != null) {
            titleText.setText(program.title);
        } else {
            titleText.setText(program.programId);
        }
        strengthBar.setProgress(percent);

        // Tell the student which of their interests this program covers.
        List<String> tags = QuizScorer.parseTags(program.tags);
        reasonText.setText(getString(R.string.quiz_match_reason, joinWithCommas(tags)));

        if (savedPrograms.contains(program.programId)) {
            saveButton.setText(R.string.quiz_saved);
        } else {
            saveButton.setText(R.string.quiz_save);
        }
        saveButton.setOnClickListener(v -> toggleSaved(program, saveButton));

        // Tapping the card opens the program's detail screen.
        card.setOnClickListener(v -> {
            Intent detail = new Intent(this, MinorDetailActivity.class);
            detail.putExtra(NavContract.EXTRA_PROGRAM_ID, program.programId);
            if (answers != null) {
                detail.putExtra(NavContract.EXTRA_QUIZ_RESPONSES, answers);
            }
            startActivity(detail);
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        float density = getResources().getDisplayMetrics().density;
        params.bottomMargin = (int) (12 * density);
        card.setLayoutParams(params);

        matchList.addView(card);
    }

    /** Saves or un-saves a program when its Save button is pressed. */
    private void toggleSaved(final Program program, final Button saveButton) {
        saveButton.setEnabled(false);   // stops a double tap while saving

        repository.toggleBookmark(program.programId, new DataCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean isSaved) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                saveButton.setEnabled(true);
                if (isSaved != null && isSaved) {
                    savedPrograms.add(program.programId);
                    saveButton.setText(R.string.quiz_saved);
                } else {
                    savedPrograms.remove(program.programId);
                    saveButton.setText(R.string.quiz_save);
                }
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                saveButton.setEnabled(true);
                Log.e(TAG, "Could not save " + program.programId, e);
                Toast.makeText(QuizResultsActivity.this, R.string.quiz_error_bookmark,
                        Toast.LENGTH_SHORT).show();
            }
        });
    }

    // Course suggestions

    /** Loads the courses of the best match and shows the ones that fit the student best. */
    private void loadSuggestedCourses() {
        if (answers == null || matchIds.isEmpty()) {
            coursesText.setText(NOTHING);
            return;
        }

        final String bestProgramId = matchIds.get(0);
        repository.getProgramWithDetails(bestProgramId, new DataCallback<ProgramWithDetails>() {
            @Override
            public void onSuccess(ProgramWithDetails details) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (details == null || details.courses == null || details.courses.isEmpty()) {
                    coursesText.setText(R.string.quiz_results_no_courses);
                    return;
                }
                showSuggestedCourses(details);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Log.e(TAG, "Failed to load courses for " + bestProgramId, e);
                coursesText.setText(R.string.quiz_results_no_courses);
            }
        });
    }

    private void showSuggestedCourses(ProgramWithDetails details) {
        Set<String> completed = details.completedCourseCodes;
        if (completed == null) {
            completed = new HashSet<>();
        }

        List<CourseMatch> suggestions = QuizScorer.suggestNextCourses(
                answers, details.courses, completed, SUGGESTED_COURSE_COUNT);

        if (suggestions.isEmpty()) {
            coursesText.setText(R.string.quiz_results_all_done);
            return;
        }

        // One course per line, for example "CP104: Introduction to Programming (80%)"
        String text = "";
        for (int i = 0; i < suggestions.size(); i++) {
            CourseMatch course = suggestions.get(i);
            if (i > 0) {
                text = text + "\n";
            }
            text = text + course.courseCode + ": " + textOrBlank(course.title)
                    + " (" + course.matchPercent + "%)";
        }
        coursesText.setText(text);
    }

    // Small helpers

    /** Joins words with ", ", or returns "None" if there are none. */
    private static String joinWithCommas(List<String> words) {
        if (words.isEmpty()) {
            return NOTHING;
        }
        String text = "";
        for (int i = 0; i < words.size(); i++) {
            if (i > 0) {
                text = text + ", ";
            }
            text = text + words.get(i);
        }
        return text;
    }

    private static String textOrBlank(String text) {
        if (text == null) {
            return "";
        }
        return text;
    }
}
