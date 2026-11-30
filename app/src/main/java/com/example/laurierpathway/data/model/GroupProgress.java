package com.example.laurierpathway.data.model;

import java.util.ArrayList;
import java.util.List;

/** Result of evaluating one RequirementGroup against a student's completed courses. */
public class GroupProgress {

    public String groupId;
    public String label;
    public String ruleType;

    /** Credits this group demands. */
    public double creditsNeeded;
    /** Credits allocated to this group. Never exceeds creditsNeeded. */
    public double creditsEarned;

    /** Completed courses that were allocated to this group, in allocation order. */
    public List<String> satisfiedBy = new ArrayList<>();

    /**
     * Courses that would still satisfy this group, for the "what's left" hint.
     * For RULE_CREDITS_FROM_SUBJECT this is capped to a handful of suggestions.
     */
    public List<String> remainingOptions = new ArrayList<>();

    /** True when creditsEarned >= creditsNeeded. */
    public boolean isComplete;

    public GroupProgress() {}

    public double creditsRemaining() {
        double r = creditsNeeded - creditsEarned;
        return r > 0 ? r : 0.0;
    }

    /** 0..100, rounded. */
    public int percent() {
        if (creditsNeeded <= 0) return 100;
        return (int) Math.round(100.0 * creditsEarned / creditsNeeded);
    }
}
