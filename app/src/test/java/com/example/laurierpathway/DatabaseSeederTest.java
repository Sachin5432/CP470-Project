package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.example.laurierpathway.data.db.AnalyticsDao;
import com.example.laurierpathway.data.db.CourseDao;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.db.ProgramDao;
import com.example.laurierpathway.data.model.AnalyticsSummary;
import com.example.laurierpathway.data.model.CareerOutcome;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramCourseCrossRef;
import com.example.laurierpathway.data.model.ProgramTag;
import com.example.laurierpathway.data.model.ProgramWithDetails;
import com.example.laurierpathway.data.model.StudentBookmark;
import com.example.laurierpathway.data.model.StudentCourseProgress;

import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class DatabaseSeederTest {

    @Test
    public void seed_populatesEightLaurierProgramsNormalizedCoursesAndBaselineStudentState() {
        ProgramDao programDao = mock(ProgramDao.class);
        CourseDao courseDao = mock(CourseDao.class);
        AnalyticsDao analyticsDao = mock(AnalyticsDao.class);

        DatabaseSeeder.seed(programDao, courseDao, analyticsDao);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Program>> programsCaptor = ArgumentCaptor.forClass(List.class);
        verify(programDao).insertPrograms(programsCaptor.capture());
        List<Program> programs = programsCaptor.getValue();
        assertEquals(8, programs.size());

        boolean hasDataAnalytics = false;
        for (Program p : programs) {
            assertNotNull(p.programId);
            assertNotNull(p.title);
            assertNotNull(p.type);
            assertNotNull(p.tags);
            assertTrue(p.totalCreditsRequired > 0);
            if ("MINOR_DATA_ANALYTICS".equals(p.programId)) {
                hasDataAnalytics = true;
                assertTrue(p.tags.contains(ProgramTag.DATA));
            }
        }
        assertTrue(hasDataAnalytics);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Course>> coursesCaptor = ArgumentCaptor.forClass(List.class);
        verify(courseDao).insertCourses(coursesCaptor.capture());
        List<Course> courses = coursesCaptor.getValue();
        assertFalse(courses.isEmpty());

        // Ensure no duplicate course codes in normalized courses table
        Set<String> uniqueCodes = new HashSet<>();
        for (Course c : courses) {
            assertTrue("Duplicate course code: " + c.courseCode, uniqueCodes.add(c.courseCode));
            assertEquals(0.5, c.credits, 0.001);
        }

        verify(programDao).insertCrossRefs(anyList());
        verify(programDao).insertCareerOutcomes(anyList());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StudentCourseProgress>> progressCaptor = ArgumentCaptor.forClass(List.class);
        verify(courseDao).insertCourseProgressList(progressCaptor.capture());
        List<StudentCourseProgress> progressList = progressCaptor.getValue();
        assertEquals(3, progressList.size());
        Set<String> completedCodes = new HashSet<>();
        for (StudentCourseProgress scp : progressList) {
            if (scp.isCompleted) {
                completedCodes.add(scp.courseCode);
            }
        }
        assertTrue(completedCodes.contains("CP104"));
        assertTrue(completedCodes.contains("CP164"));
        assertTrue(completedCodes.contains("MA122"));

        ArgumentCaptor<StudentBookmark> bookmarkCaptor = ArgumentCaptor.forClass(StudentBookmark.class);
        verify(programDao).insertBookmark(bookmarkCaptor.capture());
        assertEquals("MINOR_DATA_ANALYTICS", bookmarkCaptor.getValue().programId);
    }

    @Test
    public void compositeDtos_holdExpectedFields() {
        Program p = new Program("MINOR_UX", "User Experience Design Minor", "MINOR",
                "User Experience Design", "Human-centered design minor.",
                ProgramTag.DESIGN + "," + ProgramTag.TECH, 3.0, 20, 12, 8);
        Course c = new Course("UX100", "Design Thinking I", 0.5);
        ProgramCourseCrossRef ref = new ProgramCourseCrossRef("MINOR_UX", "UX100", true);
        CareerOutcome outcome = new CareerOutcome("MINOR_UX", "UX Researcher", "Product & Tech");

        ProgramWithDetails details = new ProgramWithDetails();
        details.program = p;
        details.courses = List.of(c);
        details.careerOutcomes = List.of(outcome);
        details.completedCourseCodes = Set.of("CP104");
        details.isBookmarked = true;

        assertEquals("MINOR_UX", details.program.programId);
        assertEquals("UX100", ref.courseCode);
        assertTrue(details.isBookmarked);

        AnalyticsSummary summary = new AnalyticsSummary(List.of(p), List.of(p), List.of(p));
        assertEquals(1, summary.mostViewed.size());
        assertEquals(1, summary.mostRecommended.size());
        assertEquals(1, summary.mostBookmarked.size());
    }
}
