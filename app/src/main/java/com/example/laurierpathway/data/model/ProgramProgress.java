package com.example.laurierpathway.data.model;

import java.util.ArrayList;
import java.util.List;

/** Result of evaluating every RequirementGroup of one program. */
public class ProgramProgress {

    public String programId;
    public String programTitle;

    /** The program's official total, from Program.totalCreditsRequired. */
    public double creditsRequired;
    /** Sum of every group's creditsEarned. Never exceeds creditsRequired. */
    public double creditsEarned;

    /** Number of groups fully satisfied. */
    public int groupsComplete;
    /** Total number of groups. */
    public int groupsTotal;

    /** Per-requirement rows, in sortOrder - this is the checklist the UI renders. */
    public List<GroupProgress> groups = new ArrayList<>();

    /**
     * Completed courses that counted toward nothing in this program.
     * Shown as "not counted toward this program" so the number always adds up
     * from the student's point of view.
     */
    public List<String> unusedCompleted = new ArrayList<>();

    /**
     * False when this program's requirements are placeholders rather than
     * scraped from the calendar. The UI shows a caution strip when false.
     */
    public boolean requirementsVerified;

    public ProgramProgress() {}

    public double creditsRemaining() {
        double r = creditsRequired - creditsEarned;
        return r > 0 ? r : 0.0;
    }

    /** 0..100, rounded. Drives the progress bar. */
    public int percent() {
        if (creditsRequired <= 0) return 0;
        return (int) Math.round(100.0 * creditsEarned / creditsRequired);
    }

    public boolean isComplete() {
        return groupsTotal > 0 && groupsComplete == groupsTotal;
    }
}
