package com.example.laurierpathway.ui.quiz;

import android.content.Intent;
import android.graphics.Typeface;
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
import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.controller.QuizRecommender;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.model.CourseMatch;
import com.example.laurierpathway.data.model.MinorPairing;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;
import com.example.laurierpathway.ui.detail.MinorDetailActivity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The quiz results screen. It shows the student's strongest interests and subjects, then:
 *
 * For a future student:
 *   the 3 majors and the 3 minors or options that match their interests best.
 *
 * For a current student:
 *   the 3 minors or options that match their interests best, and
 *   the minors other students in their major take (from the Registrar's Report).
 *
 * Every card shows how many students are in that program.
 * At the bottom are some courses from the best match.
 */
public class QuizResultsActivity extends AppCompatActivity {

    private static final String TAG = QuizResultsActivity.class.getSimpleName();

    /** How many course suggestions to show. */
    private static final int SUGGESTED_COURSE_COUNT = 6;

    /** Shown when there is nothing to show in a section. */
    private static final String NOTHING = "None";

    // Sent here by the quiz screen.
    private int[] answers;
    private String enrolledMajorId;

    private LinearLayout matchList;
    private TextView strengthsText;
    private TextView subjectsText;
    private TextView coursesText;

    private PathwaysRepository repository;

    /** Every program, by id. Filled once the programs load. */
    private final Map<String, Program> programsById = new HashMap<>();

    /** How many students are in each program, by id. */
    private Map<String, Integer> studentCounts = new HashMap<>();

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
        answers = intent.getIntArrayExtra(NavContract.EXTRA_QUIZ_RESPONSES);
        enrolledMajorId = intent.getStringExtra(NavContract.EXTRA_ENROLLED_MAJOR);

        Button retakeButton = findViewById(R.id.btn_results_retake);
        retakeButton.setOnClickListener(v -> {
            startActivity(new Intent(this, QuizActivity.class));
            finish();
        });

        if (answers == null || answers.length != QuizScorer.ITEM_COUNT) {
            Log.w(TAG, "Opened without quiz answers");
            showEmptyScreen();
        } else {
            showStrengths();
            loadPrograms();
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

    // Loading the data (programs, then student counts)

    private void loadPrograms() {
        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> programs) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (programs == null || programs.isEmpty()) {
                    showEmptyScreen();
                    return;
                }
                for (Program program : programs) {
                    programsById.put(program.programId, program);
                }
                loadStudentCounts(programs);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Log.e(TAG, "Failed to load programs", e);
                Toast.makeText(QuizResultsActivity.this, R.string.quiz_error_results,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void loadStudentCounts(final List<Program> programs) {
        repository.getProgramStudentCounts(new DataCallback<Map<String, Integer>>() {
            @Override
            public void onSuccess(Map<String, Integer> counts) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                studentCounts = counts;
                showRecommendations(programs);
            }

            @Override
            public void onError(Exception e) {
                // The results still work without the student counts.
                Log.w(TAG, "Could not load student counts", e);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showRecommendations(programs);
            }
        });
    }

    // The match sections

    private void showRecommendations(List<Program> programs) {
        matchList.removeAllViews();
        Program enrolledMajor = programsById.get(enrolledMajorId);

        QuizRecommender.Recommendation recommendation =
                QuizRecommender.recommend(answers, programs, enrolledMajor, studentCounts);

        if (enrolledMajor == null) {
            // Future student: majors, then minors and options.
            addHeading(getString(R.string.quiz_results_majors_heading));
            for (ProgramMatch match : recommendation.majors) {
                addMatchCard(match, enrolledNote(match.programId));
            }
            addHeading(getString(R.string.quiz_results_minors_heading));
            for (ProgramMatch match : recommendation.minors) {
                addMatchCard(match, enrolledNote(match.programId));
            }
        } else {
            // Current student: minors that fit, then minors popular with their major.
            TextView subtitle = findViewById(R.id.tv_results_subtitle);
            subtitle.setText(getString(R.string.quiz_results_for_major, enrolledMajor.title));

            addHeading(getString(R.string.quiz_results_minors_heading));
            for (ProgramMatch match : recommendation.minors) {
                addMatchCard(match, enrolledNote(match.programId));
            }
            loadPopularMinors(enrolledMajor);
        }

        // Course ideas from the best match overall.
        List<ProgramMatch> all = recommendation.allByScore();
        if (all.isEmpty()) {
            coursesText.setText(NOTHING);
        } else {
            loadSuggestedCourses(all.get(0).programId);
        }
    }

    /** Adds the "Popular with your major" section for a current student. */
    private void loadPopularMinors(final Program major) {
        repository.getMinorPairings(major.programId, new DataCallback<List<MinorPairing>>() {
            @Override
            public void onSuccess(List<MinorPairing> pairings) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                List<MinorPairing> popular = QuizRecommender.popularMinors(
                        pairings, major, programsById, QuizRecommender.MATCH_COUNT);
                if (popular.isEmpty()) {
                    return;
                }
                addHeading(getString(R.string.quiz_results_popular_heading));
                for (MinorPairing pairing : popular) {
                    Program minor = programsById.get(pairing.minorId);
                    int percent = QuizScorer.matchPercent(answers, minor.tags);
                    String note = getString(R.string.quiz_results_popular_note,
                            EnrollmentStats.withCommas(pairing.students));
                    addMatchCard(new ProgramMatch(minor.programId, percent), note);
                }
            }

            @Override
            public void onError(Exception e) {
                Log.w(TAG, "Could not load popular minors", e);
            }
        });
    }

    /** "1,630 students enrolled (Fall 2026)", or null if we have no number. */
    private String enrolledNote(String programId) {
        Integer students = studentCounts.get(programId);
        if (students == null || students <= 0) {
            return null;
        }
        return getString(R.string.quiz_results_enrolled_note,
                EnrollmentStats.withCommas(students), DatabaseSeeder.ENROLLMENT_TERM);
    }

    /** Adds a section heading, for example "MAJORS THAT MATCH YOUR INTERESTS". */
    private void addHeading(String text) {
        TextView heading = new TextView(this);
        heading.setText(text);
        heading.setTextColor(getColor(R.color.on_surface));
        heading.setTextSize(13);
        heading.setTypeface(heading.getTypeface(), Typeface.BOLD);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dpToPixels(12);
        params.bottomMargin = dpToPixels(8);
        heading.setLayoutParams(params);
        matchList.addView(heading);
    }

    /**
     * Adds one program card.
     *
     * @param note an extra line under the card's reason, or null for none
     */
    private void addMatchCard(ProgramMatch match, String note) {
        final Program program = programsById.get(match.programId);
        if (program == null) {
            return;
        }
        int percent = match.matchPercent;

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

        // Which of the student's interests this program covers, plus the extra note.
        List<String> tags = QuizScorer.parseTags(program.tags);
        String reason = getString(R.string.quiz_match_reason, joinWithCommas(tags));
        if (note != null) {
            reason = reason + "\n" + note;
        }
        reasonText.setText(reason);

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
            startActivity(detail);
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dpToPixels(12);
        card.setLayoutParams(params);

        matchList.addView(card);
    }

    /** Saves a program when Save is pressed, or removes it if it was already saved. */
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
    private void loadSuggestedCourses(final String bestProgramId) {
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

    private int dpToPixels(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return (int) (dp * density);
    }
}
