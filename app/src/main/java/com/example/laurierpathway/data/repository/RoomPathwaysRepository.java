package com.example.laurierpathway.data.repository;

import android.os.Handler;
import android.os.Looper;

import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.AppDatabase;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.db.RequirementDao;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.CourseRequirements;
import com.example.laurierpathway.data.model.PlannerData;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.model.RequirementGroupCourse;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RoomPathwaysRepository implements PathwaysRepository {

    private static final Logger LOG = Logger.getLogger(RoomPathwaysRepository.class.getName());

    private final ProgramDao programDao;
    private final CourseDao courseDao;
    private final AnalyticsDao analyticsDao;
    private final RequirementDao requirementDao;
    /** Set once the planner requirements are known to be loaded (or a load was tried). */
    private volatile boolean requirementsChecked;
    /** Calendar course requirements, read from assets once per process. */
    private volatile Map<String, CourseRequirements> courseRequirements;
    /** Calendar notes per program, read from assets once per process. */
    private volatile Map<String, List<com.example.laurierpathway.data.model.ProgramNote>> programNotes;
    private final Executor ioExecutor;
    private final Executor mainExecutor;

    public RoomPathwaysRepository(AppDatabase db) {
        this(
            db.programDao(),
            db.courseDao(),
            db.analyticsDao(),
            db.requirementDao(),
            Executors.newSingleThreadExecutor(),
            new MainThreadExecutor()
        );
    }

    public RoomPathwaysRepository(ProgramDao programDao,
                                  CourseDao courseDao,
                                  AnalyticsDao analyticsDao,
                                  RequirementDao requirementDao,
                                  Executor ioExecutor,
                                  Executor mainExecutor) {
        this.programDao = programDao;
        this.courseDao = courseDao;
        this.analyticsDao = analyticsDao;
        this.requirementDao = requirementDao;
        this.ioExecutor = ioExecutor;
        this.mainExecutor = mainExecutor;
    }

    private void ensureSeededSync() {
        if (programDao.getProgramCount() == 0) {
            DatabaseSeeder.seedAll(programDao, courseDao, analyticsDao, requirementDao);
            requirementsChecked = true;
            return;
        }
        ensureRequirementsSync();
    }

    /**
     * An install upgraded from database v1 has the catalogue and the student's progress but
     * empty requirement tables (the migration only creates them). Load the requirements
     * without touching anything else. Checked once per process; a failure is logged and
     * leaves the rest of the app working, with the planner showing "not in the app yet".
     */
    private void ensureRequirementsSync() {
        if (requirementsChecked) return;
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

    private <T> void dispatchSuccess(DataCallback<T> callback, T result) {
        if (callback != null) {
            mainExecutor.execute(() -> callback.onSuccess(result));
        }
    }

    private <T> void dispatchError(DataCallback<T> callback, Exception e) {
        if (callback != null) {
            mainExecutor.execute(() -> callback.onError(e));
        }
    }

    @Override
    public void getAllPrograms(DataCallback<List<Program>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                List<Program> programs = programDao.getAllProgramsSync();
                dispatchSuccess(callback, programs);
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    @Override
    public void getProgramsByType(String type, DataCallback<List<Program>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                List<Program> programs;
                if (type == null || "ALL".equalsIgnoreCase(type)) {
                    programs = programDao.getAllProgramsSync();
                } else {
                    programs = programDao.getProgramsByTypeSync(type);
                }
                dispatchSuccess(callback, programs);
            } catch (Exception e) {
                dispatchError(callback, e);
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
                ProgramWithDetails details = new ProgramWithDetails(
                        program, courses, outcomes, completed, bookmarked
                );
                dispatchSuccess(callback, details);
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    @Override
    public void toggleCourseCompletion(String courseCode, boolean isCompleted, DataCallback<Void> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                courseDao.insertCourseProgress(
                        new StudentCourseProgress(courseCode, isCompleted, System.currentTimeMillis())
                );
                dispatchSuccess(callback, null);
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    @Override
    public void toggleBookmark(String programId, DataCallback<Boolean> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                boolean currentlyBookmarked = programDao.isBookmarkedSync(programId);
                boolean newState;
                if (currentlyBookmarked) {
                    programDao.deleteBookmarkById(programId);
                    analyticsDao.decrementBookmarkCount(programId);
                    newState = false;
                } else {
                    programDao.insertBookmark(new StudentBookmark(programId, System.currentTimeMillis()));
                    analyticsDao.incrementBookmarkCount(programId);
                    newState = true;
                }
                dispatchSuccess(callback, newState);
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    @Override
    public void getBookmarkedPrograms(DataCallback<List<Program>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                List<Program> bookmarked = programDao.getBookmarkedProgramsSync();
                dispatchSuccess(callback, bookmarked);
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    @Override
    public void incrementViewCount(String programId) {
        ioExecutor.execute(() -> {
            ensureSeededSync();
            analyticsDao.incrementViewCount(programId);
        });
    }

    @Override
    public void incrementRecommendCounts(List<String> programIds) {
        if (programIds == null || programIds.isEmpty()) return;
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
                        analyticsDao.getMostBookmarkedProgramsSync()
                );
                dispatchSuccess(callback, summary);
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    @Override
    public void getPlannerData(String programId, DataCallback<PlannerData> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                dispatchSuccess(callback, loadPlannerDataSync(programId));
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    @Override
    public void getProgramProgress(String programId, DataCallback<ProgramProgress> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                dispatchSuccess(callback, loadPlannerDataSync(programId).calculate());
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    @Override
    public void getAllProgramProgress(DataCallback<List<ProgramProgress>> callback) {
        ioExecutor.execute(() -> {
            try {
                ensureSeededSync();
                Map<String, List<RequirementGroup>> groupsByProgram = new HashMap<>();
                List<RequirementGroup> allGroups = requirementDao.getAllGroups();
                if (allGroups != null) {
                    for (RequirementGroup g : allGroups) {
                        List<RequirementGroup> l = groupsByProgram.get(g.programId);
                        if (l == null) {
                            l = new ArrayList<>();
                            groupsByProgram.put(g.programId, l);
                        }
                        l.add(g);
                    }
                }
                Map<String, List<String>> groupCourses = new HashMap<>();
                List<RequirementGroupCourse> rows = requirementDao.getAllGroupCourses();
                if (rows != null) {
                    for (RequirementGroupCourse row : rows) {
                        List<String> l = groupCourses.get(row.groupId);
                        if (l == null) {
                            l = new ArrayList<>();
                            groupCourses.put(row.groupId, l);
                        }
                        l.add(row.courseCode);
                    }
                }
                List<Course> courses = courseDao.getAllCourses();
                List<String> doneList = courseDao.getCompletedCourseCodesSync();
                java.util.Set<String> done = doneList == null
                        ? new HashSet<String>() : new HashSet<>(doneList);

                List<ProgramProgress> out = new ArrayList<>();
                List<Program> programs = programDao.getAllProgramsSync();
                if (programs != null) {
                    for (Program p : programs) {
                        List<RequirementGroup> groups = groupsByProgram.get(p.programId);
                        if (groups == null) groups = Collections.emptyList();
                        out.add(com.example.laurierpathway.controller.ProgressCalculator.calculate(
                                p, groups, groupCourses, courses, done, !groups.isEmpty()));
                    }
                }
                dispatchSuccess(callback, out);
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    /**
     * Calendar prerequisites for every course, loaded from assets on first use and kept.
     * A missing or unreadable file degrades to "no requirement text", never to an error.
     */
    private Map<String, CourseRequirements> courseRequirementsSync() {
        Map<String, CourseRequirements> map = courseRequirements;
        if (map != null) return map;
        try {
            DatabaseSeeder.CatalogSource source = DatabaseSeeder.getCatalogSource();
            map = source == null ? new HashMap<String, CourseRequirements>()
                    : DatabaseSeeder.readCourseRequirements(source);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not load course requirements", e);
            map = new HashMap<>();
        }
        courseRequirements = map;
        return map;
    }

    private Map<String, List<com.example.laurierpathway.data.model.ProgramNote>> programNotesSync() {
        Map<String, List<com.example.laurierpathway.data.model.ProgramNote>> map = programNotes;
        if (map != null) return map;
        try {
            DatabaseSeeder.CatalogSource source = DatabaseSeeder.getCatalogSource();
            map = source == null
                    ? new HashMap<String, List<com.example.laurierpathway.data.model.ProgramNote>>()
                    : DatabaseSeeder.readProgramNotes(source);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Could not load program notes", e);
            map = new HashMap<>();
        }
        programNotes = map;
        return map;
    }

    /** All the planner's database reads for one program. Call on the IO executor. */
    private PlannerData loadPlannerDataSync(String programId) {
        PlannerData data = new PlannerData();
        data.program = programDao.getProgramByIdSync(programId);
        if (data.program == null) {
            throw new IllegalArgumentException("No program with id " + programId);
        }
        List<RequirementGroup> groups = requirementDao.getGroupsForProgram(programId);
        if (groups != null) data.groups.addAll(groups);

        List<String> ids = new ArrayList<>();
        for (RequirementGroup g : data.groups) ids.add(g.groupId);
        if (!ids.isEmpty()) {
            List<RequirementGroupCourse> rows = requirementDao.getCoursesForGroups(ids);
            if (rows != null) {
                for (RequirementGroupCourse row : rows) {
                    List<String> list = data.groupCourses.get(row.groupId);
                    if (list == null) {
                        list = new ArrayList<>();
                        data.groupCourses.put(row.groupId, list);
                    }
                    list.add(row.courseCode);
                }
            }
        }
        List<Course> all = courseDao.getAllCourses();
        if (all != null) data.allCourses.addAll(all);
        List<String> done = courseDao.getCompletedCourseCodesSync();
        if (done != null) data.completed.addAll(done);
        data.courseRequirements.putAll(courseRequirementsSync());
        List<com.example.laurierpathway.data.model.ProgramNote> notes = programNotesSync().get(programId);
        if (notes != null) data.programNotes.addAll(notes);
        return data;
    }

    @Override
    public void resetDemoData(DataCallback<Void> callback) {
        ioExecutor.execute(() -> {
            try {
                DatabaseSeeder.seedAll(programDao, courseDao, analyticsDao, requirementDao);
                requirementsChecked = true;
                dispatchSuccess(callback, null);
            } catch (Exception e) {
                dispatchError(callback, e);
            }
        });
    }

    private static class MainThreadExecutor implements Executor {
        private final Handler mainHandler = new Handler(Looper.getMainLooper());

        @Override
        public void execute(Runnable command) {
            mainHandler.post(command);
        }
    }
}
