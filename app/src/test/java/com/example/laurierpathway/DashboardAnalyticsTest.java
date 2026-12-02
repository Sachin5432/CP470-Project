package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.data.model.EnrollmentOverview;
import com.example.laurierpathway.data.model.FacultyEnrollment;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramEnrollment;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.ui.dashboard.DashboardActivity;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Unit tests for Teammate E's Dashboard component (#9), covering enrollment stats calculation,
 * program popularity ranking, faculty total aggregations, search filtering, and formatting.
 */
public class DashboardAnalyticsTest {

    private static FacultyEnrollment createFaculty(String name, int undergradFT, int undergradPT, int grad) {
        FacultyEnrollment faculty = new FacultyEnrollment();
        faculty.faculty = name;
        faculty.undergradFullTime = undergradFT;
        faculty.undergradPartTime = undergradPT;
        faculty.undergradTotal = undergradFT + undergradPT;
        faculty.graduateTotal = grad;
        faculty.total = faculty.undergradTotal + grad;
        return faculty;
    }

    private static ProgramEnrollment createProgramEnrollment(String id, int students) {
        ProgramEnrollment enrollment = new ProgramEnrollment();
        enrollment.programId = id;
        enrollment.students = students;
        return enrollment;
    }

    @Test
    public void buildOverview_calculatesTotalsAndOrdersFacultiesByPopulation() {
        List<FacultyEnrollment> faculties = Arrays.asList(
                createFaculty("Arts", 500, 100, 50),     // total = 650
                createFaculty("Business", 3000, 200, 300), // total = 3500
                createFaculty("Science", 1200, 100, 150)  // total = 1450
        );

        List<Program> programs = Arrays.asList(
                new Program("MAJ_BBA", "Business Administration", RequirementGroup.TYPE_MAJOR, "SBE", "", "", 20.0, 0, 0, 0),
                new Program("MAJ_CS", "Computer Science", RequirementGroup.TYPE_MAJOR, "Science", "", "", 20.0, 0, 0, 0),
                new Program("MIN_ECON", "Economics Minor", "MINOR", "SBE", "", "", 3.0, 0, 0, 0)
        );

        List<ProgramEnrollment> enrollments = Arrays.asList(
                createProgramEnrollment("MAJ_BBA", 3467),
                createProgramEnrollment("MAJ_CS", 1200),
                createProgramEnrollment("MIN_ECON", 782)
        );

        EnrollmentOverview overview = EnrollmentStats.buildOverview("Fall 2026", faculties, enrollments, programs, 5);

        assertNotNull(overview);
        assertFalse(overview.isEmpty());
        assertEquals("Fall 2026", overview.term);
        assertEquals(5600, overview.totalStudents);
        assertEquals(5100, overview.undergradStudents);
        assertEquals(500, overview.graduateStudents);
        assertEquals(4700, overview.undergradFullTime);
        assertEquals(400, overview.undergradPartTime);

        // Faculty order check (biggest first)
        assertEquals("Business", overview.faculties.get(0).faculty);
        assertEquals("Science", overview.faculties.get(1).faculty);
        assertEquals("Arts", overview.faculties.get(2).faculty);

        // Popular majors & minors check
        assertEquals(2, overview.popularMajors.size());
        assertEquals("MAJ_BBA", overview.popularMajors.get(0).programId);
        assertEquals(3467, overview.popularMajors.get(0).students);
        assertEquals("MAJ_CS", overview.popularMajors.get(1).programId);

        assertEquals(1, overview.popularMinors.size());
        assertEquals("MIN_ECON", overview.popularMinors.get(0).programId);
        assertEquals(782, overview.popularMinors.get(0).students);
    }

    @Test
    public void buildOverview_handlesNullAndEmptyDataGracefully() {
        EnrollmentOverview overview = EnrollmentStats.buildOverview("Fall 2026", null, null, null, 5);
        assertNotNull(overview);
        assertTrue(overview.isEmpty());
        assertEquals(0, overview.totalStudents);
        assertTrue(overview.faculties.isEmpty());
        assertTrue(overview.popularMajors.isEmpty());
        assertTrue(overview.popularMinors.isEmpty());
    }

    @Test
    public void buildOverview_respectsTopCountLimit() {
        List<Program> programs = new ArrayList<>();
        List<ProgramEnrollment> enrollments = new ArrayList<>();

        for (int i = 1; i <= 10; i++) {
            String id = "MAJ_PROG_" + i;
            programs.add(new Program(id, "Program " + i, RequirementGroup.TYPE_MAJOR, "Dept", "", "", 20.0, 0, 0, 0));
            enrollments.add(createProgramEnrollment(id, i * 100));
        }

        EnrollmentOverview overview = EnrollmentStats.buildOverview("Fall 2026", Collections.emptyList(), enrollments, programs, 3);

        assertEquals(3, overview.popularMajors.size());
        // Highest student count first
        assertEquals("MAJ_PROG_10", overview.popularMajors.get(0).programId);
        assertEquals(1000, overview.popularMajors.get(0).students);
        assertEquals("MAJ_PROG_9", overview.popularMajors.get(1).programId);
        assertEquals("MAJ_PROG_8", overview.popularMajors.get(2).programId);
    }

    @Test
    public void withCommas_formatsNumbersCorrectly() {
        assertEquals("0", EnrollmentStats.withCommas(0));
        assertEquals("999", EnrollmentStats.withCommas(999));
        assertEquals("1,000", EnrollmentStats.withCommas(1000));
        assertEquals("24,163", EnrollmentStats.withCommas(24163));
        assertEquals("1,234,567", EnrollmentStats.withCommas(1234567));
    }

    @Test
    public void filterProgramCounts_filtersByTitleCaseInsensitively() {
        List<EnrollmentOverview.ProgramCount> list = Arrays.asList(
                new EnrollmentOverview.ProgramCount("MAJ_BBA", "Business Administration", 3000),
                new EnrollmentOverview.ProgramCount("MAJ_CS", "Computer Science", 1200),
                new EnrollmentOverview.ProgramCount("MIN_ECON", "Economics Minor", 782)
        );

        List<EnrollmentOverview.ProgramCount> filtered = DashboardActivity.filterProgramCounts(list, "computer");
        assertEquals(1, filtered.size());
        assertEquals("MAJ_CS", filtered.get(0).programId);

        List<EnrollmentOverview.ProgramCount> emptyFilter = DashboardActivity.filterProgramCounts(list, "");
        assertEquals(3, emptyFilter.size());

        List<EnrollmentOverview.ProgramCount> noMatchFilter = DashboardActivity.filterProgramCounts(list, "biology");
        assertTrue(noMatchFilter.isEmpty());
    }

    @Test
    public void numberedList_formatsProgramListAndHandlesEmpty() {
        assertEquals("• None found", DashboardActivity.numberedList(null));
        assertEquals("• None found", DashboardActivity.numberedList(Collections.emptyList()));

        List<EnrollmentOverview.ProgramCount> list = Collections.singletonList(
                new EnrollmentOverview.ProgramCount("MAJ_BBA", "Business Administration", 3467)
        );
        String formatted = DashboardActivity.numberedList(list);
        assertTrue(formatted.contains("1. Business Administration: 3,467 students"));
    }
}
