package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.PlannerData;
import com.example.laurierpathway.data.model.ProgramProgress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Calculates the progress summary and course list shown on a program detail screen. */
public final class DegreeProgressCalculator {

    private static final double DEFAULT_COURSE_CREDITS = 0.5;

    private DegreeProgressCalculator() { }

    public static ProgramProgress calculate(PlannerData data) {
        if (data == null || data.program == null) {
            return new ProgramProgress();
        }
        return data.calculate();
    }

    /**
     * Estimates the number of courses represented by the remaining credits, using the
     * average credit value of courses named by this program's requirements.
     */
    public static int estimateRemainingCourses(PlannerData data, ProgramProgress progress) {
        if (data == null || progress == null || !progress.requirementsVerified
                || progress.creditsRemaining() <= 0) {
            return 0;
        }

        double totalCourseCredits = 0.0;
        int courseCount = 0;
        Set<String> namedCodes = normalizeCodes(data.namedCourses());
        for (Course course : data.allCourses) {
            if (course != null && course.courseCode != null
                    && namedCodes.contains(course.courseCode.trim().toUpperCase(Locale.ROOT))
                    && course.credits > 0) {
                totalCourseCredits += course.credits;
                courseCount++;
            }
        }

        double averageCredits = courseCount == 0
                ? DEFAULT_COURSE_CREDITS
                : totalCourseCredits / courseCount;
        return (int) Math.ceil(progress.creditsRemaining() / averageCredits);
    }

    /** Returns each requirement-linked course once, sorted by course code. */
    public static List<Course> checklistCourses(PlannerData data) {
        if (data == null) {
            return Collections.emptyList();
        }

        Set<String> namedCodes = normalizeCodes(data.namedCourses());
        List<Course> result = new ArrayList<>();
        Set<String> addedCodes = new HashSet<>();
        for (Course course : data.allCourses) {
            if (course == null || course.courseCode == null) {
                continue;
            }
            String normalizedCode = course.courseCode.trim().toUpperCase(Locale.ROOT);
            if (namedCodes.contains(normalizedCode) && addedCodes.add(normalizedCode)) {
                result.add(course);
            }
        }
        result.sort(Comparator.comparing(course -> course.courseCode.toUpperCase(Locale.ROOT)));
        return result;
    }

    private static Set<String> normalizeCodes(Set<String> courseCodes) {
        Set<String> normalized = new HashSet<>();
        if (courseCodes != null) {
            for (String courseCode : courseCodes) {
                if (courseCode != null) {
                    normalized.add(courseCode.trim().toUpperCase(Locale.ROOT));
                }
            }
        }
        return normalized;
    }
}
