package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.RequirementGroup;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds the plain English text shown on each row of the Degree Path Planner,
 * for example "1.5 credits in CP at 200-level or above".
 */
public final class RequirementText {

    /** The highest year in the year filter. 400 level courses and above count as year 4. */
    public static final int MAX_YEAR = 4;

    private RequirementText() {
        // Only static methods, so no objects are needed.
    }

    /**
     * Formats a credit amount: 3.0, 1.5, and 0.25 for a quarter credit.
     * The value is rounded to the nearest quarter first.
     */
    public static String credits(double value) {
        if (value < 0) {
            value = 0;
        }
        long quarters = Math.round(value * 4);
        double rounded = quarters / 4.0;

        boolean isQuarter = quarters % 2 != 0;   // 0.25, 0.75, 1.25 and so on
        if (isQuarter) {
            return String.format(Locale.US, "%.2f", rounded);
        }
        return String.format(Locale.US, "%.1f", rounded);
    }

    /**
     * What a requirement group asks for, in words.
     *
     * @param eligible the courses that can count toward the group
     */
    public static String describe(RequirementGroup group, List<String> eligible) {
        if (group == null) {
            return "";
        }
        if (eligible == null) {
            eligible = new ArrayList<>();
        }
        int count = eligible.size();
        String type = group.ruleType;
        if (type == null) {
            type = "";
        }
        String credits = credits(group.creditsNeeded);

        if (type.equals(RequirementGroup.RULE_REQUIRED)) {
            if (count == 0) {
                return "Required course";
            }
            return "Required: " + eligible.get(0);
        }

        if (type.equals(RequirementGroup.RULE_ONE_OF)) {
            if (count == 0) {
                return "One course from a list";
            }
            // If only one of the options is in the catalogue, it is really just required.
            if (count == 1) {
                return "Required: " + eligible.get(0);
            }
            return "One of " + join(eligible, " or ");
        }

        if (type.equals(RequirementGroup.RULE_CREDITS_FROM_LIST)) {
            return credits + " credits from a list of " + count + " courses";
        }

        if (type.equals(RequirementGroup.RULE_ELECTIVE)) {
            String text = credits + " credits from any courses";
            if (group.subject != null && !group.subject.isEmpty()) {
                text = text + " (related " + subjects(group.subject) + " courses suggested)";
            }
            return text;
        }

        if (type.equals(RequirementGroup.RULE_CREDITS_FROM_SUBJECT)) {
            return credits + " credits in " + subjects(group.subject)
                    + levels(group.minLevel, group.maxLevel);
        }

        return credits + " credits";
    }

    /** The year a course is usually taken in: CP104 is 1, ST362 is 3, 400 and up is 4. */
    public static int yearOf(String courseCode) {
        return ProgressCalculator.yearOf(courseCode);
    }

    /** Turns "CP" into "CP", "MA|ST" into "MA or ST", and "A|B|C" into "A, B or C". */
    static String subjects(String subject) {
        if (subject == null || subject.trim().isEmpty()) {
            return "the subject";
        }

        String[] parts = subject.split("\\|");
        String text = "";
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i].trim().toUpperCase(Locale.US);
            if (part.isEmpty()) {
                continue;
            }
            if (!text.isEmpty()) {
                boolean isLast = i == parts.length - 1;
                if (isLast) {
                    text = text + " or ";
                } else {
                    text = text + ", ";
                }
            }
            text = text + part;
        }
        return text;
    }

    /**
     * Describes a level range, for example:
     *   ", any level"
     *   " at 200-level or above"
     *   " at 100-level only"
     *   " at 300-level or below"
     *   " at 200- to 300-level"
     */
    static String levels(int minLevel, int maxLevel) {
        boolean hasMin = minLevel > 0;
        boolean hasMax = maxLevel > 0;

        if (!hasMin && !hasMax) {
            return ", any level";
        }

        if (!hasMax) {
            return " at " + minLevel + "-level or above";
        }

        // Round the max down to its hundred: 299 becomes 200.
        int maxHundred = (maxLevel / 100) * 100;

        if (!hasMin) {
            if (maxHundred > 100) {
                return " at " + maxHundred + "-level or below";
            }
            return " at " + maxHundred + "-level only";
        }

        boolean sameHundred = minLevel / 100 == maxLevel / 100;
        if (sameHundred) {
            return " at " + maxHundred + "-level only";
        }
        return " at " + minLevel + "- to " + maxHundred + "-level";
    }

    /** Joins a list of words with a separator, for example "CP164 or CP114". */
    private static String join(List<String> words, String separator) {
        String text = "";
        for (int i = 0; i < words.size(); i++) {
            if (i > 0) {
                text = text + separator;
            }
            text = text + words.get(i);
        }
        return text;
    }
}
