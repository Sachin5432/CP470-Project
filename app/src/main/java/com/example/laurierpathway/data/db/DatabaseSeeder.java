package com.example.laurierpathway.data.db;

import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.CourseRequirements;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.ProgramNote;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.model.RequirementGroupCourse;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Loads the real Laurier catalogue into Room on first launch, and again whenever the admin
 * screen asks for a demo reset (Issue #2).
 *
 * <p><b>Where the data comes from.</b> Four CSV files in {@code app/src/main/assets/},
 * scraped from the Wilfrid Laurier 2026/2027 Undergraduate Academic Calendar:
 * 48 real minors, options and concentrations; 2,357 real courses across 67 subject codes;
 * 707 program-course links; 144 career outcomes. Hardcoding that in Java is not practical,
 * hence the asset files.
 *
 * <p><b>How it is wired.</b> Reading assets needs a {@code Context}, which this class
 * deliberately does not take - that would drag Android into the data layer and break the
 * JUnit tests. Instead {@link PathwaysApp} installs a {@link CatalogSource} at startup, and
 * the existing {@code seed(ProgramDao, CourseDao, AnalyticsDao)} signature is unchanged, so
 * existing callers compile unchanged. Tests install their own in-memory
 * source.
 *
 * <p><b>Failure behaviour.</b> Everything is parsed before anything is deleted, so a missing
 * or malformed asset leaves the existing database untouched rather than wiping it and
 * leaving the app empty.
 *
 * <p><b>Degree Path Planner data.</b> Two more files, {@code requirement_groups.csv} (156
 * rules across 44 programs) and {@code requirement_group_courses.csv} (446 explicit course
 * links), scraped from the same calendar. {@link #seedAll} loads them with everything else;
 * {@link #seedRequirements} loads only them, for an install upgraded from database v1 where
 * the student's progress must survive.
 */
public final class DatabaseSeeder {

    /** Supplies the seed CSV files by name. Implemented over assets at runtime. */
    public interface CatalogSource {
        /** Opens a seed file, e.g. "programs.csv". Must not return null. */
        InputStream open(String fileName) throws IOException;
    }

    public static final String FILE_PROGRAMS        = "programs.csv";
    public static final String FILE_COURSES         = "courses.csv";
    public static final String FILE_PROGRAM_COURSES = "program_courses.csv";
    public static final String FILE_CAREER_OUTCOMES = "career_outcomes.csv";
    public static final String FILE_REQUIREMENT_GROUPS        = "requirement_groups.csv";
    public static final String FILE_REQUIREMENT_GROUP_COURSES = "requirement_group_courses.csv";
    /** Prerequisites / co-requisites / exclusions per course. Read-only, never stored in Room. */
    public static final String FILE_COURSE_REQUIREMENTS = "course_requirements.csv";
    /** Calendar lines for each program the planner could not turn into rules. Read-only. */
    public static final String FILE_PROGRAM_NOTES = "program_notes.csv";

    private static final Logger LOG = Logger.getLogger(DatabaseSeeder.class.getName());

    /** Courses the demo student starts with already completed. */
    public static final List<String> DEMO_COMPLETED_COURSES =
            Arrays.asList("CP104", "CP164", "MA122");

    /** Program the demo student starts with bookmarked. */
    public static final String DEMO_BOOKMARK = "OPT_DATA_ANALYTICS";

    private static volatile CatalogSource catalogSource;

    private DatabaseSeeder() {}

    /** Installs the source the seeder reads from. Called once from PathwaysApp. */
    public static void setCatalogSource(CatalogSource source) {
        catalogSource = source;
    }

    /** The installed source, or null. */
    public static CatalogSource getCatalogSource() {
        return catalogSource;
    }

    // ------------------------------------------------------------ entry points

    public static void seed(AppDatabase db) {
        seedAll(db.programDao(), db.courseDao(), db.analyticsDao(), db.requirementDao());
    }

    /**
     * Seeds the catalogue <i>and</i> the planner requirements from the installed
     * {@link CatalogSource}. This is what the repository calls.
     */
    public static void seedAll(ProgramDao programDao, CourseDao courseDao,
                               AnalyticsDao analyticsDao, RequirementDao requirementDao) {
        seedAll(programDao, courseDao, analyticsDao, requirementDao, requireSource());
    }

    private static CatalogSource requireSource() {
        CatalogSource source = catalogSource;
        if (source == null) {
            throw new IllegalStateException(
                    "No CatalogSource installed. PathwaysApp.onCreate() should call "
                  + "DatabaseSeeder.setCatalogSource(...) before the repository is built.");
        }
        return source;
    }

    /**
     * Seeds using the installed {@link CatalogSource}. Signature kept exactly as it was so
     * existing callers compile unchanged.
     *
     * @throws IllegalStateException if no catalog source has been installed
     * @throws RuntimeException      if a seed file cannot be read or parsed
     */
    public static void seed(ProgramDao programDao, CourseDao courseDao, AnalyticsDao analyticsDao) {
        seed(programDao, courseDao, analyticsDao, requireSource());
    }

    /**
     * Seeds the catalogue only (no planner requirements) from an explicit source. Kept for
     * existing callers; {@link #seedAll} is the full version.
     */
    public static void seed(ProgramDao programDao,
                            CourseDao courseDao,
                            AnalyticsDao analyticsDao,
                            CatalogSource source) {
        seedAll(programDao, courseDao, analyticsDao, null, source);
    }

    /**
     * Seeds from an explicit source. When {@code requirementDao} is null the planner
     * requirement files are neither read nor written.
     */
    public static void seedAll(ProgramDao programDao,
                               CourseDao courseDao,
                               AnalyticsDao analyticsDao,
                               RequirementDao requirementDao,
                               CatalogSource source) {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }

        // ---- 1. Parse everything first. Nothing is deleted until this all succeeds.
        final List<Program> programs;
        final List<Course> courses;
        final List<ProgramCourseCrossRef> crossRefs;
        final List<CareerOutcome> careerOutcomes;
        List<RequirementGroup> groups = new ArrayList<>();
        List<RequirementGroupCourse> groupCourses = new ArrayList<>();
        try {
            programs       = readPrograms(source);
            courses        = readCourses(source);
            crossRefs      = readCrossRefs(source);
            careerOutcomes = readCareerOutcomes(source);
            if (requirementDao != null) {
                groups       = readRequirementGroups(source);
                groupCourses = readRequirementGroupCourses(source);
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not read the Laurier catalogue from assets", e);
        }

        if (programs.isEmpty() || courses.isEmpty()) {
            throw new RuntimeException("Catalogue parsed but was empty: "
                    + programs.size() + " programs, " + courses.size() + " courses");
        }

        if (requirementDao != null) {
            groups = keepGroupsForKnownPrograms(programs, groups);
            warnOnTotalMismatch(programs, groups);
        }

        // ---- 2. Clear, then insert in foreign-key-safe order.
        if (requirementDao != null) {
            requirementDao.clearGroupCourses();
            requirementDao.clearGroups();
        }
        programDao.clearAllBookmarks();
        courseDao.clearAllCourseProgress();
        programDao.clearAllCareerOutcomes();
        programDao.clearAllCrossRefs();
        programDao.clearAllPrograms();
        courseDao.clearAllCourses();

        programDao.insertPrograms(programs);
        courseDao.insertCourses(courses);
        programDao.insertCrossRefs(crossRefs);
        programDao.insertCareerOutcomes(careerOutcomes);
        if (requirementDao != null) {
            requirementDao.insertGroups(groups);
            requirementDao.insertGroupCourses(keepCoursesForKnownGroups(groups, groupCourses));
        }

        // ---- 3. Demo student state, so no screen is ever blank in the walkthrough.
        long now = System.currentTimeMillis();

        List<StudentCourseProgress> progress = new ArrayList<>();
        for (String code : DEMO_COMPLETED_COURSES) {
            StudentCourseProgress p = new StudentCourseProgress();
            p.courseCode = code;
            p.isCompleted = true;
            p.updatedAt = now;
            progress.add(p);
        }
        courseDao.insertCourseProgressList(progress);

        for (Program p : programs) {
            if (DEMO_BOOKMARK.equals(p.programId)) {
                StudentBookmark bookmark = new StudentBookmark();
                bookmark.programId = p.programId;
                bookmark.bookmarkedAt = now;
                programDao.insertBookmark(bookmark);
                break;
            }
        }
    }

    /**
     * Loads <b>only</b> the planner requirements, plus the courses and credit totals they
     * depend on, into a database that already holds the catalogue. Non-destructive: student
     * progress, bookmarks and analytics counters are untouched.
     *
     * <ul>
     *   <li>courses missing from the database are inserted (existing rows are never
     *       replaced, since a replace would cascade-delete the student's progress);</li>
     *   <li>each program's {@code totalCreditsRequired} is updated in place;</li>
     *   <li>the requirement tables are cleared and reloaded.</li>
     * </ul>
     *
     * <p>Used after the v1 to v2 database migration, which creates the requirement tables
     * empty.
     */
    public static void seedRequirements(ProgramDao programDao, CourseDao courseDao,
                                        RequirementDao requirementDao, CatalogSource source) {
        if (source == null) throw new IllegalArgumentException("source must not be null");
        if (requirementDao == null) throw new IllegalArgumentException("requirementDao must not be null");

        final List<Program> programs;
        final List<Course> courses;
        final List<ProgramCourseCrossRef> crossRefs;
        List<RequirementGroup> groups;
        final List<RequirementGroupCourse> groupCourses;
        try {
            programs     = readPrograms(source);
            courses      = readCourses(source);
            crossRefs    = readCrossRefs(source);
            groups       = readRequirementGroups(source);
            groupCourses = readRequirementGroupCourses(source);
        } catch (IOException e) {
            throw new RuntimeException("Could not read the planner requirements from assets", e);
        }
        if (groups.isEmpty()) {
            throw new RuntimeException("Requirement groups parsed but were empty");
        }
        warnOnTotalMismatch(programs, groups);

        // Catalogue additions first (courses, then programs such as the honours majors, then
        // their course links), all insert-if-absent so nothing the student has is replaced.
        courseDao.insertCoursesIfAbsent(courses);
        programDao.insertProgramsIfAbsent(programs);
        programDao.insertCrossRefsIfAbsent(crossRefs);

        // Filter against the programs actually in the database, not the CSV: the foreign key
        // checks the table, and a device holding an older catalogue may differ.
        List<Program> inDatabase = programDao.getAllProgramsSync();
        groups = keepGroupsForKnownPrograms(
                inDatabase == null ? new ArrayList<Program>() : inDatabase, groups);

        for (Program p : programs) {
            programDao.updateTotalCredits(p.programId, p.totalCreditsRequired);
        }
        requirementDao.clearGroupCourses();
        requirementDao.clearGroups();
        requirementDao.insertGroups(groups);
        requirementDao.insertGroupCourses(keepCoursesForKnownGroups(groups, groupCourses));
    }

    // ------------------------------------------------------------ requirement checks

    /**
     * The seeder invariant from the planner spec: for every program that has requirement
     * groups, the groups' {@code creditsNeeded} must add up to the program's
     * {@code totalCreditsRequired}. A mismatch means a progress bar that can never reach
     * 100% (or reaches it early), so it is reported loudly.
     *
     * @return one message per program that violates it; empty when all is well
     */
    public static List<String> checkRequirementTotals(List<Program> programs,
                                                      List<RequirementGroup> groups) {
        Map<String, Double> sum = new LinkedHashMap<>();
        if (groups != null) {
            for (RequirementGroup g : groups) {
                Double s = sum.get(g.programId);
                sum.put(g.programId, (s == null ? 0.0 : s) + g.creditsNeeded);
            }
        }
        List<String> problems = new ArrayList<>();
        if (programs == null) return problems;
        for (Program p : programs) {
            Double s = sum.get(p.programId);
            if (s != null && Math.abs(s - p.totalCreditsRequired) > 0.001) {
                problems.add(String.format(Locale.US,
                        "requirement groups for %s sum to %.2f but the program total is %.2f",
                        p.programId, s, p.totalCreditsRequired));
            }
        }
        return problems;
    }

    private static void warnOnTotalMismatch(List<Program> programs, List<RequirementGroup> groups) {
        for (String problem : checkRequirementTotals(programs, groups)) {
            LOG.warning(problem);
        }
    }

    /** Drops (and reports) groups whose program is not in the catalogue - FK safety. */
    private static List<RequirementGroup> keepGroupsForKnownPrograms(List<Program> programs,
                                                                     List<RequirementGroup> groups) {
        Set<String> ids = new HashSet<>();
        for (Program p : programs) ids.add(p.programId);
        List<RequirementGroup> kept = new ArrayList<>();
        for (RequirementGroup g : groups) {
            if (ids.contains(g.programId)) kept.add(g);
            else LOG.warning("requirement group " + g.groupId + " names unknown program " + g.programId);
        }
        return kept;
    }

    /** Drops join rows whose group was not loaded - FK safety. */
    private static List<RequirementGroupCourse> keepCoursesForKnownGroups(
            List<RequirementGroup> groups, List<RequirementGroupCourse> rows) {
        Set<String> ids = new HashSet<>();
        for (RequirementGroup g : groups) ids.add(g.groupId);
        List<RequirementGroupCourse> kept = new ArrayList<>();
        for (RequirementGroupCourse r : rows) {
            if (ids.contains(r.groupId)) kept.add(r);
        }
        return kept;
    }

    // ------------------------------------------------------------ parsing

    private static List<Program> readPrograms(CatalogSource source) throws IOException {
        // programId,title,type,department,description,tags,totalCreditsRequired
        List<Program> out = new ArrayList<>();
        for (List<String> row : CsvReader.readRows(source.open(FILE_PROGRAMS))) {
            String programId = CsvReader.field(row, 0);
            if (programId.isEmpty()) continue;

            Program p = new Program();
            p.programId            = programId;
            p.title                = CsvReader.field(row, 1);
            p.type                 = CsvReader.field(row, 2);
            p.department           = CsvReader.field(row, 3);
            p.description          = CsvReader.field(row, 4);
            p.tags                 = CsvReader.field(row, 5);
            p.totalCreditsRequired = CsvReader.toDouble(CsvReader.field(row, 6), 3.0);

            // Baseline analytics counters. Derived from the id so every grader's dashboard
            // looks identical, which a random seed would not guarantee.
            int h = Math.abs(programId.hashCode());
            p.viewCount      = 20 + (h % 80);
            p.recommendCount = 5  + (h % 40);
            p.bookmarkCount  = 2  + (h % 25);

            out.add(p);
        }
        return out;
    }

    private static List<Course> readCourses(CatalogSource source) throws IOException {
        // courseCode,title,credits
        List<Course> out = new ArrayList<>();
        for (List<String> row : CsvReader.readRows(source.open(FILE_COURSES))) {
            String code = CsvReader.field(row, 0);
            if (code.isEmpty()) continue;

            Course c = new Course();
            c.courseCode = code;
            c.title      = CsvReader.field(row, 1);
            c.credits    = CsvReader.toDouble(CsvReader.field(row, 2), 0.5);
            out.add(c);
        }
        return out;
    }

    private static List<ProgramCourseCrossRef> readCrossRefs(CatalogSource source) throws IOException {
        // programId,courseCode,isRequired
        List<ProgramCourseCrossRef> out = new ArrayList<>();
        for (List<String> row : CsvReader.readRows(source.open(FILE_PROGRAM_COURSES))) {
            String programId = CsvReader.field(row, 0);
            String code      = CsvReader.field(row, 1);
            if (programId.isEmpty() || code.isEmpty()) continue;

            ProgramCourseCrossRef x = new ProgramCourseCrossRef();
            x.programId  = programId;
            x.courseCode = code;
            x.isRequired = CsvReader.toBoolean(CsvReader.field(row, 2));
            out.add(x);
        }
        return out;
    }

    private static List<CareerOutcome> readCareerOutcomes(CatalogSource source) throws IOException {
        // programId,jobTitle,industry
        List<CareerOutcome> out = new ArrayList<>();
        for (List<String> row : CsvReader.readRows(source.open(FILE_CAREER_OUTCOMES))) {
            String programId = CsvReader.field(row, 0);
            if (programId.isEmpty()) continue;

            CareerOutcome o = new CareerOutcome();
            o.programId = programId;
            o.jobTitle  = CsvReader.field(row, 1);
            o.industry  = CsvReader.field(row, 2);
            out.add(o);
        }
        return out;
    }

    private static List<RequirementGroup> readRequirementGroups(CatalogSource source) throws IOException {
        // programId,groupId,sortOrder,ruleType,creditsNeeded,subject,minLevel,maxLevel,label
        List<RequirementGroup> out = new ArrayList<>();
        for (List<String> row : CsvReader.readRows(source.open(FILE_REQUIREMENT_GROUPS))) {
            String programId = CsvReader.field(row, 0);
            String groupId   = CsvReader.field(row, 1);
            if (programId.isEmpty() || groupId.isEmpty()) continue;
            out.add(new RequirementGroup(
                    groupId,
                    programId,
                    (int) CsvReader.toDouble(CsvReader.field(row, 2), 0),
                    CsvReader.field(row, 3),
                    CsvReader.toDouble(CsvReader.field(row, 4), 0),
                    CsvReader.field(row, 5),
                    (int) CsvReader.toDouble(CsvReader.field(row, 6), 0),
                    (int) CsvReader.toDouble(CsvReader.field(row, 7), 0),
                    CsvReader.field(row, 8),
                    (int) CsvReader.toDouble(CsvReader.field(row, 9), 0)));
        }
        return out;
    }

    /**
     * Reads {@code course_requirements.csv} into a map keyed by course code. Courses the
     * calendar lists no requirements for are left out.
     */
    public static Map<String, CourseRequirements> readCourseRequirements(CatalogSource source)
            throws IOException {
        // courseCode,prerequisites,corequisites,exclusions
        Map<String, CourseRequirements> out = new LinkedHashMap<>();
        for (List<String> row : CsvReader.readRows(source.open(FILE_COURSE_REQUIREMENTS))) {
            String code = CsvReader.field(row, 0).toUpperCase(Locale.US);
            if (code.isEmpty()) continue;
            CourseRequirements r = new CourseRequirements(code, CsvReader.field(row, 1),
                    CsvReader.field(row, 2), CsvReader.field(row, 3));
            if (!r.isEmpty()) out.put(code, r);
        }
        return out;
    }

    /** Reads {@code program_notes.csv}: programId to its notes, in calendar order. */
    public static Map<String, List<ProgramNote>> readProgramNotes(CatalogSource source)
            throws IOException {
        // programId,sortOrder,year,note
        Map<String, List<ProgramNote>> out = new LinkedHashMap<>();
        for (List<String> row : CsvReader.readRows(source.open(FILE_PROGRAM_NOTES))) {
            String programId = CsvReader.field(row, 0);
            String text = CsvReader.field(row, 3);
            if (programId.isEmpty() || text.isEmpty()) continue;
            List<ProgramNote> list = out.get(programId);
            if (list == null) {
                list = new ArrayList<>();
                out.put(programId, list);
            }
            list.add(new ProgramNote((int) CsvReader.toDouble(CsvReader.field(row, 2), 0), text));
        }
        return out;
    }

    private static List<RequirementGroupCourse> readRequirementGroupCourses(CatalogSource source)
            throws IOException {
        // groupId,courseCode
        List<RequirementGroupCourse> out = new ArrayList<>();
        for (List<String> row : CsvReader.readRows(source.open(FILE_REQUIREMENT_GROUP_COURSES))) {
            String groupId = CsvReader.field(row, 0);
            String code    = CsvReader.field(row, 1);
            if (groupId.isEmpty() || code.isEmpty()) continue;
            out.add(new RequirementGroupCourse(groupId, code));
        }
        return out;
    }
}
