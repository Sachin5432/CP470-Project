package com.example.laurierpathway.ui.quiz;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.example.laurierpathway.PathwaysApp;
import com.example.laurierpathway.R;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.PathwaysRepository;
import com.example.laurierpathway.ui.common.BottomNavHelper;
import com.example.laurierpathway.ui.common.NavContract;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The Program Discovery Quiz (Issue #4).
 *
 * <p>56 work-activity items, 8 per interest tag, presented as 8 pages of 7 - one item per
 * tag on each page, so the student never meets a run of same-category items. Each item is
 * answered on a five-point strongly-dislike to strongly-like scale stored as 0..4.
 *
 * <p>Rotation safety: the page index and the whole 56-entry response array are written to
 * {@code onSaveInstanceState}, so turning the phone mid-quiz loses nothing.
 */
public class QuizActivity extends AppCompatActivity {

    private static final String TAG = QuizActivity.class.getSimpleName();

    private static final String STATE_RESPONSES = "state_responses";
    private static final String STATE_PAGE      = "state_page";

    private static final int TOP_MATCH_COUNT = 3;

    private final int[] responses = new int[QuizQuestionBank.TOTAL_ITEMS];
    private int pageIndex = 0;
    private boolean submitting = false;

    private LinearLayout itemContainer;
    private TextView statusView;
    private ProgressBar progressBar;
    private Button backButton;
    private Button nextButton;

    private List<List<QuizQuestionBank.Item>> pages;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        pages         = QuizQuestionBank.pages();
        itemContainer = findViewById(R.id.ll_quiz_item_container);
        statusView    = findViewById(R.id.tv_quiz_status);
        progressBar   = findViewById(R.id.pb_quiz_progress);
        backButton    = findViewById(R.id.btn_quiz_back);
        nextButton    = findViewById(R.id.btn_quiz_next);

        // Every inflated row reuses the same view ids (rg_item_response, rb_response_0..4), so
        // the framework's automatic view-state restore would apply one row's radio state to all
        // rows after rotation and wipe the checks renderPage() just set. responses[] is the
        // single source of truth, so keep the rows out of framework state saving entirely.
        itemContainer.setSaveFromParentEnabled(false);

        if (savedInstanceState != null) {
            int[] saved = savedInstanceState.getIntArray(STATE_RESPONSES);
            if (saved != null && saved.length == responses.length) {
                System.arraycopy(saved, 0, responses, 0, saved.length);
            } else {
                Arrays.fill(responses, QuizQuestionBank.UNANSWERED);
            }
            pageIndex = savedInstanceState.getInt(STATE_PAGE, 0);
        } else {
            Arrays.fill(responses, QuizQuestionBank.UNANSWERED);
        }

        backButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goBack(); }
        });
        nextButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { goNext(); }
        });

        renderPage();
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
        outState.putIntArray(STATE_RESPONSES, responses);
        outState.putInt(STATE_PAGE, pageIndex);
    }

    // ------------------------------------------------------------ rendering

    private void renderPage() {
        itemContainer.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(this);
        List<QuizQuestionBank.Item> page = pages.get(pageIndex);

        for (final QuizQuestionBank.Item item : page) {
            View row = inflater.inflate(R.layout.item_quiz_question, itemContainer, false);

            TextView prompt = row.findViewById(R.id.tv_item_text);
            prompt.setText(item.text);

            final RadioGroup group = row.findViewById(R.id.rg_item_response);
            final int[] buttonIds = {
                    R.id.rb_response_0, R.id.rb_response_1, R.id.rb_response_2,
                    R.id.rb_response_3, R.id.rb_response_4
            };

            // Label each option for screen readers; the visible anchors sit under the row.
            for (int code = 0; code < buttonIds.length; code++) {
                RadioButton button = row.findViewById(buttonIds[code]);
                button.setContentDescription(QuizQuestionBank.RESPONSE_LABELS[code]);
            }

            // Restore any previous answer before attaching the listener.
            group.setOnCheckedChangeListener(null);
            int existing = responses[item.id];
            if (existing >= QuizQuestionBank.MIN_RESPONSE && existing <= QuizQuestionBank.MAX_RESPONSE) {
                group.check(buttonIds[existing]);
            } else {
                group.clearCheck();
            }

            group.setOnCheckedChangeListener(new RadioGroup.OnCheckedChangeListener() {
                @Override
                public void onCheckedChanged(RadioGroup rg, int checkedId) {
                    for (int code = 0; code < buttonIds.length; code++) {
                        if (buttonIds[code] == checkedId) {
                            responses[item.id] = code;
                            break;
                        }
                    }
                    updateChrome();
                }
            });

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            params.bottomMargin = (int) (10 * getResources().getDisplayMetrics().density);
            row.setLayoutParams(params);

            itemContainer.addView(row);
        }

        ((android.widget.ScrollView) findViewById(R.id.sv_quiz_items)).scrollTo(0, 0);
        updateChrome();
    }

    /** Refreshes the status line, progress bar and button states. */
    private void updateChrome() {
        int answered = 0;
        for (int r : responses) {
            if (r != QuizQuestionBank.UNANSWERED) answered++;
        }

        statusView.setText(getString(R.string.quiz_status_format,
                pageIndex + 1, QuizQuestionBank.PAGE_COUNT, answered, QuizQuestionBank.TOTAL_ITEMS));
        progressBar.setProgress(answered);

        backButton.setEnabled(pageIndex > 0);
        backButton.setAlpha(pageIndex > 0 ? 1f : 0.4f);

        boolean pageComplete = isPageComplete();
        nextButton.setEnabled(pageComplete && !submitting);
        nextButton.setAlpha(pageComplete && !submitting ? 1f : 0.4f);
        nextButton.setText(isLastPage() ? R.string.quiz_finish : R.string.quiz_next);
    }

    private boolean isLastPage() {
        return pageIndex >= QuizQuestionBank.PAGE_COUNT - 1;
    }

    private boolean isPageComplete() {
        for (QuizQuestionBank.Item item : pages.get(pageIndex)) {
            if (responses[item.id] == QuizQuestionBank.UNANSWERED) return false;
        }
        return true;
    }

    // ------------------------------------------------------------ navigation

    private void goBack() {
        if (pageIndex == 0) return;
        pageIndex--;
        renderPage();
    }

    private void goNext() {
        if (!isPageComplete()) {
            Toast.makeText(this, R.string.quiz_answer_all, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!isLastPage()) {
            pageIndex++;
            renderPage();
            return;
        }
        submitQuiz();
    }

    // ------------------------------------------------------------ submission

    private void submitQuiz() {
        if (submitting) return;

        // Guard: every item must carry a real 0..4 response before scoring.
        for (int r : responses) {
            if (r == QuizQuestionBank.UNANSWERED) {
                Toast.makeText(this, R.string.quiz_answer_all, Toast.LENGTH_SHORT).show();
                return;
            }
        }

        submitting = true;
        updateChrome();

        final int[] finalResponses = responses.clone();
        final PathwaysRepository repository = PathwaysApp.getRepository(this);

        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> programs) {
                if (isFinishing() || isDestroyed()) return;

                if (programs == null || programs.isEmpty()) {
                    submitting = false;
                    updateChrome();
                    Toast.makeText(QuizActivity.this, R.string.quiz_error_no_programs,
                            Toast.LENGTH_LONG).show();
                    Log.w(TAG, "getAllPrograms returned nothing; cannot score the quiz");
                    return;
                }

                List<ProgramMatch> top =
                        QuizScorer.topPrograms(finalResponses, programs, TOP_MATCH_COUNT);

                ArrayList<String> matchIds = new ArrayList<>(top.size());
                int[] matchScores = new int[top.size()];
                for (int i = 0; i < top.size(); i++) {
                    matchIds.add(top.get(i).programId);
                    matchScores[i] = top.get(i).matchPercent;
                }

                // Analytics: one recommendation bump per completed quiz.
                repository.incrementRecommendCounts(matchIds);

                Intent intent = new Intent(QuizActivity.this, QuizResultsActivity.class);
                intent.putStringArrayListExtra(NavContract.EXTRA_MATCH_IDS, matchIds);
                intent.putExtra(NavContract.EXTRA_MATCH_SCORES, matchScores);
                intent.putExtra(NavContract.EXTRA_QUIZ_RESPONSES, finalResponses);
                startActivity(intent);

                submitting = false;
                updateChrome();
            }

            @Override
            public void onError(Exception e) {
                if (isFinishing() || isDestroyed()) return;
                submitting = false;
                updateChrome();
                Log.e(TAG, "Failed to load programs for scoring", e);
                Toast.makeText(QuizActivity.this, R.string.quiz_error_scoring,
                        Toast.LENGTH_LONG).show();
            }
        });
    }
}
