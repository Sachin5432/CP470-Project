package com.example.laurierpathway.data.db;

import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.CourseRequirements;
import com.example.laurierpathway.data.model.FacultyEnrollment;
import com.example.laurierpathway.data.model.MinorPairing;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.ProgramEnrollment;
import com.example.laurierpathway.data.model.ProgramNote;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.model.RequirementGroupCourse;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;
import com.example.laurierpathway.data.model.SubjectRegistration;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;

/**
 * Fills the database with the Laurier catalogue the first time the app runs,
 * and again when an admin presses Reset Demo Data.
 *
 * The data comes from CSV files in app/src/main/assets/, taken from the
 * Wilfrid Laurier 2026/2027 Undergraduate Academic Calendar.
 *
 * Reading files from assets needs an Android Context. To keep this class plain Java
 * (so it can be tested with JUnit), PathwaysApp gives it a CatalogSource when the app
 * starts. The tests give it their own CatalogSource with small sample files.
 *
 * Every file is read before anything is deleted. If a file is missing or broken,
 * the old data stays in place instead of the app ending up empty.
 */
public final class DatabaseSeeder {

    /** Opens a CSV file by name. The app reads from assets, the tests from memory. */
    public interface CatalogSource {
        InputStream open(String fileName) throws IOException;
    }

    public static final String FILE_PROGRAMS = "programs.csv";
    public static final String FILE_COURSES = "courses.csv";
    public static final String FILE_PROGRAM_COURSES = "program_courses.csv";
    public static final String FILE_CAREER_OUTCOMES = "career_outcomes.csv";
    public static final String FILE_REQUIREMENT_GROUPS = "requirement_groups.csv";
    public static final String FILE_REQUIREMENT_GROUP_COURSES = "requirement_group_courses.csv";
    /** Prerequisites, corequisites and exclusions. Read when needed, not stored in the database. */
    public static final String FILE_COURSE_REQUIREMENTS = "course_requirements.csv";
    /** Extra notes for each program. Read when needed, not stored in the database. */
    public static final String FILE_PROGRAM_NOTES = "program_notes.csv";

    // Enrollment numbers from Laurier's Registrar's Report, made by tools/build_enrollment_data.py
    public static final String FILE_ENROLLMENT_FACULTY = "enrollment_faculty.csv";
    public static final String FILE_ENROLLMENT_PROGRAMS = "enrollment_programs.csv";
    public static final String FILE_ENROLLMENT_PAIRINGS = "enrollment_minor_pairings.csv";
    public static final String FILE_ENROLLMENT_SUBJECTS = "enrollment_subjects.csv";

    /** The term the enrollment numbers are from. */
    public static final String ENROLLMENT_TERM = "Fall 2026";

    private static final Logger LOG = Logger.getLogger(DatabaseSeeder.class.getName());

    /** The courses the demo student has already completed. */
    public static final List<String> DEMO_COMPLETED_COURSES =
            Arrays.asList("CP104", "CP164", "MA122");

    /** The program the demo student has bookmarked. */
    public static final String DEMO_BOOKMARK = "OPT_DATA_ANALYTICS";

    /** Where the CSV files are read from. Set by PathwaysApp when the app starts. */
    private static volatile CatalogSource catalogSource;

    private DatabaseSeeder() {
        // Only static methods, so no objects are needed.
    }

    public static void setCatalogSource(CatalogSource source) {
        catalogSource = source;
    }

    public static CatalogSource getCatalogSource() {
        return catalogSource;
    }

    /** Returns the catalog source, or throws an exception if none has been set. */
    private static CatalogSource requireSource() {
        if (catalogSource == null) {
            throw new IllegalStateException(
                    "No CatalogSource set. PathwaysApp.onCreate() should call "
                  + "DatabaseSeeder.setCatalogSource(...) first.");
        }
        return catalogSource;
    }

    // Ways to start seeding

    /** Loads everything into a database. */
    public static void seed(AppDatabase db) {
        seedAll(db.programDao(), db.courseDao(), db.analyticsDao(), db.requirementDao());
    }

