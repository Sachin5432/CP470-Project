package com.example.laurierpathway.ui.quiz;

import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.QuizPresets;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizRecommender;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;
import com.example.laurierpathway.data.model.QuizAttempt;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BackNav;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The Program Discovery Quiz screen.
 *
 * First the quiz asks if the student is already enrolled at Laurier, and if so in which
 * major. Then come 35 questions over 5 pages:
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
    private static final String STATE_STUDENT_TYPE = "state_student_type";
    private static final String STATE_MAJOR = "state_major";

    // The answers to "Are you already a Laurier student?"
    private static final int NOT_ANSWERED = -1;
    private static final int FUTURE_STUDENT = 0;
    private static final int CURRENT_STUDENT = 1;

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

    /** NOT_ANSWERED, FUTURE_STUDENT or CURRENT_STUDENT. */
    private int studentType = NOT_ANSWERED;

    /** The major a current student picked, or null. */
    private String enrolledMajorId = null;

    /** Every honours major, A to Z, for the "Which program are you in?" list. */
    private List<Program> majors = new ArrayList<>();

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
            studentType = savedInstanceState.getInt(STATE_STUDENT_TYPE, NOT_ANSWERED);
            enrolledMajorId = savedInstanceState.getString(STATE_MAJOR);
        }

        backButton.setOnClickListener(v -> goBack());
        nextButton.setOnClickListener(v -> goNext());
        demoFillButton.setOnClickListener(v -> showPresetPicker());

        showPage();
        loadMajors();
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
        outState.putInt(STATE_STUDENT_TYPE, studentType);
        outState.putString(STATE_MAJOR, enrolledMajorId);
    }

    // Are you already a Laurier student?

    /** Loads the honours majors for the "Which program are you in?" list. */
    private void loadMajors() {
        PathwaysApp.getRepository(this).getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> programs) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                majors = QuizRecommender.majorsOnly(programs);
                Collections.sort(majors, new Comparator<Program>() {
                    @Override
                    public int compare(Program a, Program b) {
                        return a.title.compareToIgnoreCase(b.title);
                    }
                });
                if (pageIndex == 0) {
                    showPage();   // fill in the list on the first page
                }
            }

            @Override
            public void onError(Exception e) {
                Log.e(TAG, "Could not load the list of majors", e);
            }
        });
    }

    /** Adds the "Are you already a Laurier student?" card to the top of the first page. */
    private void addEnrollmentCard() {
        View card = LayoutInflater.from(this).inflate(R.layout.item_quiz_enrollment, questionList, false);
        final RadioGroup choice = card.findViewById(R.id.rg_enrollment);
        final TextView pickLabel = card.findViewById(R.id.tv_enrollment_pick_label);
        final Spinner majorList = card.findViewById(R.id.sp_enrollment_major);

        // The list of majors. The first line asks the student to choose.
        List<String> names = new ArrayList<>();
        names.add(getString(R.string.quiz_enrolled_choose));
        for (Program major : majors) {
            names.add(major.title);
        }
        ArrayAdapter<String> adapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, names);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        majorList.setAdapter(adapter);

        // Show what the student already picked, if anything.
        if (studentType == FUTURE_STUDENT) {
            choice.check(R.id.rb_future_student);
        } else if (studentType == CURRENT_STUDENT) {
            choice.check(R.id.rb_current_student);
        }
        showMajorList(pickLabel, majorList, studentType == CURRENT_STUDENT);
        majorList.setSelection(positionOfMajor(enrolledMajorId), false);

        choice.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rb_current_student) {
                studentType = CURRENT_STUDENT;
            } else {
                studentType = FUTURE_STUDENT;
                enrolledMajorId = null;
                majorList.setSelection(0);
            }
            showMajorList(pickLabel, majorList, studentType == CURRENT_STUDENT);
            updateButtonsAndProgress();
        });

        majorList.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position == 0) {
                    enrolledMajorId = null;            // "Choose your program"
                } else {
                    enrolledMajorId = majors.get(position - 1).programId;
                }
                updateButtonsAndProgress();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dpToPixels(10);
        card.setLayoutParams(params);
        questionList.addView(card);
    }

    private void showMajorList(TextView label, Spinner list, boolean show) {
        if (show) {
            label.setVisibility(View.VISIBLE);
            list.setVisibility(View.VISIBLE);
        } else {
            label.setVisibility(View.GONE);
            list.setVisibility(View.GONE);
        }
    }

    /** The position of a major in the list (0 is "Choose your program"). */
    private int positionOfMajor(String programId) {
        if (programId == null) {
            return 0;
        }
        for (int i = 0; i < majors.size(); i++) {
            if (majors.get(i).programId.equals(programId)) {
                return i + 1;
            }
        }
        return 0;
    }

    /** True once the student has said whether they are enrolled (and in which major). */
    private boolean isEnrollmentAnswered() {
        if (studentType == FUTURE_STUDENT) {
            return true;
        }
        return studentType == CURRENT_STUDENT && enrolledMajorId != null;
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
        if (studentType == NOT_ANSWERED) {
            studentType = FUTURE_STUDENT;   // a demo with no answer counts as a future student
        }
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

        if (pageIndex == 0) {
            addEnrollmentCard();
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
        if (pageIndex == 0 && !isEnrollmentAnswered()) {
            return false;
        }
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
                loadStudentCountsThenShowResults(programs);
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

    /** Loads how many students are in each program (used to break ties), then scores the quiz. */
    private void loadStudentCountsThenShowResults(final List<Program> programs) {
        PathwaysApp.getRepository(this).getProgramStudentCounts(new DataCallback<Map<String, Integer>>() {
            @Override
            public void onSuccess(Map<String, Integer> counts) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showResults(programs, counts);
            }

            @Override
            public void onError(Exception e) {
                Log.w(TAG, "Could not load student counts", e);
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showResults(programs, null);
            }
        });
    }

    /** Scores the quiz, saves it, and opens the results screen. */
    private void showResults(List<Program> programs, Map<String, Integer> studentCounts) {
        if (programs == null || programs.isEmpty()) {
            submitting = false;
            updateButtonsAndProgress();
            Log.w(TAG, "No programs found, so the quiz cannot be scored");
            Toast.makeText(this, R.string.quiz_error_no_programs, Toast.LENGTH_LONG).show();
            return;
        }

        // A future student gets majors and minors. A current student gets minors only.
        Program enrolledMajor = null;
        for (Program program : programs) {
            if (program.programId.equals(enrolledMajorId)) {
                enrolledMajor = program;
            }
        }
        QuizRecommender.Recommendation recommendation =
                QuizRecommender.recommend(answers, programs, enrolledMajor, studentCounts);
        List<ProgramMatch> shown = recommendation.allByScore();

        // Admin analytics: count the recommendations and save the whole attempt.
        ArrayList<String> shownIds = new ArrayList<>();
        for (ProgramMatch match : shown) {
            shownIds.add(match.programId);
        }
        PathwaysRepository repository = PathwaysApp.getRepository(this);
        repository.incrementRecommendCounts(shownIds);
        saveAttempt(repository, shown);

        // The results screen works out the same lists again from the answers.
        Intent intent = new Intent(this, QuizResultsActivity.class);
        intent.putExtra(NavContract.EXTRA_QUIZ_RESPONSES, answers);
        intent.putExtra(NavContract.EXTRA_ENROLLED_MAJOR, enrolledMajorId);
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
