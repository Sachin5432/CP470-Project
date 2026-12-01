package com.example.laurierpathway.data.repository;

import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.EnrollmentOverview;
import com.example.laurierpathway.data.model.MinorPairing;
import com.example.laurierpathway.data.model.PlannerData;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.model.QuizAttempt;
import com.example.laurierpathway.data.model.QuizInsights;

import java.util.List;
import java.util.Map;

public interface PathwaysRepository {
    void getAllPrograms(DataCallback<List<Program>> callback);
    void getProgramsByType(String type, DataCallback<List<Program>> callback);
    void getProgramWithDetails(String programId, DataCallback<ProgramWithDetails> callback);

    void toggleCourseCompletion(String courseCode, boolean isCompleted, DataCallback<Void> callback);
    void toggleBookmark(String programId, DataCallback<Boolean> callback);
    void getBookmarkedPrograms(DataCallback<List<Program>> callback);

    void incrementViewCount(String programId);
    void incrementRecommendCounts(List<String> programIds);
    void getAnalyticsSummary(DataCallback<AnalyticsSummary> callback);

    /** Saves one completed quiz so it survives restarts; returns the new attempt id. */
    void saveQuizAttempt(QuizAttempt attempt, DataCallback<Long> callback);

    /** Admin dashboard: totals and averages over every saved quiz attempt. */
    void getQuizInsights(DataCallback<QuizInsights> callback);

    /** Degree Path Planner: the computed checklist for one program. */
    void getProgramProgress(String programId, DataCallback<ProgramProgress> callback);

    /**
     * Degree Path Planner: the raw inputs for one program (rules, catalogue, completed
     * courses), so the checklist screen can recompute locally after each tick.
     */
    void getPlannerData(String programId, DataCallback<PlannerData> callback);

    /** Degree Path Planner: progress in every program, for the program picker. */
    void getAllProgramProgress(DataCallback<List<ProgramProgress>> callback);

    // Enrollment numbers (from Laurier's Registrar's Report)

    /** The numbers for the home screen: totals, faculties, popular majors and minors. */
    void getEnrollmentOverview(DataCallback<EnrollmentOverview> callback);

    /** How many students are in each program, by program id. */
    void getProgramStudentCounts(DataCallback<Map<String, Integer>> callback);

    /** The minors students in one major take, most popular first. */
    void getMinorPairings(String majorId, DataCallback<List<MinorPairing>> callback);

    /** Reloads the catalogue and demo state, and clears saved quiz attempts. */
    void resetDemoData(DataCallback<Void> callback);
}
