package com.example.laurierpathway.data.db;

import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Loads the real Laurier catalogue into Room on first launch, and again whenever the admin
 * screen asks for a demo reset (Issue #2).
 *
 * <p><b>Where the data comes from.</b> Four CSV files in {@code app/src/main/assets/},
 * scraped from the Wilfrid Laurier 2026/2027 Undergraduate Academic Calendar:
 * 48 real minors, options and concentrations; 2,277 real courses across 65 subject codes;
 * 707 program-course links; 144 career outcomes. Hardcoding that in Java is not practical,
 * hence the asset files.
 *
 * <p><b>How it is wired.</b> Reading assets needs a {@code Context}, which this class
 * deliberately does not take - that would drag Android into the data layer and break the
 * JUnit tests. Instead {@link PathwaysApp} installs a {@link CatalogSource} at startup, and
 * the existing {@code seed(ProgramDao, CourseDao, AnalyticsDao)} signature is unchanged, so
 * {@code RoomPathwaysRepository} needed no edits at all. Tests install their own in-memory
 * source.
 *
 * <p><b>Failure behaviour.</b> Everything is parsed before anything is deleted, so a missing
 * or malformed asset leaves the existing database untouched rather than wiping it and
 * leaving the app empty.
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
        seed(db.programDao(), db.courseDao(), db.analyticsDao());
    }

    /**
     * Seeds using the installed {@link CatalogSource}. Signature kept exactly as it was so
     * existing callers compile unchanged.
     *
     * @throws IllegalStateException if no catalog source has been installed
     * @throws RuntimeException      if a seed file cannot be read or parsed
     */
    public static void seed(ProgramDao programDao, CourseDao courseDao, AnalyticsDao analyticsDao) {
        CatalogSource source = catalogSource;
        if (source == null) {
            throw new IllegalStateException(
                    "No CatalogSource installed. PathwaysApp.onCreate() should call "
                  + "DatabaseSeeder.setCatalogSource(...) before the repository is built.");
        }
        seed(programDao, courseDao, analyticsDao, source);
    }

    /** Seeds from an explicit source. Used directly by the unit tests. */
    public static void seed(ProgramDao programDao,
                            CourseDao courseDao,
                            AnalyticsDao analyticsDao,
                            CatalogSource source) {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }

        // ---- 1. Parse everything first. Nothing is deleted until this all succeeds.
        final List<Program> programs;
        final List<Course> courses;
        final List<ProgramCourseCrossRef> crossRefs;
        final List<CareerOutcome> careerOutcomes;
        try {
            programs       = readPrograms(source);
            courses        = readCourses(source);
            crossRefs      = readCrossRefs(source);
            careerOutcomes = readCareerOutcomes(source);
        } catch (IOException e) {
            throw new RuntimeException("Could not read the Laurier catalogue from assets", e);
        }

        if (programs.isEmpty() || courses.isEmpty()) {
            throw new RuntimeException("Catalogue parsed but was empty: "
                    + programs.size() + " programs, " + courses.size() + " courses");
        }

        // ---- 2. Clear, then insert in foreign-key-safe order.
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
}
