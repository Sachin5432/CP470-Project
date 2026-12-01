package com.example.laurierpathway.data.model;

import java.util.LinkedHashMap;
import java.util.Map;

/** The numbers shown in the "Quiz insights" section of the admin dashboard. */
public class QuizInsights {

    /** How many quizzes have been saved (including Demo fill ones). */
    public int totalAttempts;

    /** How many of those used Demo fill. */
    public int presetAttempts;

    /** When the newest quiz was taken, in milliseconds. 0 if there are none. */
    public long lastTakenAt;

    /** The average score (0 to 100) for each tag across all quizzes. */
    public Map<String, Integer> averageTagScores = new LinkedHashMap<>();

    /** The tag that most often came out on top, and how many times. */
    public String mostCommonStrongestTag;
    public int mostCommonStrongestTagCount;

    /** The program that was most often the number one match, and how many times. */
    public String mostCommonTopProgramId;
    public String mostCommonTopProgramTitle;
    public int mostCommonTopProgramCount;

    public boolean isEmpty() {
        return totalAttempts == 0;
    }
}
