package com.example.laurierpathway.data.model;

import java.util.ArrayList;
import java.util.List;

public class AnalyticsSummary {
    public List<Program> mostViewed = new ArrayList<>();
    public List<Program> mostRecommended = new ArrayList<>();
    public List<Program> mostBookmarked = new ArrayList<>();

    public AnalyticsSummary() {}

    public AnalyticsSummary(List<Program> mostViewed,
                            List<Program> mostRecommended,
                            List<Program> mostBookmarked) {
        this.mostViewed = mostViewed != null ? mostViewed : new ArrayList<>();
        this.mostRecommended = mostRecommended != null ? mostRecommended : new ArrayList<>();
        this.mostBookmarked = mostBookmarked != null ? mostBookmarked : new ArrayList<>();
    }
}
