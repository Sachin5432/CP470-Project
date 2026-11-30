package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.db.RequirementDao;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.model.RequirementGroupCourse;

import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Seeding of the Degree Path Planner requirement tables. */
public class RequirementSeedingTest {

    private ProgramDao programDao;
    private CourseDao courseDao;
    private AnalyticsDao analyticsDao;
    private RequirementDao requirementDao;

    private static final class MapSource implements DatabaseSeeder.CatalogSource {
        final Map<String, String> files = new HashMap<>();

        MapSource put(String name, String contents) {
            files.put(name, contents);
            return this;
        }

        @Override
        public InputStream open(String fileName) throws IOException {
            String c = files.get(fileName);
            if (c == null) throw new IOException("no such seed file: " + fileName);
            return new ByteArrayInputStream(c.getBytes(StandardCharsets.UTF_8));
        }
    }

    private static final class AssetSource implements DatabaseSeeder.CatalogSource {
        @Override
        public InputStream open(String name) throws IOException {
            for (String path : new String[]{"src/main/assets/" + name, "app/src/main/assets/" + name}) {
                File f = new File(path);
                if (f.isFile()) return new FileInputStream(f);
            }
            throw new IOException("asset not found: " + name);
        }
    }

    /** CS minor (3.0) with two groups summing to 3.0, plus a group for an unknown program. */
    private static MapSource catalogue() {
        return new MapSource()
            .put(DatabaseSeeder.FILE_PROGRAMS,
                "programId,title,type,department,description,tags,totalCreditsRequired\n"
              + "MINOR_COMPUTER_SCIENCE,Computer Science Minor,MINOR,PCS,CS.,\"TECH,DATA\",3.0\n"
              + "OPT_DATA_ANALYTICS,Data Analytics Option,OPTION,DS,DA.,\"DATA,TECH\",5.0\n")
            .put(DatabaseSeeder.FILE_COURSES,
                "courseCode,title,credits\n"
              + "CP104,Intro Programming,0.5\nCP164,Data Structures I,0.5\nCP213,OOP,0.5\n"
              + "MA122,Linear Algebra,0.5\nDATA100,Data I,0.5\n")
            .put(DatabaseSeeder.FILE_PROGRAM_COURSES,
                "programId,courseCode,isRequired\nMINOR_COMPUTER_SCIENCE,CP104,1\n")
            .put(DatabaseSeeder.FILE_CAREER_OUTCOMES,
                "programId,jobTitle,industry\nMINOR_COMPUTER_SCIENCE,Developer,Tech\n")
            .put(DatabaseSeeder.FILE_REQUIREMENT_GROUPS,
                "programId,groupId,sortOrder,ruleType,creditsNeeded,subject,minLevel,maxLevel,label\n"
              + "MINOR_COMPUTER_SCIENCE,G0001,1,REQUIRED,0.50,,0,0,Introduction to Programming\n"
              + "MINOR_COMPUTER_SCIENCE,G0004,2,CREDITS_FROM_SUBJECT,2.50,CP,200,0,Senior CP credits,2\n"
              + "MINOR_GHOST,G9999,1,REQUIRED,0.50,,0,0,\"Ghost, with a comma\"\n")
            .put(DatabaseSeeder.FILE_REQUIREMENT_GROUP_COURSES,
                "groupId,courseCode\nG0001,CP104\nG9999,CP104\n");
    }

    @Before
    public void setUp() {
        programDao = mock(ProgramDao.class);
        courseDao = mock(CourseDao.class);
        analyticsDao = mock(AnalyticsDao.class);
        requirementDao = mock(RequirementDao.class);
    }

