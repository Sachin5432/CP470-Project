package com.example.laurierpathway.data.model;

/**
 * The prerequisites, corequisites and exclusions for one course, copied from the
 * academic calendar (assets/course_requirements.csv).
 * They are only shown to the student. The app does not check them.
 */
public class CourseRequirements {

    public final String courseCode;
    public final String prerequisites;
    public final String corequisites;
    public final String exclusions;

    public CourseRequirements(String courseCode, String prerequisites,
                              String corequisites, String exclusions) {
        this.courseCode = courseCode;
        this.prerequisites = cleanText(prerequisites);
        this.corequisites = cleanText(corequisites);
        this.exclusions = cleanText(exclusions);
    }

    /** Turns null into "" and removes spaces at the ends. */
    private static String cleanText(String text) {
        if (text == null) {
            return "";
        }
        return text.trim();
    }

    /** True if the course has no prerequisites, corequisites or exclusions. */
    public boolean isEmpty() {
        return prerequisites.isEmpty() && corequisites.isEmpty() && exclusions.isEmpty();
    }
}
