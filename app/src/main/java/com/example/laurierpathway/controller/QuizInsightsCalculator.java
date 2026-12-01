package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.QuizAttempt;
import com.example.laurierpathway.data.model.QuizInsights;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Works out the numbers for the "Quiz insights" section of the admin dashboard
 * from all the saved quiz attempts:
 *   how many quizzes were taken,
 *   the average score for each interest,
 *   the interest that most often came out on top,
 *   the program that was most often the number one match.
 */
public final class QuizInsightsCalculator {

    private QuizInsightsCalculator() {
        // Only static methods, so no objects are needed.
    }

    public static QuizInsights calculate(List<QuizAttempt> attempts) {
        QuizInsights insights = new QuizInsights();
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            insights.averageTagScores.put(tag, 0);
        }
        if (attempts == null) {
            return insights;
        }

        // Running totals while we look at each attempt.
        Map<String, Integer> scoreTotals = new HashMap<>();      // tag -> sum of scores
        Map<String, Integer> scoreCounts = new HashMap<>();      // tag -> number of scores
        Map<String, Integer> topTagCounts = new HashMap<>();     // tag -> times it was the top tag
        Map<String, Integer> topProgramCounts = new HashMap<>(); // program -> times it was #1

        for (QuizAttempt attempt : attempts) {
            if (attempt == null) {
                continue;
            }

            insights.totalAttempts++;
            if (attempt.isPreset()) {
                insights.presetAttempts++;
            }
            if (attempt.takenAt > insights.lastTakenAt) {
                insights.lastTakenAt = attempt.takenAt;
            }

            // Add this attempt's tag scores to the totals and find its top tag.
            Map<String, Integer> scores = attempt.tagScoreMap();
            String topTag = null;
            int topScore = -1;
            for (String tag : QuizQuestionBank.TAG_ORDER) {
                Integer score = scores.get(tag);
                if (score == null) {
                    continue;
                }
                addTo(scoreTotals, tag, score);
                addTo(scoreCounts, tag, 1);
                if (score > topScore) {   // ">" so an earlier tag wins a tie
                    topScore = score;
                    topTag = tag;
                }
            }
            if (topTag != null) {
                addTo(topTagCounts, topTag, 1);
            }

            // Count this attempt's number one program.
            List<String> topPrograms = attempt.topProgramIdList();
            if (!topPrograms.isEmpty()) {
                addTo(topProgramCounts, topPrograms.get(0), 1);
            }
        }

        // Average score per tag, rounding .5 up.
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            int count = getOrZero(scoreCounts, tag);
            int total = getOrZero(scoreTotals, tag);
            int average = 0;
            if (count > 0) {
                average = (int) Math.round((double) total / count);
            }
            insights.averageTagScores.put(tag, average);
        }

        // The tag that was on top most often. On a tie, the earlier tag in TAG_ORDER wins.
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            int count = getOrZero(topTagCounts, tag);
            if (count > insights.mostCommonStrongestTagCount) {
                insights.mostCommonStrongestTagCount = count;
                insights.mostCommonStrongestTag = tag;
            }
        }

        // The program that was #1 most often. On a tie, the alphabetically first id wins.
        for (String programId : topProgramCounts.keySet()) {
            int count = topProgramCounts.get(programId);

            boolean moreOften = count > insights.mostCommonTopProgramCount;
            boolean sameButEarlier = count == insights.mostCommonTopProgramCount
                    && programId.compareTo(insights.mostCommonTopProgramId) < 0;

            if (moreOften || sameButEarlier) {
                insights.mostCommonTopProgramCount = count;
                insights.mostCommonTopProgramId = programId;
            }
        }
        insights.mostCommonTopProgramTitle = insights.mostCommonTopProgramId;

        return insights;
    }

    /** Adds amount to the number stored under key. */
    private static void addTo(Map<String, Integer> map, String key, int amount) {
        map.put(key, getOrZero(map, key) + amount);
    }

    private static int getOrZero(Map<String, Integer> map, String key) {
        Integer value = map.get(key);
        if (value == null) {
            return 0;
        }
        return value;
    }
}