    @SuppressWarnings("unchecked")
    private List<RequirementGroup> capturedGroups() {
        ArgumentCaptor<List<RequirementGroup>> c = ArgumentCaptor.forClass(List.class);
        verify(requirementDao).insertGroups(c.capture());
        return c.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<RequirementGroupCourse> capturedRows() {
        ArgumentCaptor<List<RequirementGroupCourse>> c = ArgumentCaptor.forClass(List.class);
        verify(requirementDao).insertGroupCourses(c.capture());
        return c.getValue();
    }

    // ------------------------------------------------------------ full seed

    @Test
    public void seedAllParsesEveryColumnOfAGroup() {
        DatabaseSeeder.seedAll(programDao, courseDao, analyticsDao, requirementDao, catalogue());
        List<RequirementGroup> groups = capturedGroups();
        assertEquals(2, groups.size());   // the ghost program's group is dropped

        RequirementGroup senior = groups.get(1);
        assertEquals("G0004", senior.groupId);
        assertEquals("MINOR_COMPUTER_SCIENCE", senior.programId);
        assertEquals(2, senior.sortOrder);
        assertEquals(RequirementGroup.RULE_CREDITS_FROM_SUBJECT, senior.ruleType);
        assertEquals(2.5, senior.creditsNeeded, 1e-9);
        assertEquals("CP", senior.subject);
        assertEquals(200, senior.minLevel);
        assertEquals(0, senior.maxLevel);
        assertEquals("Senior CP credits", senior.label);
        assertEquals("optional year column", 2, senior.year);
        assertEquals("a row without the column is year 0", 0, groups.get(0).year);

        List<RequirementGroupCourse> rows = capturedRows();
        assertEquals("join rows of dropped groups are dropped too", 1, rows.size());
        assertEquals("G0001", rows.get(0).groupId);
        assertEquals("CP104", rows.get(0).courseCode);
    }

    @Test
    public void seedAllClearsRequirementsFirstAndInsertsThemAfterPrograms() {
        DatabaseSeeder.seedAll(programDao, courseDao, analyticsDao, requirementDao, catalogue());
        InOrder order = inOrder(requirementDao, programDao);
        order.verify(requirementDao).clearGroupCourses();
        order.verify(requirementDao).clearGroups();
        order.verify(programDao).clearAllPrograms();
        order.verify(programDao).insertPrograms(anyList());
        order.verify(requirementDao).insertGroups(anyList());
        order.verify(requirementDao).insertGroupCourses(anyList());
    }

    @Test
    public void aMissingRequirementFileLeavesTheDatabaseUntouched() {
        MapSource broken = catalogue();
        broken.files.remove(DatabaseSeeder.FILE_REQUIREMENT_GROUP_COURSES);
        try {
            DatabaseSeeder.seedAll(programDao, courseDao, analyticsDao, requirementDao, broken);
            fail("expected a failure for the missing requirement file");
        } catch (RuntimeException expected) {
            // parse-before-clear: nothing may have been deleted
        }
        verify(programDao, never()).clearAllPrograms();
        verify(courseDao, never()).clearAllCourseProgress();
        verify(requirementDao, never()).clearGroups();
    }

    @Test
    public void theCatalogueOnlySeedDoesNotNeedRequirementFiles() {
        MapSource noRequirements = catalogue();
        noRequirements.files.remove(DatabaseSeeder.FILE_REQUIREMENT_GROUPS);
        noRequirements.files.remove(DatabaseSeeder.FILE_REQUIREMENT_GROUP_COURSES);
        DatabaseSeeder.seed(programDao, courseDao, analyticsDao, noRequirements);
        verify(programDao).insertPrograms(anyList());
    }

    // ------------------------------------------------------------ upgrade top-up

    private void databaseHolds(String... programIds) {
        List<Program> rows = new java.util.ArrayList<>();
        for (String id : programIds) rows.add(new Program(id, id, "MINOR", "", "", "ARTS", 3.0, 0, 0, 0));
        org.mockito.Mockito.when(programDao.getAllProgramsSync()).thenReturn(rows);
    }

    @Test
    public void seedRequirementsOnlyLoadsGroupsForProgramsInTheDatabase() {
        // An older install holding a different catalogue: only CS overlaps with the CSV.
        databaseHolds("MINOR_COMPUTER_SCIENCE", "MINOR_DATA_ANALYTICS_OLD_DEMO");
        DatabaseSeeder.seedRequirements(programDao, courseDao, requirementDao, catalogue());
        List<RequirementGroup> groups = capturedGroups();
        assertEquals(2, groups.size());
        for (RequirementGroup g : groups) assertEquals("MINOR_COMPUTER_SCIENCE", g.programId);

        setUp();
        databaseHolds("SOMETHING_ELSE");
        DatabaseSeeder.seedRequirements(programDao, courseDao, requirementDao, catalogue());
        assertTrue("no FK-violating rows", capturedGroups().isEmpty());
        assertTrue(capturedRows().isEmpty());
    }

    @Test
    public void seedRequirementsKeepsTheStudentsProgressAndBookmarks() {
        databaseHolds("MINOR_COMPUTER_SCIENCE", "OPT_DATA_ANALYTICS");
        DatabaseSeeder.seedRequirements(programDao, courseDao, requirementDao, catalogue());

        verify(courseDao, never()).clearAllCourseProgress();
        verify(programDao, never()).clearAllBookmarks();
        verify(programDao, never()).clearAllPrograms();
        verify(courseDao, never()).clearAllCourses();
        verify(programDao, never()).insertPrograms(anyList());
        verify(courseDao, never()).insertCourses(anyList());   // REPLACE would cascade-delete progress

        verify(courseDao).insertCoursesIfAbsent(anyList());
        verify(programDao).updateTotalCredits("MINOR_COMPUTER_SCIENCE", 3.0);
        verify(programDao).updateTotalCredits("OPT_DATA_ANALYTICS", 5.0);
        verify(requirementDao).clearGroups();
        assertEquals(2, capturedGroups().size());
    }

    @Test
    public void seedRequirementsWithBrokenAssetsWritesNothing() {
        MapSource broken = catalogue();
        broken.files.remove(DatabaseSeeder.FILE_REQUIREMENT_GROUPS);
        try {
            DatabaseSeeder.seedRequirements(programDao, courseDao, requirementDao, broken);
            fail("expected a failure");
        } catch (RuntimeException expected) {
            // fine
        }
        verify(courseDao, never()).insertCoursesIfAbsent(anyList());
        verify(programDao, never()).updateTotalCredits(anyString(), anyDouble());
        verify(requirementDao, never()).clearGroups();
    }

    // ------------------------------------------------------------ course requirements

    @Test
    public void courseRequirementsAreReadByCodeAndBlankRowsDropped() throws IOException {
        MapSource source = new MapSource().put(DatabaseSeeder.FILE_COURSE_REQUIREMENTS,
                "courseCode,prerequisites,corequisites,exclusions\n"
              + "ST362,\"MA122 or MA123; and ST260 or (ST259 and one of ST230, ST231).\",,\n"
              + "ma200,One of (MA101 or MA103),,MA104 and MA201.\n"
              + "EN101,,,\n");
        Map<String, com.example.laurierpathway.data.model.CourseRequirements> map =
                DatabaseSeeder.readCourseRequirements(source);

        assertEquals(2, map.size());
        assertEquals("MA122 or MA123; and ST260 or (ST259 and one of ST230, ST231).",
                map.get("ST362").prerequisites);
        assertEquals("codes are upper-cased", "MA104 and MA201.", map.get("MA200").exclusions);
        assertTrue("a course with nothing listed is left out", !map.containsKey("EN101"));
    }

    // ------------------------------------------------------------ invariant

    @Test
    public void totalsCheckFlagsAProgramWhoseGroupsDoNotAddUp() {
        List<Program> programs = Arrays.asList(
                new Program("OK", "OK", "MINOR", "", "", "ARTS", 1.0, 0, 0, 0),
                new Program("BAD", "BAD", "MINOR", "", "", "ARTS", 3.0, 0, 0, 0),
                new Program("NONE", "NONE", "MINOR", "", "", "ARTS", 3.0, 0, 0, 0));
        List<RequirementGroup> groups = Arrays.asList(
                new RequirementGroup("G1", "OK", 1, "REQUIRED", 0.5, "", 0, 0, "a"),
                new RequirementGroup("G2", "OK", 2, "REQUIRED", 0.5, "", 0, 0, "b"),
                new RequirementGroup("G3", "BAD", 1, "REQUIRED", 0.5, "", 0, 0, "c"));
        List<String> problems = DatabaseSeeder.checkRequirementTotals(programs, groups);
        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("BAD"));
    }

