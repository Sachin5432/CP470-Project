package com.example.laurierpathway.data.model;

/** A course paired with how well it matched the student's quiz answers (0 to 100). */
public class CourseMatch {
    public final String courseCode;
    public final String title;
    public final int matchPercent;

    public CourseMatch(String courseCode, String title, int matchPercent) {
        this.courseCode = courseCode;
        this.title = title;
        this.matchPercent = matchPercent;
    }

    @Override
    public String toString() {
        return courseCode + "=" + matchPercent + "%";
    }
}
