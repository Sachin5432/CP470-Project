package com.example.laurierpathway.data.model;

import java.util.ArrayList;
import java.util.List;

/** The enrollment numbers shown on the home screen. Made by EnrollmentStats. */
public class EnrollmentOverview {

    /** One program and how many students it has. */
    public static class ProgramCount {
        public final String programId;
        public final String title;
        public final int students;

        public ProgramCount(String programId, String title, int students) {
            this.programId = programId;
            this.title = title;
            this.students = students;
        }
    }

    /** The term the numbers are from, for example "Fall 2026". */
    public String term = "";

    public int totalStudents;
    public int undergradStudents;
    public int graduateStudents;
    public int undergradFullTime;
    public int undergradPartTime;

    /** Every faculty, biggest first. */
    public List<FacultyEnrollment> faculties = new ArrayList<>();

    /** The majors with the most students, biggest first. */
    public List<ProgramCount> popularMajors = new ArrayList<>();

    /** The minors and options with the most students, biggest first. */
    public List<ProgramCount> popularMinors = new ArrayList<>();

    public boolean isEmpty() {
        return totalStudents == 0;
    }
}