    /** Loads everything (catalogue and planner requirements). Used by the repository. */
    public static void seedAll(ProgramDao programDao, CourseDao courseDao,
                               AnalyticsDao analyticsDao, RequirementDao requirementDao) {
        seedAll(programDao, courseDao, analyticsDao, requirementDao, requireSource());
    }

    /** Loads the catalogue only, without the planner requirements. */
    public static void seed(ProgramDao programDao, CourseDao courseDao, AnalyticsDao analyticsDao) {
        seed(programDao, courseDao, analyticsDao, requireSource());
    }

    /** Loads the catalogue only, from the given source. */
    public static void seed(ProgramDao programDao,
                            CourseDao courseDao,
                            AnalyticsDao analyticsDao,
                            CatalogSource source) {
        seedAll(programDao, courseDao, analyticsDao, null, source);
    }

    // Full load

    /**
     * Deletes the old data and loads everything from the CSV files.
     * If requirementDao is null, the planner requirement files are skipped.
     */
    public static void seedAll(ProgramDao programDao,
                               CourseDao courseDao,
                               AnalyticsDao analyticsDao,
                               RequirementDao requirementDao,
                               CatalogSource source) {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }
        boolean withRequirements = requirementDao != null;

        // Step 1: read every file first. Nothing is deleted until this works.
        List<Program> programs;
        List<Course> courses;
        List<ProgramCourseCrossRef> crossRefs;
        List<CareerOutcome> careerOutcomes;
        List<RequirementGroup> groups = new ArrayList<>();
        List<RequirementGroupCourse> groupCourses = new ArrayList<>();
        try {
            programs = readPrograms(source);
            courses = readCourses(source);
            crossRefs = readCrossRefs(source);
            careerOutcomes = readCareerOutcomes(source);
            if (withRequirements) {
                groups = readRequirementGroups(source);
                groupCourses = readRequirementGroupCourses(source);
            }
        } catch (IOException e) {
            throw new RuntimeException("Could not read the Laurier catalogue from assets", e);
        }

        if (programs.isEmpty() || courses.isEmpty()) {
            throw new RuntimeException("Catalogue was empty: "
                    + programs.size() + " programs, " + courses.size() + " courses");
        }

        if (withRequirements) {
            groups = keepGroupsForKnownPrograms(programs, groups);
            warnIfTotalsDoNotMatch(programs, groups);
        }

        // Step 2: delete the old data. Child tables are cleared before the tables they point to.
        if (withRequirements) {
            requirementDao.clearGroupCourses();
            requirementDao.clearGroups();
        }
        programDao.clearAllBookmarks();
        courseDao.clearAllCourseProgress();
        programDao.clearAllCareerOutcomes();
        programDao.clearAllCrossRefs();
        programDao.clearAllPrograms();
        courseDao.clearAllCourses();

        // Step 3: insert the new data. Parent tables go in before the tables that point to them.
        programDao.insertPrograms(programs);
        courseDao.insertCourses(courses);
        programDao.insertCrossRefs(crossRefs);
        programDao.insertCareerOutcomes(careerOutcomes);
        if (withRequirements) {
            requirementDao.insertGroups(groups);
            requirementDao.insertGroupCourses(keepCoursesForKnownGroups(groups, groupCourses));
        }

