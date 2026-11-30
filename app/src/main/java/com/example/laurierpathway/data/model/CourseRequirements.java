package com.example.laurierpathway.data.model;

/**
 * What the academic calendar says a course requires, word for word: prerequisites,
 * co-requisites and exclusions. Shown under each course in the Degree Path Planner.
 *
 * <p>Read-only reference text from {@code assets/course_requirements.csv}, scraped from the
 * WLU 2026/27 calendar's course pages. It is displayed, not evaluated: the calendar's rules
 * ("one of (MA101 or MA103); and ...", "registration in ...", minimum grades) are free text,
 * and turning them into a prerequisite graph is deliberately out of scope.
 */
public class CourseRequirements {

    public final String courseCode;
    public final String prerequisites;
    public final String corequisites;
    public final String exclusions;

    public CourseRequirements(String courseCode, String prerequisites,
                              String corequisites, String exclusions) {
        this.courseCode = courseCode;
        this.prerequisites = prerequisites == null ? "" : prerequisites.trim();
        this.corequisites = corequisites == null ? "" : corequisites.trim();
        this.exclusions = exclusions == null ? "" : exclusions.trim();
    }

    /** True when the calendar lists none of the three. */
    public boolean isEmpty() {
        return prerequisites.isEmpty() && corequisites.isEmpty() && exclusions.isEmpty();
    }
}
