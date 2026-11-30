package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.example.laurierpathway.controller.CourseTagMap;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tests for the CSV-backed seeder.
 *
 * <p>Most tests run against a small in-memory catalogue so they stay fast and independent of
 * the asset files. One test reads the real {@code app/src/main/assets/} CSVs off disk and
 * checks the whole catalogue is consistent - that one is the guard against a bad scrape or a
 * hand-edit that breaks referential integrity.
 */
public class DatabaseSeederTest {

    private ProgramDao programDao;
    private CourseDao courseDao;
    private AnalyticsDao analyticsDao;

    /** A CatalogSource backed by strings. */
    private static class MapSource implements DatabaseSeeder.CatalogSource {
        private final Map<String, String> files = new HashMap<>();

        MapSource put(String name, String contents) {
            files.put(name, contents);
            return this;
        }

        @Override
        public InputStream open(String fileName) throws IOException {
            String contents = files.get(fileName);
            if (contents == null) throw new IOException("no such seed file: " + fileName);
            return new ByteArrayInputStream(contents.getBytes(Charset.forName("UTF-8")));
        }
    }

    /**
     * A CatalogSource reading the project's real asset files off disk.
     *
     * <p>Gradle runs unit tests with the module directory as the working directory, so
     * {@code src/main/assets/} is the normal path; the repo-root fallback covers running the
     * tests from elsewhere.
     */
    private static class AssetSource implements DatabaseSeeder.CatalogSource {
        @Override
        public InputStream open(String fileName) throws IOException {
            String[] candidates = {
                    "src/main/assets/" + fileName,
                    "app/src/main/assets/" + fileName
            };
            for (String path : candidates) {
                File file = new File(path);
                if (file.isFile()) return new FileInputStream(file);
            }
            throw new IOException("could not find asset " + fileName
                    + " from working directory " + new File(".").getAbsolutePath());
        }
    }

    private static MapSource smallCatalogue() {
        return new MapSource()
            .put(DatabaseSeeder.FILE_PROGRAMS,
                "programId,title,type,department,description,tags,totalCreditsRequired\n"
              + "MINOR_COMPUTER_SCIENCE,Computer Science Minor,MINOR,PCS,"
              + "\"Built around CP courses, 6 core.\",\"TECH,DATA\",3.0\n"
              + "OPT_DATA_ANALYTICS,Data Analytics Option,OPTION,Data Science,"
              + "\"Analytics, modelling.\",\"DATA,TECH\",2.0\n"
              + "MINOR_ENGLISH,English Minor,MINOR,English,Literature.,ARTS,3.0\n")
            .put(DatabaseSeeder.FILE_COURSES,
                "courseCode,title,credits\n"
              + "CP104,Introduction to Programming,0.5\n"
              + "CP164,Data Structures I,0.5\n"
              + "MA122,Introductory Linear Algebra,0.5\n"
              + "DATA100,Introduction to Data Analytics,0.5\n"
              + "EN101,Good Stories,0.5\n")
            .put(DatabaseSeeder.FILE_PROGRAM_COURSES,
                "programId,courseCode,isRequired\n"
              + "MINOR_COMPUTER_SCIENCE,CP104,1\n"
              + "MINOR_COMPUTER_SCIENCE,CP164,1\n"
              + "MINOR_COMPUTER_SCIENCE,MA122,0\n"
              + "OPT_DATA_ANALYTICS,DATA100,1\n"
              + "MINOR_ENGLISH,EN101,1\n")
            .put(DatabaseSeeder.FILE_CAREER_OUTCOMES,
                "programId,jobTitle,industry\n"
              + "MINOR_COMPUTER_SCIENCE,Software Developer,Software & Technology\n"
              + "OPT_DATA_ANALYTICS,Data Analyst,Analytics & AI\n");
    }

    @Before
    public void setUp() {
        programDao   = mock(ProgramDao.class);
        courseDao    = mock(CourseDao.class);
        analyticsDao = mock(AnalyticsDao.class);
        DatabaseSeeder.setCatalogSource(null);
    }

    @After
    public void tearDown() {
        DatabaseSeeder.setCatalogSource(null);
    }

    // ------------------------------------------------------------ wiring

    @Test
    public void seedingWithoutAnInstalledSourceFailsLoudly() {
        try {
            DatabaseSeeder.seed(programDao, courseDao, analyticsDao);
            fail("expected IllegalStateException when no CatalogSource is installed");
        } catch (IllegalStateException expected) {
            assertTrue(expected.getMessage().contains("CatalogSource"));
        }
    }

