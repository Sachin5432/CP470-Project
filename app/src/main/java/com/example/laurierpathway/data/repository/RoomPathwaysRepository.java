package com.example.laurierpathway.data.repository;

import android.os.Handler;
import android.os.Looper;

import com.example.laurierpathway.controller.EnrollmentStats;
import com.example.laurierpathway.controller.ProgressCalculator;
import com.example.laurierpathway.controller.QuizInsightsCalculator;
import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.AppDatabase;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.EnrollmentDao;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.db.QuizAttemptDao;
import com.example.laurierpathway.data.db.RequirementDao;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.CourseRequirements;
import com.example.laurierpathway.data.model.EnrollmentOverview;
import com.example.laurierpathway.data.model.MinorPairing;
import com.example.laurierpathway.data.model.PlannerData;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramEnrollment;
import com.example.laurierpathway.data.model.ProgramNote;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.model.QuizAttempt;
import com.example.laurierpathway.data.model.QuizInsights;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.model.RequirementGroupCourse;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;
import com.example.laurierpathway.data.model.SubjectRegistration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The app's single place for reading and saving data.
 *
 * Database work must not run on the main (UI) thread, or the screen would freeze.
 * So every method here:
 *   1. runs the database work on a background thread (ioExecutor),
 *   2. then sends the result back to the main thread (mainExecutor)
 *      through the DataCallback's onSuccess or onError.
 *
 * The first time any method runs, the database is filled from the CSV files if it is empty.
 */
public class RoomPathwaysRepository implements PathwaysRepository {

    private static final Logger LOG = Logger.getLogger(RoomPathwaysRepository.class.getName());

    private final ProgramDao programDao;
    private final CourseDao courseDao;
    private final AnalyticsDao analyticsDao;
    private final RequirementDao requirementDao;
    private final QuizAttemptDao quizAttemptDao;   // null in some older tests
    private final EnrollmentDao enrollmentDao;     // null in some older tests

    private final Executor ioExecutor;     // runs database work in the background
    private final Executor mainExecutor;   // runs callbacks on the main thread

    /** True once we have checked that the planner requirements are loaded. */
    private volatile boolean requirementsChecked;

    /** True once we have checked that the enrollment numbers are loaded. */
    private volatile boolean enrollmentChecked;

    /** Prerequisites for every course. Read from assets the first time they are needed. */
    private volatile Map<String, CourseRequirements> courseRequirements;

    /** Extra calendar notes for every program. Read from assets the first time they are needed. */
    private volatile Map<String, List<ProgramNote>> programNotes;

    /** Used by the app. */
    public RoomPathwaysRepository(AppDatabase db) {
        this(db.programDao(),
                db.courseDao(),
                db.analyticsDao(),
                db.requirementDao(),
                db.quizAttemptDao(),
                db.enrollmentDao(),
                Executors.newSingleThreadExecutor(),
                new MainThreadExecutor());
    }

    /** Used by tests that do not need saved quiz attempts. */
    public RoomPathwaysRepository(ProgramDao programDao,
                                  CourseDao courseDao,
                                  AnalyticsDao analyticsDao,
                                  RequirementDao requirementDao,
                                  Executor ioExecutor,
                                  Executor mainExecutor) {
        this(programDao, courseDao, analyticsDao, requirementDao, null, ioExecutor, mainExecutor);
    }

    public RoomPathwaysRepository(ProgramDao programDao,
                                  CourseDao courseDao,
                                  AnalyticsDao analyticsDao,
                                  RequirementDao requirementDao,
                                  QuizAttemptDao quizAttemptDao,
                                  Executor ioExecutor,
                                  Executor mainExecutor) {
        this(programDao, courseDao, analyticsDao, requirementDao, quizAttemptDao, null,
                ioExecutor, mainExecutor);
    }

    public RoomPathwaysRepository(ProgramDao programDao,
                                  CourseDao courseDao,
                                  AnalyticsDao analyticsDao,
                                  RequirementDao requirementDao,
                                  QuizAttemptDao quizAttemptDao,
                                  EnrollmentDao enrollmentDao,
                                  Executor ioExecutor,
                                  Executor mainExecutor) {
        this.enrollmentDao = enrollmentDao;
        this.programDao = programDao;
        this.courseDao = courseDao;
        this.analyticsDao = analyticsDao;
        this.requirementDao = requirementDao;
        this.quizAttemptDao = quizAttemptDao;
        this.ioExecutor = ioExecutor;
        this.mainExecutor = mainExecutor;
    }

    // Helpers

