package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.EnrollmentOverview;
import com.example.laurierpathway.data.model.FacultyEnrollment;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramEnrollment;
import com.example.laurierpathway.data.model.RequirementGroup;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns the enrollment tables into the numbers shown on the home screen:
 * total students, students per faculty, and the most popular majors and minors.
 */
public final class EnrollmentStats {

    private EnrollmentStats() {
        // Only static methods, so no objects are needed.
    }

    /**
     * Builds the home screen numbers.
     *
     * @param faculties   students in each faculty
     * @param enrollments students in each program
     * @param programs    every program (for the titles)
     * @param topCount    how many popular majors and minors to list
     */
    public static EnrollmentOverview buildOverview(String term,
                                                   List<FacultyEnrollment> faculties,
                                                   List<ProgramEnrollment> enrollments,
                                                   List<Program> programs,
                                                   int topCount) {
        EnrollmentOverview overview = new EnrollmentOverview();
        overview.term = term;

        // Add up the faculties to get the university totals.
        if (faculties != null) {
            for (FacultyEnrollment faculty : faculties) {
                overview.totalStudents += faculty.total;
                overview.undergradStudents += faculty.undergradTotal;
                overview.graduateStudents += faculty.graduateTotal;
                overview.undergradFullTime += faculty.undergradFullTime;
                overview.undergradPartTime += faculty.undergradPartTime;
                overview.faculties.add(faculty);
            }
        }

        // Biggest faculty first.
        Collections.sort(overview.faculties, new Comparator<FacultyEnrollment>() {
            @Override
            public int compare(FacultyEnrollment a, FacultyEnrollment b) {
                return Integer.compare(b.total, a.total);
            }
        });

        // Split the programs into majors and minors, with their student counts.
        Map<String, Program> programsById = new HashMap<>();
        if (programs != null) {
            for (Program program : programs) {
                programsById.put(program.programId, program);
            }
        }

        List<EnrollmentOverview.ProgramCount> majors = new ArrayList<>();
        List<EnrollmentOverview.ProgramCount> minors = new ArrayList<>();
        if (enrollments != null) {
            for (ProgramEnrollment enrollment : enrollments) {
                Program program = programsById.get(enrollment.programId);
                if (program == null || enrollment.students <= 0) {
                    continue;
                }
                EnrollmentOverview.ProgramCount count = new EnrollmentOverview.ProgramCount(
                        program.programId, program.title, enrollment.students);
                if (RequirementGroup.TYPE_MAJOR.equals(program.type)) {
                    majors.add(count);
                } else {
                    minors.add(count);
                }
            }
        }

        overview.popularMajors = biggestFirst(majors, topCount);
        overview.popularMinors = biggestFirst(minors, topCount);
        return overview;
    }

    /** Sorts by number of students (most first) and keeps the first {@code count}. */
    private static List<EnrollmentOverview.ProgramCount> biggestFirst(
            List<EnrollmentOverview.ProgramCount> list, int count) {
        Collections.sort(list, new Comparator<EnrollmentOverview.ProgramCount>() {
            @Override
            public int compare(EnrollmentOverview.ProgramCount a, EnrollmentOverview.ProgramCount b) {
                if (a.students != b.students) {
                    return Integer.compare(b.students, a.students);
                }
                return a.title.compareTo(b.title);
            }
        });

        List<EnrollmentOverview.ProgramCount> result = new ArrayList<>();
        for (int i = 0; i < list.size() && i < count; i++) {
            result.add(list.get(i));
        }
        return result;
    }

    /** Formats a number with commas, for example 24163 becomes "24,163". */
    public static String withCommas(int number) {
        return NumberFormat.getIntegerInstance(Locale.US).format(number);
    }
}
