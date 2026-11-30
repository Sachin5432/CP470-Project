package com.example.laurierpathway.data.model;

import java.util.ArrayList;
import java.util.List;

/** How far a student is through one program. Made by ProgressCalculator. */
public class ProgramProgress {

    public String programId;
    public String programTitle;

    /** The credits the program needs in total. */
    public double creditsRequired;
    /** The credits earned so far. Never more than creditsRequired. */
    public double creditsEarned;

    /** How many groups are finished. */
    public int groupsComplete;
    /** How many groups the program has. */
    public int groupsTotal;

    /** One entry per requirement group, in display order. This is the checklist. */
    public List<GroupProgress> groups = new ArrayList<>();

    /** Completed courses that did not count toward this program. */
    public List<String> unusedCompleted = new ArrayList<>();

    /** False if the program has no requirements from the calendar yet. */
    public boolean requirementsVerified;

    public ProgramProgress() {}

    public double creditsRemaining() {
        double remaining = creditsRequired - creditsEarned;
        if (remaining < 0) {
            return 0.0;
        }
        return remaining;
    }

    /** Progress from 0 to 100, for the progress bar. */
    public int percent() {
        if (creditsRequired <= 0) {
            return 0;
        }
        return (int) Math.round(100.0 * creditsEarned / creditsRequired);
    }

    public boolean isComplete() {
        return groupsTotal > 0 && groupsComplete == groupsTotal;
    }
}
