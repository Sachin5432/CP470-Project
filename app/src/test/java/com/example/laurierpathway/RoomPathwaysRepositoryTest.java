package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.db.QuizAttemptDao;
import com.example.laurierpathway.data.db.RequirementDao;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.ProgramTag;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.model.ProgramMatch;
import com.example.laurierpathway.data.model.QuizAttempt;
import com.example.laurierpathway.data.model.QuizInsights;
import com.example.laurierpathway.data.model.RequirementGroup;
import com.example.laurierpathway.data.model.RequirementGroupCourse;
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
    private RequirementDao requirementDao;
    private RoomPathwaysRepository repository;

    @Before
    public void setUp() {
        programDao = mock(ProgramDao.class);
        courseDao = mock(CourseDao.class);
        analyticsDao = mock(AnalyticsDao.class);
        requirementDao = mock(RequirementDao.class);

        Executor directExecutor = Runnable::run;
        repository = new RoomPathwaysRepository(programDao, courseDao, analyticsDao, requirementDao,
                directExecutor, directExecutor);

        // The seeder reads its files through a CatalogSource (the app sets one up when it
        // starts). Give it a tiny catalogue with one program so the loading code can run here.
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
                case DatabaseSeeder.FILE_REQUIREMENT_GROUPS:
                    contents = "programId,groupId,sortOrder,ruleType,creditsNeeded,subject,minLevel,maxLevel,label\n"
                            + "OPT_DATA_ANALYTICS,G0100,1,REQUIRED,0.50,,0,0,Data Analytics I\n";
                    break;
                case DatabaseSeeder.FILE_REQUIREMENT_GROUP_COURSES:
                    contents = "groupId,courseCode\nG0100,DATA100\n";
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

    // Degree Path Planner

    private static DataCallback<List<Program>> ignorePrograms() {
        return new DataCallback<List<Program>>() {
            @Override public void onSuccess(List<Program> result) {}
            @Override public void onError(Exception e) { throw new AssertionError(e); }
        };
    }

    private ProgramProgress progressFor(String programId) {
        AtomicReference<ProgramProgress> ref = new AtomicReference<>();
        repository.getProgramProgress(programId, new DataCallback<ProgramProgress>() {
            @Override public void onSuccess(ProgramProgress result) { ref.set(result); }
            @Override public void onError(Exception e) { throw new AssertionError(e); }
        });
        return ref.get();
    }

    @Test
    public void getProgramProgress_runsTheCalculatorOverTheDaoData() {
        when(programDao.getProgramCount()).thenReturn(48);
        when(requirementDao.countAllGroups()).thenReturn(156);
        when(programDao.getProgramByIdSync("MINOR_COMPUTER_SCIENCE")).thenReturn(new Program(
                "MINOR_COMPUTER_SCIENCE", "CS Minor", "MINOR", "PCS", "Desc", "TECH,DATA", 1.0, 0, 0, 0));
        when(requirementDao.getGroupsForProgram("MINOR_COMPUTER_SCIENCE")).thenReturn(Arrays.asList(
                new RequirementGroup("G1", "MINOR_COMPUTER_SCIENCE", 1, RequirementGroup.RULE_REQUIRED,
                        0.5, "", 0, 0, "Intro"),
                new RequirementGroup("G2", "MINOR_COMPUTER_SCIENCE", 2,
                        RequirementGroup.RULE_CREDITS_FROM_SUBJECT, 0.5, "CP", 200, 0, "Senior CP")));
        when(requirementDao.getCoursesForGroups(anyList())).thenReturn(
                Collections.singletonList(new RequirementGroupCourse("G1", "CP104")));
        when(courseDao.getAllCourses()).thenReturn(Arrays.asList(
                new Course("CP104", "Intro", 0.5), new Course("CP213", "OOP", 0.5),
                new Course("MA122", "Linear Algebra", 0.5)));
        when(courseDao.getCompletedCourseCodesSync()).thenReturn(Arrays.asList("CP104", "MA122"));

        ProgramProgress p = progressFor("MINOR_COMPUTER_SCIENCE");

        assertNotNull(p);
        assertTrue(p.requirementsVerified);
        assertEquals(2, p.groupsTotal);
        assertEquals(1, p.groupsComplete);
        assertEquals(0.5, p.creditsEarned, 1e-9);
        assertEquals(Collections.singletonList("MA122"), p.unusedCompleted);
        assertEquals(Collections.singletonList("CP213"), p.groups.get(1).remainingOptions);
    }

    @Test
    public void getAllProgramProgress_coversEveryProgramIncludingOnesWithoutRequirements() {
        when(programDao.getProgramCount()).thenReturn(48);
        when(requirementDao.countAllGroups()).thenReturn(156);
        when(programDao.getAllProgramsSync()).thenReturn(Arrays.asList(
                new Program("MINOR_COMPUTER_SCIENCE", "CS Minor", "MINOR", "PCS", "D", "TECH", 1.0, 0, 0, 0),
                new Program("MINOR_PHYSICS", "Physics Minor", "MINOR", "PCS", "D", "SCIENCE", 3.0, 0, 0, 0)));
        when(requirementDao.getAllGroups()).thenReturn(Collections.singletonList(
                new RequirementGroup("G1", "MINOR_COMPUTER_SCIENCE", 1, RequirementGroup.RULE_REQUIRED,
                        1.0, "", 0, 0, "Intro")));
        when(requirementDao.getAllGroupCourses()).thenReturn(
                Collections.singletonList(new RequirementGroupCourse("G1", "CP104")));
        when(courseDao.getAllCourses()).thenReturn(Collections.singletonList(new Course("CP104", "Intro", 0.5)));
        when(courseDao.getCompletedCourseCodesSync()).thenReturn(Collections.singletonList("CP104"));

        AtomicReference<List<ProgramProgress>> ref = new AtomicReference<>();
        repository.getAllProgramProgress(new DataCallback<List<ProgramProgress>>() {
            @Override public void onSuccess(List<ProgramProgress> result) { ref.set(result); }
            @Override public void onError(Exception e) { throw new AssertionError(e); }
        });

        assertEquals(2, ref.get().size());
        ProgramProgress cs = ref.get().get(0);
        assertEquals("MINOR_COMPUTER_SCIENCE", cs.programId);
        assertTrue(cs.requirementsVerified);
        assertEquals(0.5, cs.creditsEarned, 1e-9);
        assertFalse(ref.get().get(1).requirementsVerified);
    }

    @Test
    public void getProgramProgress_programWithoutGroupsIsUnverified() {
        when(programDao.getProgramCount()).thenReturn(48);
        when(requirementDao.countAllGroups()).thenReturn(156);
        when(programDao.getProgramByIdSync("MINOR_PHYSICS")).thenReturn(new Program(
                "MINOR_PHYSICS", "Physics Minor", "MINOR", "PCS", "Desc", "SCIENCE", 3.0, 0, 0, 0));

        ProgramProgress p = progressFor("MINOR_PHYSICS");

        assertFalse(p.requirementsVerified);
        assertEquals(0, p.groupsTotal);
        verify(requirementDao, never()).getCoursesForGroups(anyList());
    }

    @Test
    public void upgradedInstall_loadsRequirementsOnceWithoutTouchingStudentState() {
        // The catalogue is there (upgraded from version 1) but the requirement tables are empty.
        when(programDao.getProgramCount()).thenReturn(48);
        when(requirementDao.countAllGroups()).thenReturn(0);
        when(programDao.getAllProgramsSync()).thenReturn(Collections.<Program>emptyList());

        repository.getAllPrograms(ignorePrograms());
        repository.getAllPrograms(ignorePrograms());

        verify(requirementDao, times(1)).countAllGroups();   // checked once per process
        verify(requirementDao).insertGroups(anyList());
        verify(programDao).updateTotalCredits("OPT_DATA_ANALYTICS", 2.0);
        verify(courseDao, never()).clearAllCourseProgress();
        verify(programDao, never()).clearAllBookmarks();
        verify(programDao, never()).insertPrograms(anyList());
    }

    @Test
    public void populatedInstall_doesNotReloadRequirements() {
        when(programDao.getProgramCount()).thenReturn(48);
        when(requirementDao.countAllGroups()).thenReturn(156);
        when(programDao.getAllProgramsSync()).thenReturn(Collections.<Program>emptyList());

        repository.getAllPrograms(ignorePrograms());

        verify(requirementDao, never()).insertGroups(anyList());
        verify(programDao, never()).updateTotalCredits(anyString(), anyDouble());
    }

    @Test
    public void freshInstall_seedsRequirementsAlongsideTheCatalogue() {
        when(programDao.getProgramCount()).thenReturn(0);
        when(programDao.getAllProgramsSync()).thenReturn(Collections.<Program>emptyList());

        repository.getAllPrograms(ignorePrograms());

        verify(programDao).insertPrograms(anyList());
        verify(requirementDao).insertGroups(anyList());
        verify(requirementDao).insertGroupCourses(anyList());
        verify(requirementDao, never()).countAllGroups();   // a full load doesn't need to check again
    }

    // Quiz attempts

    private RoomPathwaysRepository repositoryWith(QuizAttemptDao quizAttemptDao) {
        Executor direct = Runnable::run;
        return new RoomPathwaysRepository(programDao, courseDao, analyticsDao, requirementDao,
                quizAttemptDao, direct, direct);
    }

    private static QuizAttempt sampleAttempt(String topProgramId) {
        java.util.Map<String, Integer> scores = new java.util.LinkedHashMap<>();
        scores.put(ProgramTag.TECH, 90);
        scores.put(ProgramTag.DATA, 60);
        return new QuizAttempt(1234L, new int[] {4, 4}, scores,
                Collections.singletonList(new ProgramMatch(topProgramId, 80)), null);
    }

    @Test
    public void saveQuizAttempt_insertsTheAttemptAndReturnsItsId() {
        QuizAttemptDao dao = mock(QuizAttemptDao.class);
        QuizAttempt attempt = sampleAttempt("OPT_DATA_ANALYTICS");
        when(dao.insert(attempt)).thenReturn(7L);

        AtomicReference<Long> saved = new AtomicReference<>();
        repositoryWith(dao).saveQuizAttempt(attempt, new DataCallback<Long>() {
            @Override public void onSuccess(Long id) { saved.set(id); }
            @Override public void onError(Exception e) { throw new AssertionError(e); }
        });
        verify(dao).insert(attempt);
        assertEquals(Long.valueOf(7L), saved.get());
    }

    @Test
    public void getQuizInsights_summarisesSavedAttemptsAndResolvesTheProgramTitle() {
        QuizAttemptDao dao = mock(QuizAttemptDao.class);
        when(programDao.getProgramCount()).thenReturn(8);
        when(requirementDao.countAllGroups()).thenReturn(1);
        when(dao.getAllSync()).thenReturn(Arrays.asList(
                sampleAttempt("OPT_DATA_ANALYTICS"), sampleAttempt("OPT_DATA_ANALYTICS")));
        when(programDao.getProgramByIdSync("OPT_DATA_ANALYTICS")).thenReturn(new Program(
                "OPT_DATA_ANALYTICS", "Data Analytics Option", "OPTION", "D", "", "DATA,TECH",
                2.0, 0, 0, 0));

        AtomicReference<QuizInsights> result = new AtomicReference<>();
        repositoryWith(dao).getQuizInsights(new DataCallback<QuizInsights>() {
            @Override public void onSuccess(QuizInsights insights) { result.set(insights); }
            @Override public void onError(Exception e) { throw new AssertionError(e); }
        });
        assertEquals(2, result.get().totalAttempts);
        assertEquals("TECH", result.get().mostCommonStrongestTag);
        assertEquals("Data Analytics Option", result.get().mostCommonTopProgramTitle);
        assertEquals(90, (int) result.get().averageTagScores.get(ProgramTag.TECH));
    }

    @Test
    public void resetDemoData_alsoClearsSavedQuizAttempts() {
        QuizAttemptDao dao = mock(QuizAttemptDao.class);
        repositoryWith(dao).resetDemoData(new DataCallback<Void>() {
            @Override public void onSuccess(Void result) {}
            @Override public void onError(Exception e) { throw new AssertionError(e); }
        });
        verify(dao).deleteAll();
    }

    @Test
    public void quizAttemptCallsReportAnErrorWhenNoStoreIsConfigured() {
        AtomicReference<Exception> error = new AtomicReference<>();
        repository.saveQuizAttempt(sampleAttempt("X"), new DataCallback<Long>() {
            @Override public void onSuccess(Long id) { throw new AssertionError("should fail"); }
            @Override public void onError(Exception e) { error.set(e); }
        });
        assertNotNull(error.get());
    }
}
