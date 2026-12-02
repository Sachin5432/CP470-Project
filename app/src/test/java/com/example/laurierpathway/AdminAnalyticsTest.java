package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.content.SharedPreferences;

import com.example.laurierpathway.controller.QuizInsightsCalculator;
import com.example.laurierpathway.controller.SessionRoleManager;
import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.EnrollmentDao;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.db.QuizAttemptDao;
import com.example.laurierpathway.data.db.RequirementDao;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.EnrollmentOverview;
import com.example.laurierpathway.data.model.FacultyEnrollment;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramEnrollment;
import com.example.laurierpathway.data.model.ProgramMatch;
import com.example.laurierpathway.data.model.ProgramTag;
import com.example.laurierpathway.data.model.QuizAttempt;
import com.example.laurierpathway.data.model.QuizInsights;
import com.example.laurierpathway.data.repository.DataCallback;
import com.example.laurierpathway.data.repository.RoomPathwaysRepository;

import com.example.laurierpathway.data.db.DatabaseSeeder;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Unit tests for Teammate E's Admin Analytics component (#10), covering role guarding,
 * PIN verification, quiz insights calculation, analytics summaries, and fallback placeholder data.
 */
public class AdminAnalyticsTest {

    private SharedPreferences mockPrefs;
    private SharedPreferences.Editor mockEditor;
    private SessionRoleManager roleManager;

    @Before
    public void setUp() {
        Context mockContext = mock(Context.class);
        mockPrefs = mock(SharedPreferences.class);
        mockEditor = mock(SharedPreferences.Editor.class);

        when(mockContext.getSharedPreferences(anyString(), anyInt())).thenReturn(mockPrefs);
        when(mockPrefs.edit()).thenReturn(mockEditor);
        when(mockEditor.putString(anyString(), anyString())).thenReturn(mockEditor);

        roleManager = new SessionRoleManager(mockContext);

        DatabaseSeeder.setCatalogSource(fileName -> {
            String contents = "";
            switch (fileName) {
                case DatabaseSeeder.FILE_PROGRAMS:
                    contents = "programId,title,type,department,description,tags,totalCreditsRequired\n"
                            + "MAJ_BBA,Honours Business Administration BBA,MAJOR,SBE,Desc,BUSINESS,20.0\n";
                    break;
                case DatabaseSeeder.FILE_COURSES:
                    contents = "courseCode,title,credits\nBU111,Understanding Business,0.5\n";
                    break;
                case DatabaseSeeder.FILE_PROGRAM_COURSES:
                    contents = "programId,courseCode,isRequired\nMAJ_BBA,BU111,1\n";
                    break;
                case DatabaseSeeder.FILE_REQUIREMENT_GROUPS:
                    contents = "programId,groupId,sortOrder,ruleType,creditsNeeded,subject,minLevel,maxLevel,label\n"
                            + "MAJ_BBA,G01,1,REQUIRED,0.5,,0,0,Intro\n";
                    break;
                case DatabaseSeeder.FILE_REQUIREMENT_GROUP_COURSES:
                    contents = "groupId,courseCode\nG01,BU111\n";
                    break;
            }
            return new ByteArrayInputStream(contents.getBytes(StandardCharsets.UTF_8));
        });
    }

    @After
    public void tearDown() {
        DatabaseSeeder.setCatalogSource(null);
    }

    // Role Guarding Tests

    @Test
    public void verifyAdminPin_accepts1911WithWhitespaceAndRejectsOthers() {
        assertTrue(SessionRoleManager.verifyAdminPin("1911"));
        assertTrue(SessionRoleManager.verifyAdminPin("  1911\t"));
        assertFalse(SessionRoleManager.verifyAdminPin("0000"));
        assertFalse(SessionRoleManager.verifyAdminPin("admin"));
        assertFalse(SessionRoleManager.verifyAdminPin(""));
        assertFalse(SessionRoleManager.verifyAdminPin(null));
    }

    @Test
    public void roleManager_defaultsToStudentAndGuardsAdminAccess() {
        when(mockPrefs.getString(eq(SessionRoleManager.KEY_ROLE), eq(SessionRoleManager.ROLE_STUDENT)))
                .thenReturn(SessionRoleManager.ROLE_STUDENT);

        assertEquals(SessionRoleManager.ROLE_STUDENT, roleManager.getRole());
        assertFalse(roleManager.isAdmin());
    }

