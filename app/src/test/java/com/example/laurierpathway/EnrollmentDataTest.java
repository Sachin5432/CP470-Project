package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.controller.ProgressCalculator;
import com.example.laurierpathway.data.db.CsvReader;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.EnrollmentDao;
import com.example.laurierpathway.data.model.EnrollmentOverview;
import com.example.laurierpathway.data.model.FacultyEnrollment;
import com.example.laurierpathway.data.model.MinorPairing;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramEnrollment;
import com.example.laurierpathway.data.model.SubjectRegistration;

import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Tests for the enrollment numbers from Laurier's Registrar's Report (Fall 2026).
 * Most tests read the real CSV files in assets/ to check they fit together.
 */
public class EnrollmentDataTest {

    /** Reads the real CSV files from the project folder. */
    private static class AssetSource implements DatabaseSeeder.CatalogSource {
        @Override
        public InputStream open(String fileName) throws IOException {
            String[] paths = {"src/main/assets/" + fileName, "app/src/main/assets/" + fileName};
            for (String path : paths) {
                File file = new File(path);
                if (file.isFile()) {
                    return new FileInputStream(file);
                }
            }
            throw new IOException("could not find asset " + fileName);
        }
    }

    private static final AssetSource ASSETS = new AssetSource();

    /** Every program id in programs.csv. */
    private static Set<String> programIds() throws IOException {
        Set<String> ids = new HashSet<>();
        for (List<String> row : CsvReader.readRows(ASSETS.open(DatabaseSeeder.FILE_PROGRAMS))) {
            ids.add(CsvReader.field(row, 0));
        }
        return ids;
    }

    @Test
    public void facultyTotalsMatchTheRegistrarsReport() throws IOException {
        List<FacultyEnrollment> faculties = DatabaseSeeder.readFacultyEnrollment(ASSETS);
        int total = 0;
        int undergrad = 0;
        int graduate = 0;
        for (FacultyEnrollment faculty : faculties) {
            total += faculty.total;
            undergrad += faculty.undergradTotal;
            graduate += faculty.graduateTotal;
            assertEquals(faculty.faculty, faculty.undergradTotal + faculty.graduateTotal, faculty.total);
        }
        // The grand totals printed in report A1, Fall 2026.
        assertEquals(24163, total);
        assertEquals(21816, undergrad);
        assertEquals(2347, graduate);
    }

    @Test
    public void everyProgramWithNumbersIsInTheApp() throws IOException {
        Set<String> ids = programIds();
        for (ProgramEnrollment enrollment : DatabaseSeeder.readProgramEnrollment(ASSETS)) {
            assertTrue("unknown program " + enrollment.programId, ids.contains(enrollment.programId));
            assertTrue(enrollment.students >= 0);
            assertTrue(enrollment.newStudents <= enrollment.students);
        }
    }

    @Test
    public void everyPairingIsAMajorWithAMinorOrOption() throws IOException {
        Set<String> ids = programIds();
        List<MinorPairing> pairings = DatabaseSeeder.readMinorPairings(ASSETS);
        assertFalse(pairings.isEmpty());
        for (MinorPairing pairing : pairings) {
            assertTrue(ids.contains(pairing.majorId));
            assertTrue(ids.contains(pairing.minorId));
            assertTrue(pairing.majorId.startsWith("MAJ_"));
            assertFalse(pairing.minorId.startsWith("MAJ_"));
            assertTrue(pairing.students > 0);
        }
    }

    @Test
    public void everySubjectIsACourseSubjectInTheCatalogue() throws IOException {
        Set<String> subjects = new HashSet<>();
        for (List<String> row : CsvReader.readRows(ASSETS.open(DatabaseSeeder.FILE_COURSES))) {
            subjects.add(ProgressCalculator.subjectOf(CsvReader.field(row, 0)));
        }
        for (SubjectRegistration subject : DatabaseSeeder.readSubjectRegistrations(ASSETS)) {
            assertTrue("unknown subject " + subject.subject, subjects.contains(subject.subject));
        }
    }

    @Test
    public void seedEnrollmentReplacesAllFourTables() {
        EnrollmentDao dao = mock(EnrollmentDao.class);
        DatabaseSeeder.seedEnrollment(dao, ASSETS);
        verify(dao).clearFaculties();
        verify(dao).clearPrograms();
        verify(dao).clearPairings();
        verify(dao).clearSubjects();
        verify(dao).insertFaculties(anyList());
        verify(dao).insertPrograms(anyList());
        verify(dao).insertPairings(anyList());
        verify(dao).insertSubjects(anyList());
    }

    // EnrollmentStats

    private static FacultyEnrollment faculty(String name, int undergrad, int graduate) {
        FacultyEnrollment faculty = new FacultyEnrollment();
        faculty.faculty = name;
        faculty.undergradTotal = undergrad;
        faculty.undergradFullTime = undergrad;
        faculty.graduateTotal = graduate;
        faculty.total = undergrad + graduate;
        return faculty;
    }

    private static ProgramEnrollment enrollment(String id, int students) {
        ProgramEnrollment enrollment = new ProgramEnrollment();
        enrollment.programId = id;
        enrollment.students = students;
        return enrollment;
    }

    @Test
    public void overviewAddsUpFacultiesAndListsPopularProgramsBiggestFirst() {
        List<Program> programs = Arrays.asList(
                new Program("MAJ_A", "Major A", "MAJOR", "", "", "", 20, 0, 0, 0),
                new Program("MAJ_B", "Major B", "MAJOR", "", "", "", 20, 0, 0, 0),
                new Program("MIN_C", "Minor C", "MINOR", "", "", "", 3, 0, 0, 0));
        EnrollmentOverview overview = EnrollmentStats.buildOverview("Fall 2026",
                Arrays.asList(faculty("Arts", 100, 10), faculty("Science", 300, 20)),
                Arrays.asList(enrollment("MAJ_A", 50), enrollment("MAJ_B", 80),
                        enrollment("MIN_C", 7), enrollment("NOT_IN_APP", 999)),
                programs, 5);

        assertEquals(430, overview.totalStudents);
        assertEquals(400, overview.undergradStudents);
        assertEquals(30, overview.graduateStudents);
        assertEquals("Science", overview.faculties.get(0).faculty);
        assertEquals("MAJ_B", overview.popularMajors.get(0).programId);
        assertEquals(2, overview.popularMajors.size());
        assertEquals(1, overview.popularMinors.size());
        assertFalse(overview.isEmpty());
    }

    @Test
    public void emptyDataGivesAnEmptyOverview() {
        EnrollmentOverview overview = EnrollmentStats.buildOverview("Fall 2026",
                new ArrayList<FacultyEnrollment>(), null, null, 5);
        assertTrue(overview.isEmpty());
        assertTrue(overview.popularMajors.isEmpty());
    }

    @Test
    public void numbersAreFormattedWithCommas() {
        assertEquals("24,163", EnrollmentStats.withCommas(24163));
        assertEquals("47", EnrollmentStats.withCommas(47));
    }
}