    /** Fills the database from the CSV files if it is empty. Runs on the background thread. */
    private void ensureSeededSync() {
        if (programDao.getProgramCount() == 0) {
            DatabaseSeeder.seedAll(programDao, courseDao, analyticsDao, requirementDao);
            requirementsChecked = true;
        } else {
            ensureRequirementsSync();
        }
        ensureEnrollmentSync();
    }

    /**
     * Loads the enrollment numbers if their tables are empty (the first run, or after
     * an upgrade from database version 4). Checked once each time the app runs.
     * If it fails, the rest of the app still works without the numbers.
     */
    private void ensureEnrollmentSync() {
        if (enrollmentDao == null || enrollmentChecked) {
            return;
        }
        enrollmentChecked = true;
        try {
            if (enrollmentDao.countFaculties() == 0) {
                DatabaseSeeder.seedEnrollment(enrollmentDao, DatabaseSeeder.getCatalogSource());
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not load enrollment numbers", e);
        }
    }

    /**
     * After an upgrade from an old database version, the requirement tables can be empty
     * while the rest of the data is there. This loads just the requirements.
     * It only checks once each time the app runs. If it fails, the rest of the app still works.
     */
    private void ensureRequirementsSync() {
        if (requirementsChecked) {
            return;
        }
        requirementsChecked = true;
        try {
            if (requirementDao.countAllGroups() == 0) {
                DatabaseSeeder.seedRequirements(programDao, courseDao, requirementDao,
                        DatabaseSeeder.getCatalogSource());
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not load planner requirements", e);
        }
    }

    /** Sends a result back to the main thread. */
    private <T> void sendSuccess(final DataCallback<T> callback, final T result) {
        if (callback == null) {
            return;
        }
        mainExecutor.execute(() -> callback.onSuccess(result));
    }

    /** Sends an error back to the main thread. */
    private <T> void sendError(final DataCallback<T> callback, final Exception error) {
        if (callback == null) {
            return;
        }
        mainExecutor.execute(() -> callback.onError(error));
    }

    // Programs

    @Override
    public void getAllPrograms(DataCallback<List<Program>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                List<Program> programs = programDao.getAllProgramsSync();
                sendSuccess(callback, programs);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    @Override
    public void getProgramsByType(String type, DataCallback<List<Program>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                List<Program> programs;
                if (type == null || type.equalsIgnoreCase("ALL")) {
                    programs = programDao.getAllProgramsSync();
                } else {
                    programs = programDao.getProgramsByTypeSync(type);
                }
                sendSuccess(callback, programs);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    @Override
    public void getProgramWithDetails(String programId, DataCallback<ProgramWithDetails> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                Program program = programDao.getProgramByIdSync(programId);
                List<Course> courses = programDao.getCoursesForProgramSync(programId);
                List<CareerOutcome> outcomes = programDao.getCareerOutcomesForProgramSync(programId);
                Set<String> completed = new HashSet<>(courseDao.getCompletedCourseCodesSync());
                boolean bookmarked = programDao.isBookmarkedSync(programId);

                ProgramWithDetails details =
                        new ProgramWithDetails(program, courses, outcomes, completed, bookmarked);
                sendSuccess(callback, details);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    // Student actions

    @Override
    public void toggleCourseCompletion(String courseCode, boolean isCompleted,
                                       DataCallback<Void> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                long now = System.currentTimeMillis();
                courseDao.insertCourseProgress(new StudentCourseProgress(courseCode, isCompleted, now));
                sendSuccess(callback, null);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    /** Adds the bookmark if it is not there, or removes it if it is. Returns the new state. */
    @Override
    public void toggleBookmark(String programId, DataCallback<Boolean> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                boolean isBookmarked = programDao.isBookmarkedSync(programId);
                if (isBookmarked) {
                    programDao.deleteBookmarkById(programId);
                    analyticsDao.decrementBookmarkCount(programId);
                    sendSuccess(callback, false);
                } else {
                    long now = System.currentTimeMillis();
                    programDao.insertBookmark(new StudentBookmark(programId, now));
                    analyticsDao.incrementBookmarkCount(programId);
                    sendSuccess(callback, true);
                }
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    @Override
    public void getBookmarkedPrograms(DataCallback<List<Program>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                List<Program> bookmarked = programDao.getBookmarkedProgramsSync();
                sendSuccess(callback, bookmarked);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    // Admin analytics

    @Override
    public void incrementViewCount(String programId) {
        ioExecutor.execute(() -> {
            ensureSeededSync();
            analyticsDao.incrementViewCount(programId);
        });
    }

    @Override
    public void incrementRecommendCounts(List<String> programIds) {
        if (programIds == null || programIds.isEmpty()) {
            return;
        }
        ioExecutor.execute(() -> {
            ensureSeededSync();
            analyticsDao.incrementRecommendCounts(programIds);
        });
    }

    @Override
    public void getAnalyticsSummary(DataCallback<AnalyticsSummary> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                AnalyticsSummary summary = new AnalyticsSummary(
                        analyticsDao.getMostViewedProgramsSync(),
                        analyticsDao.getMostRecommendedProgramsSync(),
                        analyticsDao.getMostBookmarkedProgramsSync());
                sendSuccess(callback, summary);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    @Override
    public void saveQuizAttempt(QuizAttempt attempt, DataCallback<Long> callback) {
        ioExecutor.execute(() -> {
            try {
                if (quizAttemptDao == null) {
                    throw new IllegalStateException("no quiz attempt table");
                }
                if (attempt == null) {
                    throw new IllegalArgumentException("attempt must not be null");
                }
                long newId = quizAttemptDao.insert(attempt);
                sendSuccess(callback, newId);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    @Override
    public void getQuizInsights(DataCallback<QuizInsights> callback) {
        ioExecutor.execute(() -> {
            try {
                if (quizAttemptDao == null) {
                    throw new IllegalStateException("no quiz attempt table");
                }
                ensureSeededSync();

                List<QuizAttempt> attempts = quizAttemptDao.getAllSync();
                QuizInsights insights = QuizInsightsCalculator.calculate(attempts);

                // Show the program's title instead of its id, if we can find it.
                if (insights.mostCommonTopProgramId != null) {
                    Program program = programDao.getProgramByIdSync(insights.mostCommonTopProgramId);
                    if (program != null && program.title != null) {
                        insights.mostCommonTopProgramTitle = program.title;
                    }
                }
                sendSuccess(callback, insights);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    // Enrollment numbers

    @Override
    public void getEnrollmentOverview(DataCallback<EnrollmentOverview> callback) {
        ioExecutor.execute(() -> {
            try {
                if (enrollmentDao == null) {
                    throw new IllegalStateException("no enrollment tables");
                }
                ensureSeededSync();
                EnrollmentOverview overview = EnrollmentStats.buildOverview(
                        DatabaseSeeder.ENROLLMENT_TERM,
                        enrollmentDao.getFacultiesSync(),
                        enrollmentDao.getAllProgramsSync(),
                        programDao.getAllProgramsSync(),
                        5);
                sendSuccess(callback, overview);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    @Override
    public void getProgramStudentCounts(DataCallback<Map<String, Integer>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                sendSuccess(callback, programStudentCountsSync());
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    @Override
    public void getMinorPairings(String majorId, DataCallback<List<MinorPairing>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                List<MinorPairing> pairings = new ArrayList<>();
                if (enrollmentDao != null) {
                    pairings = enrollmentDao.getPairingsForMajorSync(majorId);
                }
                sendSuccess(callback, pairings);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    /** Program id to number of students. Empty if there is no enrollment data. */
    private Map<String, Integer> programStudentCountsSync() {
        Map<String, Integer> counts = new HashMap<>();
        if (enrollmentDao == null) {
            return counts;
        }
        for (ProgramEnrollment enrollment : enrollmentDao.getAllProgramsSync()) {
            counts.put(enrollment.programId, enrollment.students);
        }
        return counts;
    }

    // Degree path planner

    @Override
    public void getPlannerData(String programId, DataCallback<PlannerData> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                PlannerData data = loadPlannerDataSync(programId);
                sendSuccess(callback, data);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    @Override
    public void getProgramProgress(String programId, DataCallback<ProgramProgress> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                PlannerData data = loadPlannerDataSync(programId);
                sendSuccess(callback, data.calculate());
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    /** The student's progress in every program, for the program picker screen. */
    @Override
    public void getAllProgramProgress(DataCallback<List<ProgramProgress>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();

                // Group the requirement groups by program.
                Map<String, List<RequirementGroup>> groupsByProgram = new HashMap<>();
                List<RequirementGroup> allGroups = requirementDao.getAllGroups();
                if (allGroups != null) {
                    for (RequirementGroup group : allGroups) {
                        List<RequirementGroup> list = groupsByProgram.get(group.programId);
                        if (list == null) {
                            list = new ArrayList<>();
                            groupsByProgram.put(group.programId, list);
                        }
                        list.add(group);
                    }
                }

                Map<String, List<String>> groupCourses =
                        groupCoursesToMap(requirementDao.getAllGroupCourses());
                List<Course> courses = courseDao.getAllCourses();

                Set<String> completed = new HashSet<>();
                List<String> completedList = courseDao.getCompletedCourseCodesSync();
                if (completedList != null) {
                    completed.addAll(completedList);
                }

                List<ProgramProgress> results = new ArrayList<>();
                List<Program> programs = programDao.getAllProgramsSync();
                if (programs != null) {
                    for (Program program : programs) {
                        List<RequirementGroup> groups = groupsByProgram.get(program.programId);
                        if (groups == null) {
                            groups = new ArrayList<>();
                        }
                        boolean verified = !groups.isEmpty();
                        results.add(ProgressCalculator.calculate(
                                program, groups, groupCourses, courses, completed, verified));
                    }
                }
                sendSuccess(callback, results);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    /** Turns the group to course rows into a map from group id to its course codes. */
    private static Map<String, List<String>> groupCoursesToMap(List<RequirementGroupCourse> rows) {
        Map<String, List<String>> map = new HashMap<>();
        if (rows == null) {
            return map;
        }
        for (RequirementGroupCourse row : rows) {
            List<String> codes = map.get(row.groupId);
            if (codes == null) {
                codes = new ArrayList<>();
                map.put(row.groupId, codes);
            }
            codes.add(row.courseCode);
        }
        return map;
    }

    /** Reads the course prerequisites file once and keeps it. Returns an empty map if it fails. */
    private Map<String, CourseRequirements> courseRequirementsSync() {
        if (courseRequirements != null) {
            return courseRequirements;
        }
        Map<String, CourseRequirements> map = new HashMap<>();
        try {
            DatabaseSeeder.CatalogSource source = DatabaseSeeder.getCatalogSource();
            if (source != null) {
                map = DatabaseSeeder.readCourseRequirements(source);
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not load course requirements", e);
        }
        courseRequirements = map;
        return map;
    }

    /** Reads the program notes file once and keeps it. Returns an empty map if it fails. */
    private Map<String, List<ProgramNote>> programNotesSync() {
        if (programNotes != null) {
            return programNotes;
        }
        Map<String, List<ProgramNote>> map = new HashMap<>();
        try {
            DatabaseSeeder.CatalogSource source = DatabaseSeeder.getCatalogSource();
            if (source != null) {
                map = DatabaseSeeder.readProgramNotes(source);
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not load program notes", e);
        }
        programNotes = map;
        return map;
    }

    /** Loads everything the planner screen needs for one program. Runs on the background thread. */
    private PlannerData loadPlannerDataSync(String programId) {
        PlannerData data = new PlannerData();

        data.program = programDao.getProgramByIdSync(programId);
        if (data.program == null) {
            throw new IllegalArgumentException("No program with id " + programId);
        }

        List<RequirementGroup> groups = requirementDao.getGroupsForProgram(programId);
        if (groups != null) {
            data.groups.addAll(groups);
        }

        List<String> groupIds = new ArrayList<>();
        for (RequirementGroup group : data.groups) {
            groupIds.add(group.groupId);
        }
        if (!groupIds.isEmpty()) {
            List<RequirementGroupCourse> rows = requirementDao.getCoursesForGroups(groupIds);
            data.groupCourses.putAll(groupCoursesToMap(rows));
        }

        List<Course> allCourses = courseDao.getAllCourses();
        if (allCourses != null) {
            data.allCourses.addAll(allCourses);
        }

        List<String> completed = courseDao.getCompletedCourseCodesSync();
        if (completed != null) {
            data.completed.addAll(completed);
        }

        data.courseRequirements.putAll(courseRequirementsSync());

        List<ProgramNote> notes = programNotesSync().get(programId);
        if (notes != null) {
            data.programNotes.addAll(notes);
        }

        // Enrollment numbers for the planner screen.
        Integer students = programStudentCountsSync().get(programId);
        if (students != null) {
            data.programStudents = students;
        }
        if (enrollmentDao != null) {
            for (SubjectRegistration subject : enrollmentDao.getAllSubjectsSync()) {
                data.subjectRegistrations.put(subject.subject, subject.registrations);
            }
        }
        return data;
    }

    // Reset

    /** Loads the catalogue again, puts the demo student back, and deletes saved quizzes. */
    @Override
    public void resetDemoData(DataCallback<Void> callback) {
        ioExecutor.execute(() -> {
            try {
                DatabaseSeeder.seedAll(programDao, courseDao, analyticsDao, requirementDao);
                requirementsChecked = true;
                if (quizAttemptDao != null) {
                    quizAttemptDao.deleteAll();
                }
                sendSuccess(callback, null);
            } catch (Exception e) {
                sendError(callback, e);
            }
        });
    }

    /** Runs code on Android's main thread. */
    private static class MainThreadExecutor implements Executor {
        private final Handler mainHandler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(Runnable command) {
            mainHandler.post(command);
        }
    }
}