    @Test
    public void roleManager_authenticateAdminSetsRoleOnCorrectPin() {
        assertFalse(roleManager.authenticateAdmin("wrong"));
        assertFalse(roleManager.isAdmin());

        assertTrue(roleManager.authenticateAdmin("1911"));
        verify(mockEditor).putString(SessionRoleManager.KEY_ROLE, SessionRoleManager.ROLE_ADMIN);
        verify(mockEditor).apply();
    }

    @Test
    public void roleManager_switchRoleUpdatesPreference() {
        roleManager.setRole(SessionRoleManager.ROLE_STUDENT);
        verify(mockEditor).putString(SessionRoleManager.KEY_ROLE, SessionRoleManager.ROLE_STUDENT);
        verify(mockEditor).apply();
    }

    // Quiz Insights Calculator Tests

    private static QuizAttempt createAttempt(long timestamp, String presetKey, Map<String, Integer> scores, String topProgramId) {
        List<ProgramMatch> matches = new ArrayList<>();
        if (topProgramId != null) {
            matches.add(new ProgramMatch(topProgramId, 90));
        }
        return new QuizAttempt(timestamp, new int[]{4, 4, 3, 2}, scores, matches, presetKey);
    }

    @Test
    public void quizInsightsCalculator_handlesEmptyAndNullAttempts() {
        QuizInsights nullInsights = QuizInsightsCalculator.calculate(null);
        assertNotNull(nullInsights);
        assertTrue(nullInsights.isEmpty());
        assertEquals(0, nullInsights.totalAttempts);

        QuizInsights emptyInsights = QuizInsightsCalculator.calculate(Collections.emptyList());
        assertNotNull(emptyInsights);
        assertTrue(emptyInsights.isEmpty());
        assertEquals(0, emptyInsights.totalAttempts);
    }

    @Test
    public void quizInsightsCalculator_computesAveragesAndTopInterestCorrectly() {
        Map<String, Integer> scores1 = new HashMap<>();
        scores1.put(ProgramTag.TECH, 100);
        scores1.put(ProgramTag.DATA, 80);

        Map<String, Integer> scores2 = new HashMap<>();
        scores2.put(ProgramTag.TECH, 80);
        scores2.put(ProgramTag.DATA, 60);

        QuizAttempt attempt1 = createAttempt(1000L, "TECH", scores1, "MAJ_CS");
        QuizAttempt attempt2 = createAttempt(2000L, null, scores2, "MAJ_CS");

        QuizInsights insights = QuizInsightsCalculator.calculate(Arrays.asList(attempt1, attempt2));

        assertFalse(insights.isEmpty());
        assertEquals(2, insights.totalAttempts);
        assertEquals(1, insights.presetAttempts);
        assertEquals(2000L, insights.lastTakenAt);
        assertEquals(ProgramTag.TECH, insights.mostCommonStrongestTag);
        assertEquals(2, insights.mostCommonStrongestTagCount);
        assertEquals("MAJ_CS", insights.mostCommonTopProgramId);
        assertEquals(2, insights.mostCommonTopProgramCount);

        // Score averages: TECH = (100+80)/2 = 90, DATA = (80+60)/2 = 70
        assertEquals(Integer.valueOf(90), insights.averageTagScores.get(ProgramTag.TECH));
        assertEquals(Integer.valueOf(70), insights.averageTagScores.get(ProgramTag.DATA));
    }

    // Analytics Summary Tests

