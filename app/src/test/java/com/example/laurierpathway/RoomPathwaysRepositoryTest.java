package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramTag;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.RoomPathwaysRepository;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

public class RoomPathwaysRepositoryTest {

    private ProgramDao programDao;
    private CourseDao courseDao;
    private AnalyticsDao analyticsDao;
    private RoomPathwaysRepository repository;

    @Before
    public void setUp() {
        programDao = mock(ProgramDao.class);
        courseDao = mock(CourseDao.class);
        analyticsDao = mock(AnalyticsDao.class);

        Executor directExecutor = Runnable::run;
        repository = new RoomPathwaysRepository(programDao, courseDao, analyticsDao, directExecutor, directExecutor);

        // The seeder reads the catalogue through an installed CatalogSource (PathwaysApp does
        // this at runtime). Give it a one-program catalogue so the seeding paths can run here.
        DatabaseSeeder.setCatalogSource(fileName -> {
            String contents;
            switch (fileName) {
                case DatabaseSeeder.FILE_PROGRAMS:
                    contents = "programId,title,type,department,description,tags,totalCreditsRequired\n"
                            + "OPT_DATA_ANALYTICS,Data Analytics Option,OPTION,Data Science,Desc,\"DATA,TECH\",2.0\n";
                    break;
                case DatabaseSeeder.FILE_COURSES:
                    contents = "courseCode,title,credits\nDATA100,Introduction to Data Analytics,0.5\n";
                    break;
                case DatabaseSeeder.FILE_PROGRAM_COURSES:
                    contents = "programId,courseCode,isRequired\nOPT_DATA_ANALYTICS,DATA100,1\n";
                    break;
                default:
                    contents = "programId,jobTitle,industry\nOPT_DATA_ANALYTICS,Data Analyst,Technology\n";
                    break;
            }
            return new ByteArrayInputStream(contents.getBytes(StandardCharsets.UTF_8));
        });
    }

    @After
    public void tearDown() {
        DatabaseSeeder.setCatalogSource(null);
    }

    @Test
    public void getAllPrograms_autoSeedsDatabaseWhenEmpty() {
        Program sample = new Program("MINOR_DATA_ANALYTICS", "Data Analytics Minor", "MINOR",
                "Mathematics & CS", "Desc", ProgramTag.DATA, 3.0, 10, 5, 2);
        when(programDao.getProgramCount()).thenReturn(0);
        when(programDao.getAllProgramsSync()).thenReturn(Collections.singletonList(sample));

        AtomicReference<List<Program>> resultRef = new AtomicReference<>();
        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {
                resultRef.set(result);
            }

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });

        verify(programDao).insertPrograms(anyList());
        assertNotNull(resultRef.get());
        assertEquals(1, resultRef.get().size());
    }

    @Test
    public void getAllPrograms_skipsSeedingWhenAlreadyPopulated() {
        when(programDao.getProgramCount()).thenReturn(8);
        when(programDao.getAllProgramsSync()).thenReturn(Collections.emptyList());

        repository.getAllPrograms(new DataCallback<List<Program>>() {
            @Override
            public void onSuccess(List<Program> result) {}

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });

        verify(programDao, never()).insertPrograms(anyList());
    }

    @Test
    public void getProgramWithDetails_assemblesProgramCoursesOutcomesCompletedSetAndBookmark() {
        when(programDao.getProgramCount()).thenReturn(8);
        Program p = new Program("MINOR_UX", "UX Minor", "MINOR", "UX", "Desc", ProgramTag.DESIGN, 3.0, 5, 3, 1);
        when(programDao.getProgramByIdSync("MINOR_UX")).thenReturn(p);
        when(programDao.getCoursesForProgramSync("MINOR_UX"))
                .thenReturn(Arrays.asList(new Course("CP104", "Intro Prog", 0.5), new Course("UX100", "Design I", 0.5)));
        when(programDao.getCareerOutcomesForProgramSync("MINOR_UX"))
                .thenReturn(Collections.singletonList(new CareerOutcome("MINOR_UX", "UX Researcher", "Tech")));
        when(courseDao.getCompletedCourseCodesSync()).thenReturn(Collections.singletonList("CP104"));
        when(programDao.isBookmarkedSync("MINOR_UX")).thenReturn(true);

        AtomicReference<ProgramWithDetails> detailsRef = new AtomicReference<>();
        repository.getProgramWithDetails("MINOR_UX", new DataCallback<ProgramWithDetails>() {
            @Override
            public void onSuccess(ProgramWithDetails result) {
                detailsRef.set(result);
            }

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });

        ProgramWithDetails details = detailsRef.get();
        assertNotNull(details);
        assertEquals("MINOR_UX", details.program.programId);
        assertEquals(2, details.courses.size());
        assertEquals(1, details.careerOutcomes.size());
        assertTrue(details.completedCourseCodes.contains("CP104"));
        assertTrue(details.isBookmarked);
    }

    @Test
    public void toggleBookmark_insertsAndIncrementsWhenNotBookmarked_deletesAndDecrementsWhenBookmarked() {
        when(programDao.getProgramCount()).thenReturn(8);
        when(programDao.isBookmarkedSync("MINOR_UX")).thenReturn(false);

        AtomicReference<Boolean> stateRef = new AtomicReference<>();
        repository.toggleBookmark("MINOR_UX", new DataCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                stateRef.set(result);
            }

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });

        assertTrue(stateRef.get());
        verify(programDao).insertBookmark(any(StudentBookmark.class));
        verify(analyticsDao).incrementBookmarkCount("MINOR_UX");

        when(programDao.isBookmarkedSync("MINOR_UX")).thenReturn(true);
        repository.toggleBookmark("MINOR_UX", new DataCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean result) {
                stateRef.set(result);
            }

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });

        assertFalse(stateRef.get());
        verify(programDao).deleteBookmarkById("MINOR_UX");
        verify(analyticsDao).decrementBookmarkCount("MINOR_UX");
    }

    @Test
    public void toggleCourseCompletion_persistsProgressAndResetDemoDataReSeeds() {
        when(programDao.getProgramCount()).thenReturn(8);

        repository.toggleCourseCompletion("DATA200", true, new DataCallback<Void>() {
            @Override
            public void onSuccess(Void result) {}

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });
        verify(courseDao).insertCourseProgress(any(StudentCourseProgress.class));

        repository.resetDemoData(new DataCallback<Void>() {
            @Override
            public void onSuccess(Void result) {}

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });
        verify(programDao).clearAllBookmarks();
        verify(programDao).insertPrograms(anyList());
    }

    @Test
    public void getAnalyticsSummary_returnsRankedListsFromAnalyticsDao() {
        when(programDao.getProgramCount()).thenReturn(8);
        Program top = new Program("CONC_AI_ML", "AI & ML", "CONCENTRATION", "CS", "Desc", ProgramTag.TECH, 3.0, 200, 150, 90);
        when(analyticsDao.getMostViewedProgramsSync()).thenReturn(Collections.singletonList(top));
        when(analyticsDao.getMostRecommendedProgramsSync()).thenReturn(Collections.singletonList(top));
        when(analyticsDao.getMostBookmarkedProgramsSync()).thenReturn(Collections.singletonList(top));

        AtomicReference<AnalyticsSummary> summaryRef = new AtomicReference<>();
        repository.getAnalyticsSummary(new DataCallback<AnalyticsSummary>() {
            @Override
            public void onSuccess(AnalyticsSummary result) {
                summaryRef.set(result);
            }

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });

        assertNotNull(summaryRef.get());
        assertEquals("CONC_AI_ML", summaryRef.get().mostViewed.get(0).programId);
    }
}
