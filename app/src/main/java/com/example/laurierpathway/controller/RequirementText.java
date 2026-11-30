package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.RequirementGroup;

import java.util.List;
import java.util.Locale;

/**
 * Plain-English wording for Degree Path Planner rows. Pure Java so the wording is unit-tested
 * rather than eyeballed.
 */
public final class RequirementText {

    private RequirementText() {}

    /** 3.0, 1.5, 0.25: one decimal unless a quarter-credit needs two. */
    public static String credits(double value) {
        long quarters = Math.round(Math.max(0, value) * 4);
        double v = quarters / 4.0;
        return quarters % 2 == 0
                ? String.format(Locale.US, "%.1f", v)
                : String.format(Locale.US, "%.2f", v);
    }

    /**
     * What a group asks for, e.g. "1.5 credits in CP at 200-level or above".
     *
     * @param eligible the group's eligible catalogue courses (used for the list rules)
     */
    public static String describe(RequirementGroup g, List<String> eligible) {
        if (g == null) return "";
        int n = eligible == null ? 0 : eligible.size();
        String type = g.ruleType == null ? "" : g.ruleType;
        switch (type) {
            case RequirementGroup.RULE_REQUIRED:
                return n == 0 ? "Required course" : "Required: " + eligible.get(0);
            case RequirementGroup.RULE_ONE_OF:
                // The calendar may name an alternative the catalogue lacks (CP164 or CP114);
                // with only one real option left, "One of CP164" would read as a typo.
                if (n == 0) return "One course from a list";
                if (n == 1) return "Required: " + eligible.get(0);
                return "One of " + join(eligible, " or ");
            case RequirementGroup.RULE_CREDITS_FROM_LIST:
                return credits(g.creditsNeeded) + " credits from a list of " + n + " courses";
            case RequirementGroup.RULE_ELECTIVE:
                return credits(g.creditsNeeded) + " credits from any courses"
                        + (g.subject == null || g.subject.isEmpty() ? ""
                           : " (related " + subjects(g.subject) + " courses suggested)");
            case RequirementGroup.RULE_CREDITS_FROM_SUBJECT:
                return credits(g.creditsNeeded) + " credits in " + subjects(g.subject)
                        + levels(g.minLevel, g.maxLevel);
            default:
                return credits(g.creditsNeeded) + " credits";
        }
    }

    /** Highest year the year filter offers; 400-level and above all count as year 4. */
    public static final int MAX_YEAR = 4;

    /**
     * The undergraduate year a course is normally taken in, from its number: CP104 is year 1,
     * ST362 year 3, anything 400 and up year 4. 0 when the code has no number.
     */
    public static int yearOf(String courseCode) {
        int level = ProgressCalculator.levelOf(courseCode);
        if (level <= 0) return 0;
        return Math.min(MAX_YEAR, level / 100);
    }

    /** "CP", "MA or ST", "GG or GESC". */
    static String subjects(String subject) {
        if (subject == null || subject.trim().isEmpty()) return "the subject";
        StringBuilder sb = new StringBuilder();
        String[] parts = subject.split("\\|");
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i].trim().toUpperCase(Locale.US);
            if (p.isEmpty()) continue;
            if (sb.length() > 0) sb.append(i == parts.length - 1 ? " or " : ", ");
            sb.append(p);
        }
        return sb.toString();
    }

    /** ", any level" / " at 200-level or above" / " at 100-level only" / " at 200- to 300-level". */
    static String levels(int minLevel, int maxLevel) {
        if (minLevel <= 0 && maxLevel <= 0) return ", any level";
        int maxBand = maxLevel > 0 ? (maxLevel / 100) * 100 : 0;
        if (maxLevel > 0 && (minLevel <= 0 || minLevel / 100 == maxLevel / 100)) {
            if (minLevel <= 0 && maxBand > 100) return " at " + maxBand + "-level or below";
            return " at " + maxBand + "-level only";
        }
        if (maxLevel <= 0) return " at " + minLevel + "-level or above";
        return " at " + minLevel + "- to " + maxBand + "-level";
    }

    private static String join(List<String> values, String sep) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(sep);
            sb.append(values.get(i));
        }
        return sb.toString();
    }
}