        // Step 4: give the demo student some completed courses and a bookmark,
        // so no screen is empty during a demo.
        addDemoStudent(programDao, courseDao, programs);
    }

    /** Adds the demo student's completed courses and bookmark. */
    private static void addDemoStudent(ProgramDao programDao, CourseDao courseDao,
                                       List<Program> programs) {
        long now = System.currentTimeMillis();

        List<StudentCourseProgress> progressList = new ArrayList<>();
        for (String code : DEMO_COMPLETED_COURSES) {
            StudentCourseProgress progress = new StudentCourseProgress();
            progress.courseCode = code;
            progress.isCompleted = true;
            progress.updatedAt = now;
            progressList.add(progress);
        }
        courseDao.insertCourseProgressList(progressList);

        for (Program program : programs) {
            if (program.programId.equals(DEMO_BOOKMARK)) {
                StudentBookmark bookmark = new StudentBookmark();
                bookmark.programId = program.programId;
                bookmark.bookmarkedAt = now;
                programDao.insertBookmark(bookmark);
                break;
            }
        }
    }

    // Requirements only

    /**
     * Loads only the planner requirements into a database that already has the catalogue.
     * Nothing the student has done is deleted:
     *   new courses and programs are added, existing ones are left alone,
     *   each program's total credits is updated,
     *   the requirement tables are cleared and loaded again.
     *
     * Used after a database upgrade that added empty requirement tables.
     */
    public static void seedRequirements(ProgramDao programDao, CourseDao courseDao,
                                        RequirementDao requirementDao, CatalogSource source) {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }
        if (requirementDao == null) {
            throw new IllegalArgumentException("requirementDao must not be null");
        }

        List<Program> programs;
        List<Course> courses;
        List<ProgramCourseCrossRef> crossRefs;
        List<RequirementGroup> groups;
        List<RequirementGroupCourse> groupCourses;
        try {
            programs = readPrograms(source);
            courses = readCourses(source);
            crossRefs = readCrossRefs(source);
            groups = readRequirementGroups(source);
            groupCourses = readRequirementGroupCourses(source);
        } catch (IOException e) {
            throw new RuntimeException("Could not read the planner requirements from assets", e);
        }
        if (groups.isEmpty()) {
            throw new RuntimeException("Requirement groups file was empty");
        }
        warnIfTotalsDoNotMatch(programs, groups);

        // Add anything new. "IfAbsent" means existing rows are not replaced, because
        // replacing a course would also delete the student's progress on it.
        courseDao.insertCoursesIfAbsent(courses);
        programDao.insertProgramsIfAbsent(programs);
        programDao.insertCrossRefsIfAbsent(crossRefs);

        // Only keep groups whose program really is in the database.
        List<Program> programsInDatabase = programDao.getAllProgramsSync();
        if (programsInDatabase == null) {
            programsInDatabase = new ArrayList<>();
        }
        groups = keepGroupsForKnownPrograms(programsInDatabase, groups);

        for (Program program : programs) {
            programDao.updateTotalCredits(program.programId, program.totalCreditsRequired);
        }
        requirementDao.clearGroupCourses();
        requirementDao.clearGroups();
        requirementDao.insertGroups(groups);
        requirementDao.insertGroupCourses(keepCoursesForKnownGroups(groups, groupCourses));
    }

    // Enrollment numbers

    /**
     * Loads the four enrollment files into their tables. Every file is read first,
     * then the old numbers are replaced. Student data is not touched.
     */
    public static void seedEnrollment(EnrollmentDao enrollmentDao, CatalogSource source) {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }

        List<FacultyEnrollment> faculties;
        List<ProgramEnrollment> programs;
        List<MinorPairing> pairings;
        List<SubjectRegistration> subjects;
        try {
            faculties = readFacultyEnrollment(source);
            programs = readProgramEnrollment(source);
            pairings = readMinorPairings(source);
            subjects = readSubjectRegistrations(source);
        } catch (IOException e) {
            throw new RuntimeException("Could not read the enrollment files from assets", e);
        }

        enrollmentDao.clearFaculties();
        enrollmentDao.clearPrograms();
        enrollmentDao.clearPairings();
        enrollmentDao.clearSubjects();

        enrollmentDao.insertFaculties(faculties);
        enrollmentDao.insertPrograms(programs);
        enrollmentDao.insertPairings(pairings);
        enrollmentDao.insertSubjects(subjects);
    }

    public static List<FacultyEnrollment> readFacultyEnrollment(CatalogSource source) throws IOException {
        // Columns: faculty, undergradFullTime, undergradPartTime, undergradTotal, graduateTotal, total
        List<FacultyEnrollment> faculties = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_ENROLLMENT_FACULTY));

        for (List<String> row : rows) {
            String name = CsvReader.field(row, 0);
            if (name.isEmpty()) {
                continue;
            }
            FacultyEnrollment faculty = new FacultyEnrollment();
            faculty.faculty = name;
            faculty.undergradFullTime = toInt(CsvReader.field(row, 1));
            faculty.undergradPartTime = toInt(CsvReader.field(row, 2));
            faculty.undergradTotal = toInt(CsvReader.field(row, 3));
            faculty.graduateTotal = toInt(CsvReader.field(row, 4));
            faculty.total = toInt(CsvReader.field(row, 5));
            faculties.add(faculty);
        }
        return faculties;
    }

    public static List<ProgramEnrollment> readProgramEnrollment(CatalogSource source) throws IOException {
        // Columns: programId, students, newStudents
        List<ProgramEnrollment> programs = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_ENROLLMENT_PROGRAMS));

        for (List<String> row : rows) {
            String programId = CsvReader.field(row, 0);
            if (programId.isEmpty()) {
                continue;
            }
            ProgramEnrollment program = new ProgramEnrollment();
            program.programId = programId;
            program.students = toInt(CsvReader.field(row, 1));
            program.newStudents = toInt(CsvReader.field(row, 2));
            programs.add(program);
        }
        return programs;
    }

    public static List<MinorPairing> readMinorPairings(CatalogSource source) throws IOException {
        // Columns: majorId, minorId, students
        List<MinorPairing> pairings = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_ENROLLMENT_PAIRINGS));

        for (List<String> row : rows) {
            String majorId = CsvReader.field(row, 0);
            String minorId = CsvReader.field(row, 1);
            if (majorId.isEmpty() || minorId.isEmpty()) {
                continue;
            }
            MinorPairing pairing = new MinorPairing();
            pairing.majorId = majorId;
            pairing.minorId = minorId;
            pairing.students = toInt(CsvReader.field(row, 2));
            pairings.add(pairing);
        }
        return pairings;
    }

    public static List<SubjectRegistration> readSubjectRegistrations(CatalogSource source) throws IOException {
        // Columns: subject, registrations
        List<SubjectRegistration> subjects = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_ENROLLMENT_SUBJECTS));

        for (List<String> row : rows) {
            String code = CsvReader.field(row, 0);
            if (code.isEmpty()) {
                continue;
            }
            SubjectRegistration subject = new SubjectRegistration();
            subject.subject = code;
            subject.registrations = toInt(CsvReader.field(row, 1));
            subjects.add(subject);
        }
        return subjects;
    }

    // Checks

    /**
     * For every program, the credits of its requirement groups should add up to the
     * program's total. If they do not, the progress bar could never reach 100%.
     *
     * @return one message for each program where the numbers do not match
     */
    public static List<String> checkRequirementTotals(List<Program> programs,
                                                      List<RequirementGroup> groups) {
        // Add up the group credits for each program.
        Map<String, Double> groupTotals = new HashMap<>();
        if (groups != null) {
            for (RequirementGroup group : groups) {
                double total = 0.0;
                if (groupTotals.containsKey(group.programId)) {
                    total = groupTotals.get(group.programId);
                }
                groupTotals.put(group.programId, total + group.creditsNeeded);
            }
        }

        List<String> problems = new ArrayList<>();
        if (programs == null) {
            return problems;
        }
        for (Program program : programs) {
            Double groupTotal = groupTotals.get(program.programId);
            if (groupTotal == null) {
                continue;   // this program has no groups
            }
            double difference = Math.abs(groupTotal - program.totalCreditsRequired);
            if (difference > 0.001) {
                problems.add(String.format(Locale.US,
                        "requirement groups for %s sum to %.2f but the program total is %.2f",
                        program.programId, groupTotal, program.totalCreditsRequired));
            }
        }
        return problems;
    }

    private static void warnIfTotalsDoNotMatch(List<Program> programs, List<RequirementGroup> groups) {
        List<String> problems = checkRequirementTotals(programs, groups);
        for (String problem : problems) {
            LOG.warning(problem);
        }
    }

    /** Removes groups whose program is not in the list (the database would reject them). */
    private static List<RequirementGroup> keepGroupsForKnownPrograms(List<Program> programs,
                                                                     List<RequirementGroup> groups) {
        Set<String> programIds = new HashSet<>();
        for (Program program : programs) {
            programIds.add(program.programId);
        }

        List<RequirementGroup> kept = new ArrayList<>();
        for (RequirementGroup group : groups) {
            if (programIds.contains(group.programId)) {
                kept.add(group);
            } else {
                LOG.warning("requirement group " + group.groupId
                        + " names unknown program " + group.programId);
            }
        }
        return kept;
    }

    /** Removes group course links whose group was not loaded. */
    private static List<RequirementGroupCourse> keepCoursesForKnownGroups(
            List<RequirementGroup> groups, List<RequirementGroupCourse> links) {
        Set<String> groupIds = new HashSet<>();
        for (RequirementGroup group : groups) {
            groupIds.add(group.groupId);
        }

        List<RequirementGroupCourse> kept = new ArrayList<>();
        for (RequirementGroupCourse link : links) {
            if (groupIds.contains(link.groupId)) {
                kept.add(link);
            }
        }
        return kept;
    }

    // Reading the CSV files

    /** Reads a whole number from a CSV field, or returns 0. */
    private static int toInt(String value) {
        return (int) CsvReader.toDouble(value, 0);
    }

    private static List<Program> readPrograms(CatalogSource source) throws IOException {
        // Columns: programId, title, type, department, description, tags, totalCreditsRequired
        List<Program> programs = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_PROGRAMS));

        for (List<String> row : rows) {
            String programId = CsvReader.field(row, 0);
            if (programId.isEmpty()) {
                continue;
            }

            Program program = new Program();
            program.programId = programId;
            program.title = CsvReader.field(row, 1);
            program.type = CsvReader.field(row, 2);
            program.department = CsvReader.field(row, 3);
            program.description = CsvReader.field(row, 4);
            program.tags = CsvReader.field(row, 5);
            program.totalCreditsRequired = CsvReader.toDouble(CsvReader.field(row, 6), 3.0);

            // Starting numbers for the admin dashboard. They are worked out from the
            // program id so they are the same on every phone.
            int number = Math.abs(programId.hashCode());
            program.viewCount = 20 + (number % 80);
            program.recommendCount = 5 + (number % 40);
            program.bookmarkCount = 2 + (number % 25);

            programs.add(program);
        }
        return programs;
    }

    private static List<Course> readCourses(CatalogSource source) throws IOException {
        // Columns: courseCode, title, credits
        List<Course> courses = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_COURSES));

        for (List<String> row : rows) {
            String code = CsvReader.field(row, 0);
            if (code.isEmpty()) {
                continue;
            }

            Course course = new Course();
            course.courseCode = code;
            course.title = CsvReader.field(row, 1);
            course.credits = CsvReader.toDouble(CsvReader.field(row, 2), 0.5);
            courses.add(course);
        }
        return courses;
    }

    private static List<ProgramCourseCrossRef> readCrossRefs(CatalogSource source) throws IOException {
        // Columns: programId, courseCode, isRequired
        List<ProgramCourseCrossRef> links = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_PROGRAM_COURSES));

        for (List<String> row : rows) {
            String programId = CsvReader.field(row, 0);
            String code = CsvReader.field(row, 1);
            if (programId.isEmpty() || code.isEmpty()) {
                continue;
            }

            ProgramCourseCrossRef link = new ProgramCourseCrossRef();
            link.programId = programId;
            link.courseCode = code;
            link.isRequired = CsvReader.toBoolean(CsvReader.field(row, 2));
            links.add(link);
        }
        return links;
    }

    private static List<CareerOutcome> readCareerOutcomes(CatalogSource source) throws IOException {
        // Columns: programId, jobTitle, industry
        List<CareerOutcome> outcomes = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_CAREER_OUTCOMES));

        for (List<String> row : rows) {
            String programId = CsvReader.field(row, 0);
            if (programId.isEmpty()) {
                continue;
            }

            CareerOutcome outcome = new CareerOutcome();
            outcome.programId = programId;
            outcome.jobTitle = CsvReader.field(row, 1);
            outcome.industry = CsvReader.field(row, 2);
            outcomes.add(outcome);
        }
        return outcomes;
    }

    private static List<RequirementGroup> readRequirementGroups(CatalogSource source) throws IOException {
        // Columns: programId, groupId, sortOrder, ruleType, creditsNeeded,
        //          subject, minLevel, maxLevel, label, year
        List<RequirementGroup> groups = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_REQUIREMENT_GROUPS));

        for (List<String> row : rows) {
            String programId = CsvReader.field(row, 0);
            String groupId = CsvReader.field(row, 1);
            if (programId.isEmpty() || groupId.isEmpty()) {
                continue;
            }

            int sortOrder = toInt(CsvReader.field(row, 2));
            String ruleType = CsvReader.field(row, 3);
            double creditsNeeded = CsvReader.toDouble(CsvReader.field(row, 4), 0);
            String subject = CsvReader.field(row, 5);
            int minLevel = toInt(CsvReader.field(row, 6));
            int maxLevel = toInt(CsvReader.field(row, 7));
            String label = CsvReader.field(row, 8);
            int year = toInt(CsvReader.field(row, 9));

            groups.add(new RequirementGroup(groupId, programId, sortOrder, ruleType,
                    creditsNeeded, subject, minLevel, maxLevel, label, year));
        }
        return groups;
    }

    private static List<RequirementGroupCourse> readRequirementGroupCourses(CatalogSource source)
            throws IOException {
        // Columns: groupId, courseCode
        List<RequirementGroupCourse> links = new ArrayList<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_REQUIREMENT_GROUP_COURSES));

        for (List<String> row : rows) {
            String groupId = CsvReader.field(row, 0);
            String code = CsvReader.field(row, 1);
            if (groupId.isEmpty() || code.isEmpty()) {
                continue;
            }
            links.add(new RequirementGroupCourse(groupId, code));
        }
        return links;
    }

    /**
     * Reads course_requirements.csv into a map from course code to its requirements.
     * Courses with no requirements are left out.
     */
    public static Map<String, CourseRequirements> readCourseRequirements(CatalogSource source)
            throws IOException {
        // Columns: courseCode, prerequisites, corequisites, exclusions
        Map<String, CourseRequirements> result = new LinkedHashMap<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_COURSE_REQUIREMENTS));

        for (List<String> row : rows) {
            String code = CsvReader.field(row, 0).toUpperCase(Locale.US);
            if (code.isEmpty()) {
                continue;
            }
            CourseRequirements requirements = new CourseRequirements(code,
                    CsvReader.field(row, 1), CsvReader.field(row, 2), CsvReader.field(row, 3));
            if (!requirements.isEmpty()) {
                result.put(code, requirements);
            }
        }
        return result;
    }

    /** Reads program_notes.csv into a map from program id to its notes, in file order. */
    public static Map<String, List<ProgramNote>> readProgramNotes(CatalogSource source)
            throws IOException {
        // Columns: programId, sortOrder, year, note
        Map<String, List<ProgramNote>> result = new LinkedHashMap<>();
        List<List<String>> rows = CsvReader.readRows(source.open(FILE_PROGRAM_NOTES));

        for (List<String> row : rows) {
            String programId = CsvReader.field(row, 0);
            String text = CsvReader.field(row, 3);
            if (programId.isEmpty() || text.isEmpty()) {
                continue;
            }

            List<ProgramNote> notes = result.get(programId);
            if (notes == null) {
                notes = new ArrayList<>();
                result.put(programId, notes);
            }
            int year = toInt(CsvReader.field(row, 2));
            notes.add(new ProgramNote(year, text));
        }
        return result;
    }
}
