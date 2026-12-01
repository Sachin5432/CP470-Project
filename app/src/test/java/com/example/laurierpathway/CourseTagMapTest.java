package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.controller.CourseTagMap;
import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizScorer;

import org.junit.Test;

import java.util.List;

/** Tests for turning a course's subject letters into interest tags. */
public class CourseTagMapTest {

    @Test
    public void subjectIsTheLeadingLettersOfTheCourseCode() {
        assertEquals("CP",   CourseTagMap.subjectOf("CP104"));
        assertEquals("CP",   CourseTagMap.subjectOf("CP470"));
        assertEquals("SOJE", CourseTagMap.subjectOf("SOJE100"));
        assertEquals("MUPS", CourseTagMap.subjectOf("MUPS121"));
        assertEquals("UX",   CourseTagMap.subjectOf("ux100"));
    }

    @Test
    public void malformedCodesYieldAnEmptySubject() {
        assertEquals("", CourseTagMap.subjectOf(null));
        assertEquals("", CourseTagMap.subjectOf(""));
        assertEquals("", CourseTagMap.subjectOf("123"));
        assertEquals("", CourseTagMap.subjectOf("  CP104"));
    }

    @Test
    public void knownSubjectsMapToTags() {
        assertEquals("TECH,DATA", CourseTagMap.tagsForCourse("CP470"));
        assertTrue(CourseTagMap.tagsForCourse("UX100").contains("DESIGN"));
        assertTrue(CourseTagMap.tagsForCourse("KP100").contains("HEALTH"));
        assertTrue(CourseTagMap.tagsForCourse("BU111").contains("BUSINESS"));
        assertEquals("ARTS", CourseTagMap.tagsForCourse("EN101"));
    }

    @Test
    public void unknownSubjectsReturnEmptyRatherThanNull() {
        assertEquals("", CourseTagMap.tagsForCourse("ZZZ999"));
        assertEquals("", CourseTagMap.tagsForCourse(null));
        assertEquals("", CourseTagMap.tagsForSubject("NOPE"));
        assertEquals("", CourseTagMap.tagsForSubject(null));
        assertFalse(CourseTagMap.isKnownSubject("NOPE"));
        assertTrue(CourseTagMap.isKnownSubject("CP"));
        assertTrue(CourseTagMap.isKnownSubject("cp"));
    }

    @Test
    public void mapCoversTheLaurierSubjectCodes() {
        assertTrue("expected broad subject coverage", CourseTagMap.size() >= 60);
    }

    @Test
    public void everyMappedSubjectProducesOnlyRecognisedTags() {
        String[] samples = {"CP104", "UX100", "BU111", "EN101", "KP100", "PS101", "MA103",
                            "BI110", "CH110", "HI102", "PO101", "MU180", "SOJE100", "SAFE210"};
        for (String code : samples) {
            String tags = CourseTagMap.tagsForCourse(code);
            assertFalse(code + " should map to at least one tag", tags.isEmpty());
            List<String> parsed = QuizScorer.parseTags(tags);
            assertFalse(code + " produced no recognised tag", parsed.isEmpty());
            for (String tag : parsed) {
                assertTrue(code + " produced unknown tag " + tag,
                        QuizQuestionBank.tagIndex(tag) >= 0);
            }
        }
    }
}