    @Test
    public void analyticsSummary_holdsRankedProgramLists() {
        Program p1 = new Program("MAJ_BBA", "Business", "MAJOR", "SBE", "", "", 20.0, 150, 80, 45);
        Program p2 = new Program("MAJ_CS", "Computer Science", "MAJOR", "Science", "", "", 20.0, 120, 60, 30);

        AnalyticsSummary summary = new AnalyticsSummary(
                Collections.singletonList(p1),
                Collections.singletonList(p2),
                Collections.singletonList(p1)
        );

        assertNotNull(summary.mostViewed);
        assertEquals(1, summary.mostViewed.size());
        assertEquals("MAJ_BBA", summary.mostViewed.get(0).programId);

        assertNotNull(summary.mostRecommended);
        assertEquals(1, summary.mostRecommended.size());
        assertEquals("MAJ_CS", summary.mostRecommended.get(0).programId);

        assertNotNull(summary.mostBookmarked);
        assertEquals(1, summary.mostBookmarked.size());
        assertEquals("MAJ_BBA", summary.mostBookmarked.get(0).programId);
    }

    // Repository Reset Demo Data & Placeholder Fallback Tests

    @Test
    public void repository_resetDemoDataClearsQuizAttemptsAndReseeds() {
        ProgramDao mockProgramDao = mock(ProgramDao.class);
        CourseDao mockCourseDao = mock(CourseDao.class);
        AnalyticsDao mockAnalyticsDao = mock(AnalyticsDao.class);
        RequirementDao mockRequirementDao = mock(RequirementDao.class);
        QuizAttemptDao mockQuizAttemptDao = mock(QuizAttemptDao.class);

        Executor directExecutor = Runnable::run;
        RoomPathwaysRepository repository = new RoomPathwaysRepository(
                mockProgramDao, mockCourseDao, mockAnalyticsDao, mockRequirementDao,
                mockQuizAttemptDao, directExecutor, directExecutor
        );

        AtomicReference<Boolean> successRef = new AtomicReference<>(false);
        repository.resetDemoData(new DataCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                successRef.set(true);
            }

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });

        assertTrue(successRef.get());
        verify(mockQuizAttemptDao).deleteAll();
    }

    @Test
    public void repository_getEnrollmentOverviewProvidesPlaceholderAnalytics() {
        ProgramDao mockProgramDao = mock(ProgramDao.class);
        CourseDao mockCourseDao = mock(CourseDao.class);
        AnalyticsDao mockAnalyticsDao = mock(AnalyticsDao.class);
        RequirementDao mockRequirementDao = mock(RequirementDao.class);
        QuizAttemptDao mockQuizAttemptDao = mock(QuizAttemptDao.class);
        EnrollmentDao mockEnrollmentDao = mock(EnrollmentDao.class);

        FacultyEnrollment fac = new FacultyEnrollment();
        fac.faculty = "SBE";
        fac.undergradFullTime = 3000;
        fac.undergradPartTime = 200;
        fac.undergradTotal = 3200;
        fac.graduateTotal = 300;
        fac.total = 3500;

        ProgramEnrollment pe = new ProgramEnrollment();
        pe.programId = "MAJ_BBA";
        pe.students = 3467;

        when(mockEnrollmentDao.getFacultiesSync()).thenReturn(Collections.singletonList(fac));
        when(mockEnrollmentDao.getAllProgramsSync()).thenReturn(Collections.singletonList(pe));

        Program p = new Program("MAJ_BBA", "Honours Business Administration BBA", "MAJOR", "SBE", "", "", 20.0, 0, 0, 0);
        when(mockProgramDao.getAllProgramsSync()).thenReturn(Collections.singletonList(p));

        Executor directExecutor = Runnable::run;
        RoomPathwaysRepository repository = new RoomPathwaysRepository(
                mockProgramDao, mockCourseDao, mockAnalyticsDao, mockRequirementDao,
                mockQuizAttemptDao, mockEnrollmentDao, directExecutor, directExecutor
        );

        AtomicReference<EnrollmentOverview> overviewRef = new AtomicReference<>();
        repository.getEnrollmentOverview(new DataCallback<EnrollmentOverview>() {
            @Override
            public void onSuccess(EnrollmentOverview overview) {
                overviewRef.set(overview);
            }

            @Override
            public void onError(Exception e) {
                throw new AssertionError(e);
            }
        });

        EnrollmentOverview overview = overviewRef.get();
        assertNotNull(overview);
        assertFalse(overview.isEmpty());
        assertEquals(3500, overview.totalStudents);
        assertEquals(1, overview.popularMajors.size());
        assertEquals("Honours Business Administration BBA", overview.popularMajors.get(0).title);
    }
}
