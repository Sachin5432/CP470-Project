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
        if (mostViewed != null) {
            this.mostViewed = mostViewed;
        }
        if (mostRecommended != null) {
            this.mostRecommended = mostRecommended;
        }
        if (mostBookmarked != null) {
            this.mostBookmarked = mostBookmarked;
        }
    }
}