    // ------------------------------------------------------------ the real assets

    @Test
    public void realRequirementAssetsLoadAndAddUp() {
        DatabaseSeeder.seedAll(programDao, courseDao, analyticsDao, requirementDao, new AssetSource());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Program>> pc = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertPrograms(pc.capture());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Course>> cc = ArgumentCaptor.forClass(List.class);
        verify(courseDao).insertCourses(cc.capture());

        List<Program> programs = pc.getValue();
        List<RequirementGroup> groups = capturedGroups();
        List<RequirementGroupCourse> rows = capturedRows();

        assertEquals(45 + 80, programs.size());   // minors/options/concentrations + honours majors
        assertEquals(2365, cc.getValue().size());
        assertEquals(1383, groups.size());
        assertEquals(1750, rows.size());
        assertEquals("every program's groups must sum to its total",
                0, DatabaseSeeder.checkRequirementTotals(programs, groups).size());

        Set<String> programIds = new HashSet<>();
        for (Program p : programs) programIds.add(p.programId);
        Set<String> groupIds = new HashSet<>();
        Set<String> rules = new HashSet<>(Arrays.asList(RequirementGroup.RULE_REQUIRED,
                RequirementGroup.RULE_ONE_OF, RequirementGroup.RULE_CREDITS_FROM_LIST,
                RequirementGroup.RULE_CREDITS_FROM_SUBJECT, RequirementGroup.RULE_ELECTIVE));
        for (RequirementGroup g : groups) {
            assertTrue("unknown program " + g.programId, programIds.contains(g.programId));
            assertTrue("duplicate group " + g.groupId, groupIds.add(g.groupId));
            assertTrue("unknown rule " + g.ruleType, rules.contains(g.ruleType));
            assertTrue("non-positive credits in " + g.groupId, g.creditsNeeded > 0);
            boolean listRule = !RequirementGroup.RULE_CREDITS_FROM_SUBJECT.equals(g.ruleType)
                    && !RequirementGroup.RULE_ELECTIVE.equals(g.ruleType);
            if (listRule) {
                assertTrue("no subject on list rules: " + g.groupId, g.subject.isEmpty());
            }
            if (RequirementGroup.RULE_CREDITS_FROM_SUBJECT.equals(g.ruleType)) {
                assertTrue("subject rules name a subject: " + g.groupId, !g.subject.isEmpty());
            }
            assertTrue("year is 0..4: " + g.groupId, g.year >= 0 && g.year <= 4);
        }
        for (RequirementGroupCourse r : rows) {
            assertTrue("join row for unknown group " + r.groupId, groupIds.contains(r.groupId));
        }

        // The real credit totals replaced the old 3.0 placeholders.
        for (Program p : programs) {
            if (p.programId.equals("OPT_DATA_ANALYTICS")) assertEquals(5.0, p.totalCreditsRequired, 1e-9);
            if (p.programId.equals("MINOR_UX")) assertEquals(3.5, p.totalCreditsRequired, 1e-9);
        }
    }
}
