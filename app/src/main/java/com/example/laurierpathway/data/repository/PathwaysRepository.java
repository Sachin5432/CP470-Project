package com.example.laurierpathway.data.repository;

import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramWithDetails;

import java.util.List;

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

    void resetDemoData(DataCallback<Void> callback);
}
