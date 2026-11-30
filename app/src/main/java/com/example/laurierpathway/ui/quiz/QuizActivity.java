package com.example.laurierpathway.ui.quiz;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.QuizPresets;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;
import com.example.laurierpathway.data.model.QuizAttempt;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The Program Discovery Quiz screen.
 *
 * 35 questions over 5 pages:
 *   pages 1 and 2: how strong the student was in each school subject
 *   pages 3 to 5:  how much they would like each activity
 *
 * The answers are kept in the "answers" array (one number per question).
 * When the student finishes, the answers are scored, saved for the admin dashboard,
 * and the results screen is opened.
 *
 * The "Demo fill" button fills in every answer from a preset, for demos and testing.
 *
 * If the phone is rotated, the answers and the page number are saved in
 * onSaveInstanceState so nothing is lost.
 */
public class QuizActivity extends AppCompatActivity {

    private static final String TAG = QuizActivity.class.getSimpleName();

    // Keys for saving the state when the phone is rotated.
    private static final String STATE_ANSWERS = "state_answers";
    private static final String STATE_PAGE = "state_page";
    private static final String STATE_PRESET = "state_preset";

    /** How many program matches to show on the results screen. */
    private static final int TOP_MATCH_COUNT = 3;

    /** The ids of the five radio buttons in each question row, for answers 0 to 4. */
    private static final int[] ANSWER_BUTTON_IDS = {
            R.id.rb_response_0, R.id.rb_response_1, R.id.rb_response_2,
            R.id.rb_response_3, R.id.rb_response_4
    };

    /** One answer per question, indexed by question id. */
    private int[] answers = new int[QuizQuestionBank.TOTAL_ITEMS];

    /** Which page is showing (0 is the first page). */
    private int pageIndex = 0;

    /** True while the quiz is being scored, so the button cannot be pressed twice. */
    private boolean submitting = false;

    /** The Demo fill preset that was used, or null if the student answered by hand. */
    private String presetKey = null;

    private List<List<QuizQuestionBank.Item>> pages;

