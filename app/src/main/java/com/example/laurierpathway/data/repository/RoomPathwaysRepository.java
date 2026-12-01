package com.example.laurierpathway.data.repository;

import android.os.Handler;
import android.os.Looper;

import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.AppDatabase;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class RoomPathwaysRepository implements PathwaysRepository {

    private final ProgramDao programDao;
    private final CourseDao courseDao;
    private final AnalyticsDao analyticsDao;
    private final Executor ioExecutor;
    private final Executor mainExecutor;

    public RoomPathwaysRepository(AppDatabase db) {
        this(
            db.programDao(),
            db.courseDao(),
            db.analyticsDao(),
            Executors.newSingleThreadExecutor(),
            new MainThreadExecutor()
        );
    }

    public RoomPathwaysRepository(ProgramDao programDao,
                                  CourseDao courseDao,
                                  AnalyticsDao analyticsDao,
                                  Executor ioExecutor,
                                  Executor mainExecutor) {
        this.programDao = programDao;
        this.courseDao = courseDao;
        this.analyticsDao = analyticsDao;
        this.ioExecutor = ioExecutor;
        this.mainExecutor = mainExecutor;
    }

    private void ensureSeededSync() {
        if (programDao.getProgramCount() == 0) {
            DatabaseSeeder.seed(programDao, courseDao, analyticsDao);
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
    public void resetDemoData(DataCallback<Void> callback) {
        ioExecutor.execute(() -> {
            try {
                DatabaseSeeder.seed(programDao, courseDao, analyticsDao);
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