    @Test
    public void installedSourceIsUsedByTheUnchangedSeedSignature() {
        DatabaseSeeder.setCatalogSource(smallCatalogue());
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao);
        verify(programDao).insertPrograms(anyProgramList());
    }

    @SuppressWarnings("unchecked")
    private static List<Program> anyProgramList() {
        return org.mockito.ArgumentMatchers.anyList();
    }

    // ------------------------------------------------------------ parsing

    @Test
    public void programsAreParsedIncludingQuotedDescriptionsAndTags() {
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao, smallCatalogue());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Program>> captor = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertPrograms(captor.capture());
        List<Program> programs = captor.getValue();

        assertEquals(3, programs.size());
        Program cs = findProgram(programs, "MINOR_COMPUTER_SCIENCE");
        assertNotNull(cs);
        assertEquals("Computer Science Minor", cs.title);
        assertEquals("MINOR", cs.type);
        assertEquals("TECH,DATA", cs.tags);
        assertEquals("Built around CP courses, 6 core.", cs.description);
        assertEquals(3.0, cs.totalCreditsRequired, 0.0001);
    }

    @Test
    public void baselineCountersAreNonZeroAndDeterministic() {
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao, smallCatalogue());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Program>> first = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertPrograms(first.capture());

        for (Program p : first.getValue()) {
            assertTrue("viewCount should be seeded", p.viewCount > 0);
            assertTrue("recommendCount should be seeded", p.recommendCount > 0);
            assertTrue("bookmarkCount should be seeded", p.bookmarkCount > 0);
        }

        // Re-seeding into fresh mocks must produce the same numbers.
        ProgramDao again = mock(ProgramDao.class);
        DatabaseSeeder.seed(again, mock(CourseDao.class), mock(AnalyticsDao.class), smallCatalogue());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Program>> second = ArgumentCaptor.forClass(List.class);
        verify(again).insertPrograms(second.capture());

        Map<String, Integer> firstViews = new HashMap<>();
        for (Program p : first.getValue()) firstViews.put(p.programId, p.viewCount);
        for (Program p : second.getValue()) {
            assertEquals("counters must be deterministic for " + p.programId,
                    firstViews.get(p.programId), Integer.valueOf(p.viewCount));
        }
    }

    @Test
    public void coursesCrossRefsAndCareerOutcomesAreAllInserted() {
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao, smallCatalogue());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Course>> courses = ArgumentCaptor.forClass(List.class);
        verify(courseDao).insertCourses(courses.capture());
        assertEquals(5, courses.getValue().size());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ProgramCourseCrossRef>> refs = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertCrossRefs(refs.capture());
        assertEquals(5, refs.getValue().size());
        boolean sawRequired = false, sawElective = false;
        for (ProgramCourseCrossRef x : refs.getValue()) {
            if (x.isRequired) sawRequired = true; else sawElective = true;
        }
        assertTrue("isRequired should parse as true somewhere", sawRequired);
        assertTrue("isRequired should parse as false somewhere", sawElective);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CareerOutcome>> careers = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertCareerOutcomes(careers.capture());
        assertEquals(2, careers.getValue().size());
    }

    @Test
    public void demoStudentStateIsSeeded() {
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao, smallCatalogue());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StudentCourseProgress>> progress = ArgumentCaptor.forClass(List.class);
        verify(courseDao).insertCourseProgressList(progress.capture());
        Set<String> completed = new HashSet<>();
        for (StudentCourseProgress p : progress.getValue()) {
            assertTrue(p.isCompleted);
            completed.add(p.courseCode);
        }
        assertTrue(completed.contains("CP104"));
        assertTrue(completed.contains("CP164"));
        assertTrue(completed.contains("MA122"));

        ArgumentCaptor<StudentBookmark> bookmark = ArgumentCaptor.forClass(StudentBookmark.class);
        verify(programDao).insertBookmark(bookmark.capture());
        assertEquals(DatabaseSeeder.DEMO_BOOKMARK, bookmark.getValue().programId);
    }

    @Test
    public void everythingIsClearedBeforeInserting() {
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao, smallCatalogue());
        verify(programDao).clearAllBookmarks();
        verify(programDao).clearAllCareerOutcomes();
        verify(programDao).clearAllCrossRefs();
        verify(programDao).clearAllPrograms();
        verify(courseDao).clearAllCourseProgress();
        verify(courseDao).clearAllCourses();
    }

    // ------------------------------------------------------------ failure handling

    @Test
    public void anUnreadableCatalogueLeavesTheDatabaseAlone() {
        DatabaseSeeder.CatalogSource broken = new DatabaseSeeder.CatalogSource() {
            @Override
            public InputStream open(String fileName) throws IOException {
                throw new IOException("asset missing: " + fileName);
            }
        };
        try {
            DatabaseSeeder.seed(programDao, courseDao, analyticsDao, broken);
            fail("expected the seeder to report an unreadable catalogue");
        } catch (RuntimeException expected) {
            // The important part: nothing was wiped before the failure.
            verify(programDao, org.mockito.Mockito.never()).clearAllPrograms();
            verify(courseDao, org.mockito.Mockito.never()).clearAllCourses();
        }
    }

    @Test
    public void anEmptyCatalogueIsRejectedRatherThanWipingTheDatabase() {
        MapSource empty = new MapSource()
                .put(DatabaseSeeder.FILE_PROGRAMS, "programId,title,type,department,description,tags,totalCreditsRequired\n")
                .put(DatabaseSeeder.FILE_COURSES, "courseCode,title,credits\n")
                .put(DatabaseSeeder.FILE_PROGRAM_COURSES, "programId,courseCode,isRequired\n")
                .put(DatabaseSeeder.FILE_CAREER_OUTCOMES, "programId,jobTitle,industry\n");
        try {
            DatabaseSeeder.seed(programDao, courseDao, analyticsDao, empty);
            fail("expected an empty catalogue to be rejected");
        } catch (RuntimeException expected) {
            verify(programDao, org.mockito.Mockito.never()).clearAllPrograms();
        }
    }

    @Test(expected = IllegalArgumentException.class)
    public void nullSourceIsRejected() {
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao, null);
    }

    // ------------------------------------------------------------ the real assets

    /**
     * Reads the actual CSVs in {@code app/src/main/assets/} and checks the catalogue holds
     * together: every cross-ref and career outcome points at a real program and a real
     * course, every program's tags are tags the quiz knows, and every course's subject
     * prefix is one CourseTagMap can score.
     */
    @Test
    public void realAssetCatalogueIsInternallyConsistent() {
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao, new AssetSource());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Program>> programCaptor = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertPrograms(programCaptor.capture());
        List<Program> programs = programCaptor.getValue();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Course>> courseCaptor = ArgumentCaptor.forClass(List.class);
        verify(courseDao).insertCourses(courseCaptor.capture());
        List<Course> courses = courseCaptor.getValue();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ProgramCourseCrossRef>> refCaptor = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertCrossRefs(refCaptor.capture());
        List<ProgramCourseCrossRef> refs = refCaptor.getValue();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<CareerOutcome>> careerCaptor = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertCareerOutcomes(careerCaptor.capture());
        List<CareerOutcome> careers = careerCaptor.getValue();

        assertTrue("expected the full program catalogue, got " + programs.size(),
                programs.size() >= 40);
        assertTrue("expected the full course catalogue, got " + courses.size(),
                courses.size() >= 2000);
        assertTrue("expected plenty of program-course links, got " + refs.size(),
                refs.size() >= 400);
        assertTrue("expected career outcomes, got " + careers.size(), careers.size() >= 100);

        Set<String> programIds = new HashSet<>();
        for (Program p : programs) {
            assertFalse("blank programId", p.programId.isEmpty());
            assertTrue("duplicate programId " + p.programId, programIds.add(p.programId));
            assertNotNull("null title for " + p.programId, p.title);
            assertTrue("bad type for " + p.programId,
                    p.type.equals("MINOR") || p.type.equals("OPTION") || p.type.equals("CONCENTRATION")
                            || p.type.equals("MAJOR"));
            assertTrue("totalCreditsRequired should be positive for " + p.programId,
                    p.totalCreditsRequired > 0);

            List<String> tags = QuizScorer.parseTags(p.tags);
            assertFalse(p.programId + " has no tag the quiz recognises: " + p.tags, tags.isEmpty());
            for (String tag : tags) {
                assertTrue(p.programId + " carries unknown tag " + tag,
                        QuizQuestionBank.tagIndex(tag) >= 0);
            }
        }

        Set<String> courseCodes = new HashSet<>();
        for (Course c : courses) {
            assertFalse("blank courseCode", c.courseCode.isEmpty());
            assertTrue("duplicate courseCode " + c.courseCode, courseCodes.add(c.courseCode));
            assertTrue("credits should be positive for " + c.courseCode, c.credits > 0);
            assertTrue(c.courseCode + " has a subject CourseTagMap cannot score",
                    CourseTagMap.isKnownSubject(CourseTagMap.subjectOf(c.courseCode)));
        }

        for (ProgramCourseCrossRef x : refs) {
            assertTrue("cross-ref points at unknown program " + x.programId,
                    programIds.contains(x.programId));
            assertTrue("cross-ref points at unknown course " + x.courseCode,
                    courseCodes.contains(x.courseCode));
        }

        for (CareerOutcome o : careers) {
            assertTrue("career outcome points at unknown program " + o.programId,
                    programIds.contains(o.programId));
        }

        // The demo bookmark and completed courses must exist in the catalogue, or the
        // walkthrough starts with dangling references.
        assertTrue("demo bookmark missing from catalogue",
                programIds.contains(DatabaseSeeder.DEMO_BOOKMARK));
        for (String code : DatabaseSeeder.DEMO_COMPLETED_COURSES) {
            assertTrue("demo completed course missing from catalogue: " + code,
                    courseCodes.contains(code));
        }

        // Every minor, option and concentration needs course links, or its detail screen is
        // empty. Majors may be built only from subject-credit rules (e.g. History), so they
        // are exempt.
        Set<String> programsWithCourses = new HashSet<>();
        for (ProgramCourseCrossRef x : refs) programsWithCourses.add(x.programId);
        for (Program p : programs) {
            if ("MAJOR".equals(p.type)) continue;
            assertTrue("no courses linked to " + p.programId, programsWithCourses.contains(p.programId));
        }
    }

    private static Program findProgram(List<Program> programs, String id) {
        for (Program p : programs) {
            if (id.equals(p.programId)) return p;
        }
        return null;
    }
}
