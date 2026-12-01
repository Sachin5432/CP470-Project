package com.example.laurierpathway.data.model;

import java.util.ArrayList;
import java.util.List;

/** How far a student is through one requirement group. */
public class GroupProgress {

    public String groupId;
    public String label;
    public String ruleType;

    /** The credits this group needs. */
    public double creditsNeeded;
    /** The credits counted toward this group. Never more than creditsNeeded. */
    public double creditsEarned;

    /** The completed courses that counted toward this group. */
    public List<String> satisfiedBy = new ArrayList<>();

    /** A few courses that could still fill this group. */
    public List<String> remainingOptions = new ArrayList<>();

    /** True when the group has all the credits it needs. */
    public boolean isComplete;

    public GroupProgress() {}

    public double creditsRemaining() {
        double remaining = creditsNeeded - creditsEarned;
        if (remaining < 0) {
            return 0.0;
        }
        return remaining;
    }

    /** Progress from 0 to 100. */
    public int percent() {
        if (creditsNeeded <= 0) {
            return 100;
        }
        return (int) Math.round(100.0 * creditsEarned / creditsNeeded);
    }
}