    private LinearLayout questionList;
    private TextView statusText;
    private ProgressBar progressBar;
    private Button backButton;
    private Button nextButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);
        BackNav.install(this);

        pages = QuizQuestionBank.pages();

        questionList = findViewById(R.id.ll_quiz_item_container);
        statusText = findViewById(R.id.tv_quiz_status);
        progressBar = findViewById(R.id.pb_quiz_progress);
        backButton = findViewById(R.id.btn_quiz_back);
        nextButton = findViewById(R.id.btn_quiz_next);
        Button demoFillButton = findViewById(R.id.btn_quiz_demo_fill);

        progressBar.setMax(QuizQuestionBank.TOTAL_ITEMS);

        // Every question row uses the same view ids. If Android restored them by itself
        // after a rotation, it would copy one row's answer onto all rows. The answers
        // array already remembers everything, so turn Android's restore off for the rows.
        questionList.setSaveFromParentEnabled(false);

        // Start with no answers, or bring back the saved ones after a rotation.
        for (int i = 0; i < answers.length; i++) {
            answers[i] = QuizQuestionBank.UNANSWERED;
        }
        if (savedInstanceState != null) {
            int[] savedAnswers = savedInstanceState.getIntArray(STATE_ANSWERS);
            if (savedAnswers != null && savedAnswers.length == answers.length) {
                answers = savedAnswers;
            }
            pageIndex = savedInstanceState.getInt(STATE_PAGE, 0);
            presetKey = savedInstanceState.getString(STATE_PRESET);
        }

        backButton.setOnClickListener(v -> goBack());
        nextButton.setOnClickListener(v -> goNext());
        demoFillButton.setOnClickListener(v -> showPresetPicker());

        showPage();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_QUIZ);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BottomNavHelper.setup(this, BottomNavHelper.TAB_QUIZ);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putIntArray(STATE_ANSWERS, answers);
        outState.putInt(STATE_PAGE, pageIndex);
        outState.putString(STATE_PRESET, presetKey);
    }

    // Demo fill

    /** Shows the list of presets to choose from. */
    private void showPresetPicker() {
        if (submitting) {
            return;
        }
        AlertDialog.Builder dialog = new AlertDialog.Builder(this);
        dialog.setTitle(R.string.quiz_demo_title);
        dialog.setItems(QuizPresets.labels(), (d, which) -> {
            QuizPresets.Preset chosen = QuizPresets.all().get(which);
            applyPreset(chosen);
        });
        dialog.setNegativeButton(android.R.string.cancel, null);
        dialog.show();
    }

    /** Fills every answer from the preset and goes to the last page. */
    private void applyPreset(QuizPresets.Preset preset) {
        answers = QuizPresets.responsesFor(preset, null);
        presetKey = preset.key;
        pageIndex = QuizQuestionBank.PAGE_COUNT - 1;
        showPage();

        Log.i(TAG, "Quiz filled from demo preset " + preset.key);
        String message = getString(R.string.quiz_demo_filled, preset.label);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    // Showing a page

    /** Shows the questions for the current page. */
    private void showPage() {
        questionList.removeAllViews();
        List<QuizQuestionBank.Item> questions = pages.get(pageIndex);

        // Every question on a page is the same kind, so one heading fits the whole page.
        TextView heading = findViewById(R.id.tv_quiz_stem);
        if (questions.get(0).isSubject()) {
            heading.setText(R.string.quiz_stem_subjects);
        } else {
            heading.setText(R.string.quiz_stem);
        }

        for (QuizQuestionBank.Item question : questions) {
            addQuestionRow(question);
        }

        ScrollView scrollView = findViewById(R.id.sv_quiz_items);
        scrollView.scrollTo(0, 0);
        updateButtonsAndProgress();
    }

    /** Adds one question (text, five radio buttons and maybe a checkbox) to the page. */
    private void addQuestionRow(final QuizQuestionBank.Item question) {
        View row = LayoutInflater.from(this).inflate(R.layout.item_quiz_question, questionList, false);

        // The question text. Subject names are shown in bold.
        TextView questionText = row.findViewById(R.id.tv_item_text);
        questionText.setText(question.text);
        if (question.isSubject()) {
            questionText.setTypeface(questionText.getTypeface(), Typeface.BOLD);
        }

        // The words under the first and last radio button.
        TextView lowLabel = row.findViewById(R.id.tv_scale_low);
        TextView highLabel = row.findViewById(R.id.tv_scale_high);
        if (question.isSubject()) {
            lowLabel.setText(R.string.quiz_strength_low);
            highLabel.setText(R.string.quiz_strength_high);
        } else {
            lowLabel.setText(R.string.quiz_scale_low);
            highLabel.setText(R.string.quiz_scale_high);
        }

        // Give each radio button a description for screen readers.
        String[] labels = question.labels();
        for (int answer = 0; answer < ANSWER_BUTTON_IDS.length; answer++) {
            RadioButton button = row.findViewById(ANSWER_BUTTON_IDS[answer]);
            button.setContentDescription(labels[answer]);
        }

        final RadioGroup radioGroup = row.findViewById(R.id.rg_item_response);
        final CheckBox notTakenBox = row.findViewById(R.id.cb_item_not_taken);

        // Only subject questions have the "I didn't take this subject" checkbox.
        if (question.isSubject()) {
            notTakenBox.setVisibility(View.VISIBLE);
        } else {
            notTakenBox.setVisibility(View.GONE);
        }

        // Show the answer the student already gave, if any.
        int currentAnswer = answers[question.id];
        if (currentAnswer >= 0 && currentAnswer <= 4) {
            radioGroup.check(ANSWER_BUTTON_IDS[currentAnswer]);
        }
        if (currentAnswer == QuizQuestionBank.NOT_TAKEN) {
            notTakenBox.setChecked(true);
        }

        // When a radio button is picked, save that answer.
        radioGroup.setOnCheckedChangeListener((group, checkedId) -> {
            int answer = answerForButton(checkedId);
            if (answer == -1) {
                return;   // the group was cleared, nothing to save
            }
            answers[question.id] = answer;
            notTakenBox.setChecked(false);   // a rating and "didn't take it" cannot both be on
            updateButtonsAndProgress();
        });

        // When "I didn't take this subject" is ticked or unticked.
        notTakenBox.setOnCheckedChangeListener((box, isChecked) -> {
            if (isChecked) {
                answers[question.id] = QuizQuestionBank.NOT_TAKEN;
                radioGroup.clearCheck();
            } else if (answers[question.id] == QuizQuestionBank.NOT_TAKEN) {
                answers[question.id] = QuizQuestionBank.UNANSWERED;
            }
            updateButtonsAndProgress();
        });

        // A little space under each question.
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dpToPixels(10);
        row.setLayoutParams(params);

        questionList.addView(row);
    }

    /** Turns a radio button id into its answer (0 to 4), or -1 if it is not one of them. */
    private int answerForButton(int buttonId) {
        for (int answer = 0; answer < ANSWER_BUTTON_IDS.length; answer++) {
            if (ANSWER_BUTTON_IDS[answer] == buttonId) {
                return answer;
            }
        }
        return -1;
    }

    private int dpToPixels(int dp) {
        float density = getResources().getDisplayMetrics().density;
        return (int) (dp * density);
    }

    /** Updates the "Page 1 of 5" text, the progress bar and the Back and Next buttons. */
    private void updateButtonsAndProgress() {
        int answeredCount = 0;
        for (int answer : answers) {
            if (answer != QuizQuestionBank.UNANSWERED) {
                answeredCount++;
            }
        }

        String status = getString(R.string.quiz_status_format,
                pageIndex + 1, QuizQuestionBank.PAGE_COUNT,
                answeredCount, QuizQuestionBank.TOTAL_ITEMS);
        statusText.setText(status);
        progressBar.setProgress(answeredCount);

        // Back is greyed out on the first page.
        boolean canGoBack = pageIndex > 0;
        backButton.setEnabled(canGoBack);
        if (canGoBack) {
            backButton.setAlpha(1f);
        } else {
            backButton.setAlpha(0.4f);
        }

        // Next is greyed out until every question on the page is answered.
        boolean canGoNext = isPageComplete() && !submitting;
        nextButton.setEnabled(canGoNext);
        if (canGoNext) {
            nextButton.setAlpha(1f);
        } else {
            nextButton.setAlpha(0.4f);
        }

        if (isLastPage()) {
            nextButton.setText(R.string.quiz_finish);
        } else {
            nextButton.setText(R.string.quiz_next);
        }
    }

    private boolean isLastPage() {
        return pageIndex == QuizQuestionBank.PAGE_COUNT - 1;
    }

    /** True if every question on the current page has an answer. */
    private boolean isPageComplete() {
        for (QuizQuestionBank.Item question : pages.get(pageIndex)) {
            if (answers[question.id] == QuizQuestionBank.UNANSWERED) {
                return false;
            }
        }
        return true;
    }

    // Moving between pages

    private void goBack() {
        if (pageIndex == 0) {
            return;
        }
        pageIndex--;
        showPage();
    }

    private void goNext() {
        if (!isPageComplete()) {
            Toast.makeText(this, R.string.quiz_answer_all, Toast.LENGTH_SHORT).show();
            return;
        }
        if (isLastPage()) {
            submitQuiz();
        } else {
            pageIndex++;
            showPage();
        }
    }

    // Finishing the quiz

    /** Loads the programs, then scores the quiz against them. */
    private void submitQuiz() {
        if (submitting) {
            return;
        }

        // Make sure every question has an answer before scoring.
        for (int answer : answers) {
            if (answer == QuizQuestionBank.UNANSWERED) {
                Toast.makeText(this, R.string.quiz_answer_all, Toast.LENGTH_SHORT).show();
                return;
            }
        }

        submitting = true;
        updateButtonsAndProgress();

        PathwaysRepository repository = PathwaysApp.getRepository(this);
        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> programs) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showResults(programs);
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                submitting = false;
                updateButtonsAndProgress();
                Log.e(TAG, "Failed to load programs for scoring", e);
                Toast.makeText(QuizActivity.this, R.string.quiz_error_scoring,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    /** Scores the quiz, saves it, and opens the results screen. */
    private void showResults(List<Program> programs) {
        if (programs == null || programs.isEmpty()) {
            submitting = false;
            updateButtonsAndProgress();
            Log.w(TAG, "No programs found, so the quiz cannot be scored");
            Toast.makeText(this, R.string.quiz_error_no_programs, Toast.LENGTH_LONG).show();
            return;
        }

        // The quiz recommends minors, options and concentrations, not honours majors.
        List<Program> candidates = new ArrayList<>();
        for (Program program : programs) {
            if (!RequirementGroup.TYPE_MAJOR.equals(program.type)) {
                candidates.add(program);
            }
        }

        List<ProgramMatch> topMatches =
                QuizScorer.topPrograms(answers, candidates, TOP_MATCH_COUNT);

        ArrayList<String> matchIds = new ArrayList<>();
        int[] matchScores = new int[topMatches.size()];
        for (int i = 0; i < topMatches.size(); i++) {
            matchIds.add(topMatches.get(i).programId);
            matchScores[i] = topMatches.get(i).matchPercent;
        }

        // Admin analytics: count the recommendations and save the whole attempt.
        PathwaysRepository repository = PathwaysApp.getRepository(this);
        repository.incrementRecommendCounts(matchIds);
        saveAttempt(repository, topMatches);

        Intent intent = new Intent(this, QuizResultsActivity.class);
        intent.putStringArrayListExtra(NavContract.EXTRA_MATCH_IDS, matchIds);
        intent.putExtra(NavContract.EXTRA_MATCH_SCORES, matchScores);
        intent.putExtra(NavContract.EXTRA_QUIZ_RESPONSES, answers);
        startActivity(intent);

        submitting = false;
        updateButtonsAndProgress();
    }

    /** Saves the finished quiz in the database for the admin dashboard. */
    private void saveAttempt(PathwaysRepository repository, List<ProgramMatch> topMatches) {
        Map<String, Integer> tagScores = QuizScorer.toInterest(answers);
        long now = System.currentTimeMillis();
        final QuizAttempt attempt = new QuizAttempt(now, answers, tagScores, topMatches, presetKey);

        repository.saveQuizAttempt(attempt, new DataCallback<Long>() {
            @Override
            public void onSuccess(Long id) {
                Log.i(TAG, "Saved quiz attempt " + id + " (" + attempt.source + ")");
            }

            @Override
            public void onError(Exception e) {
                // The student still sees their results even if saving fails.
                Log.e(TAG, "Could not save quiz attempt", e);
            }
        });
    }
}
