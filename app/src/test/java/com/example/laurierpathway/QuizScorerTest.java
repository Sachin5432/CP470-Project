package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizQuestionBank.Item;
import com.example.laurierpathway.controller.QuizQuestionBank.Kind;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.CourseMatch;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Tests for the quiz scoring (Issue #4).
 *
 * The worked numbers below depend on how many questions each tag has (each tag has
 * 3 activities): DESIGN 4 (Visual Arts + 3); TECH 5 (Computer Science, Engineering or
 * Technology + 3); DATA 5 (Mathematics, Data Management + 3); BUSINESS 5 (Business or
 * Economics, Accounting + 3); SCIENCE 5 (Physics, Chemistry + 3); HEALTH 5 (Biology,
 * Health and PE + 3); ARTS 6 (English, History, Philosophy + 3).
 */
public class QuizScorerTest {

    // Helpers

    private static int[] uniform(int value) {
        int[] responses = new int[QuizScorer.ITEM_COUNT];
        Arrays.fill(responses, value);
        return responses;
    }

    /** Sets every item of the named tags to value, leaving the rest at 0. */
    private static int[] onlyTags(int value, String... tags) {
        int[] responses = new int[QuizScorer.ITEM_COUNT];
        for (String tag : tags) {
            for (Item item : QuizQuestionBank.itemsForTag(tag)) responses[item.id] = value;
        }
        return responses;
    }

    private static int subjectId(String name) {
        for (Item item : QuizQuestionBank.itemsOfKind(Kind.SUBJECT)) {
            if (item.text.equals(name)) return item.id;
        }
        throw new AssertionError("no subject " + name);
    }

    /** Sets a tag's activity items (not its subjects) to value. */
    private static void activities(int[] r, String tag, int value) {
        for (Item item : QuizQuestionBank.itemsForTag(tag)) {
            if (!item.isSubject()) r[item.id] = value;
        }
    }

    private static Program program(String id, String tags) {
        return new Program(id, id, "MINOR", "Dept", "Desc", tags, 3.0, 0, 0, 0);
    }

    private static List<Program> samplePrograms() {
        return Arrays.asList(
                program("OPT_DATA_ANALYTICS",     "DATA,TECH"),
                program("MINOR_UX",               "DESIGN,TECH"),
                program("MINOR_COMPUTER_SCIENCE", "TECH,DATA"),
                program("MINOR_MATHEMATICS",      "DATA,TECH"),
                program("MINOR_STATISTICS",       "DATA,SCIENCE"),
                program("MINOR_HEALTH_SCIENCES",  "HEALTH,SCIENCE"),
                program("MINOR_ENTREPRENEURSHIP", "BUSINESS,DATA"),
                program("MINOR_ENGLISH",          "ARTS"));
    }

    // Step 1

    @Test
    public void uniformAnswersGiveUniformTagScores() {
        for (int value = 0; value <= 4; value++) {
            for (int score : QuizScorer.toInterest(uniform(value)).values()) {
                assertEquals(value * 25, score);
            }
        }
    }

    @Test
    public void interestMapListsEveryTagInCanonicalOrder() {
        assertEquals(Arrays.asList(QuizQuestionBank.TAG_ORDER),
                new ArrayList<>(QuizScorer.toInterest(uniform(1)).keySet()));
    }

    @Test
    public void subjectStrengthAndActivitiesBothFeedTheTag() {
        // TECH = Computer Science 4 + Engineering 0 + three activities (2, 2, 2) = 10 of 20 = 50
        int[] r = uniform(0);
        r[subjectId("Computer Science")] = 4;
        activities(r, "TECH", 2);
        assertEquals(50, (int) QuizScorer.toInterest(r).get("TECH"));
    }

    @Test
    public void notTakenSubjectIsLeftOutRatherThanCountedAsWeak() {
        int[] r = uniform(4);
        r[subjectId("Philosophy")] = QuizQuestionBank.NOT_TAKEN;
        assertEquals("skipping Philosophy must not lower ARTS",
                100, (int) QuizScorer.toInterest(r).get("ARTS"));

        r[subjectId("Philosophy")] = 0;
        assertEquals("a weak Philosophy mark does lower it: 20 of 24 -> 83.3",
                83, (int) QuizScorer.toInterest(r).get("ARTS"));
    }

    @Test
    public void notTakenShrinksTheDenominator() {
        // ARTS without Philosophy: English 0 + History 4 + activities 4,4,4 = 16 of 20 = 80
        int[] r = uniform(4);
        r[subjectId("Philosophy")] = QuizQuestionBank.NOT_TAKEN;
        r[subjectId("English")] = 0;
        assertEquals(80, (int) QuizScorer.toInterest(r).get("ARTS"));
    }

    @Test
    public void everySubjectNotTakenStillScoresFromActivities() {
        int[] r = uniform(0);
        for (Item item : QuizQuestionBank.itemsOfKind(Kind.SUBJECT)) {
            r[item.id] = QuizQuestionBank.NOT_TAKEN;
        }
        activities(r, "SCIENCE", 4);
        Map<String, Integer> interest = QuizScorer.toInterest(r);
        assertEquals(100, (int) interest.get("SCIENCE"));
        assertEquals(0, (int) interest.get("ARTS"));
    }

    @Test
    public void tagScoresRoundHalfUp() {
        // DESIGN: Visual Arts 2 + activities 0,0,0 = 2 of 16 = 12.5 -> 13
        int[] r = uniform(0);
        r[subjectId("Visual Arts or Design")] = 2;
        assertEquals(13, (int) QuizScorer.toInterest(r).get("DESIGN"));
    }

    // Step 2

    @Test
    public void workedExampleMatchesTheDocumentedPercentages() {
        int[] r = onlyTags(4, "TECH", "DATA");
        assertEquals(100, QuizScorer.matchPercent(r, "TECH,DATA"));
        assertEquals(50,  QuizScorer.matchPercent(r, "DESIGN,TECH"));
        assertEquals(0,   QuizScorer.matchPercent(r, "ARTS"));
        assertEquals(33,  QuizScorer.matchPercent(r, "TECH,ARTS,HEALTH"));
    }

    @Test
    public void programMatchIsTheAverageOfItsTagScoresRoundedHalfUp() {
        // DESIGN: Visual Arts 4 + activities 3,3,3 = 13 of 16 = 81.25 -> 81; TECH 0
        // -> (81 + 0) / 2 = 40.5 -> 41
        int[] r = uniform(0);
        r[subjectId("Visual Arts or Design")] = 4;
        activities(r, "DESIGN", 3);
        assertEquals(81, (int) QuizScorer.toInterest(r).get("DESIGN"));
        assertEquals(41, QuizScorer.matchPercent(r, "DESIGN,TECH"));
    }

    @Test
    public void everyProgramScoresOneHundredFiftyAndZeroOnUniformInput() {
        for (Program p : samplePrograms()) {
            assertEquals(100, QuizScorer.matchPercent(uniform(4), p.tags));
            assertEquals(50,  QuizScorer.matchPercent(uniform(2), p.tags));
            assertEquals(0,   QuizScorer.matchPercent(uniform(0), p.tags));
        }
    }

    @Test
    public void tagStringParsingIsForgiving() {
        int[] r = onlyTags(4, "TECH", "DATA");
        assertEquals(100, QuizScorer.matchPercent(r, "TECH;DATA"));
        assertEquals(100, QuizScorer.matchPercent(r, " tech , data "));
        assertEquals(100, QuizScorer.matchPercent(r, "TECH,"));
        assertEquals(100, QuizScorer.matchPercent(r, "TECH,TECH"));
    }

    @Test
    public void unusableTagStringsScoreZeroWithoutThrowing() {
        int[] r = uniform(4);
        assertEquals(0, QuizScorer.matchPercent(r, null));
        assertEquals(0, QuizScorer.matchPercent(r, ""));
        assertEquals(0, QuizScorer.matchPercent(r, "GARBAGE"));
        assertEquals(0, QuizScorer.matchPercent(r, ",,;,"));
        assertEquals(100, QuizScorer.matchPercent(r, "TECH,NOT_A_TAG"));
    }

    // Bad answers

    @Test(expected = IllegalArgumentException.class)
    public void nullResponsesThrow() {
        QuizScorer.toInterest(null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void tooFewResponsesThrow() {
        QuizScorer.toInterest(new int[34]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void theOldTwentyFiveItemArrayIsRejected() {
        QuizScorer.toInterest(new int[25]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void theOldFiftySixItemArrayIsRejected() {
        QuizScorer.toInterest(new int[56]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void responseAboveFourThrows() {
        int[] r = uniform(0);
        r[QuizScorer.ITEM_COUNT - 1] = 5;
        QuizScorer.toInterest(r);
    }

    @Test(expected = IllegalArgumentException.class)
    public void unansweredSentinelIsRejected() {
        int[] r = uniform(2);
        r[0] = QuizQuestionBank.UNANSWERED;
        QuizScorer.toInterest(r);
    }

    @Test(expected = IllegalArgumentException.class)
    public void notTakenOnAnActivityItemIsRejected() {
        int[] r = uniform(2);
        r[QuizQuestionBank.itemsOfKind(Kind.ACTIVITY).get(0).id] = QuizQuestionBank.NOT_TAKEN;
        QuizScorer.toInterest(r);
    }

    // Step 3

    @Test
    public void rankProgramsReturnsEveryProgramSortedDescending() {
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(onlyTags(4, "DATA"), samplePrograms());
        assertEquals(samplePrograms().size(), ranked.size());
        for (int i = 0; i + 1 < ranked.size(); i++) {
            assertTrue(ranked.get(i).matchPercent >= ranked.get(i + 1).matchPercent);
        }
        assertEquals(3, QuizScorer.topPrograms(onlyTags(4, "DATA"), samplePrograms(), 3).size());
        assertTrue(QuizScorer.topPrograms(uniform(1), samplePrograms(), 0).isEmpty());
    }

    @Test
    public void strongInMathsAndComputingGetsTheTechAndDataProgramsFirst() {
        // Subject strengths alone (activities neutral) should still steer the ranking.
        int[] r = uniform(2);
        r[subjectId("Mathematics")] = 4;
        r[subjectId("Computer Science")] = 4;
        List<ProgramMatch> top3 = QuizScorer.topPrograms(r, samplePrograms(), 3);
        Set<String> ids = new HashSet<>();
        for (ProgramMatch m : top3) ids.add(m.programId);
        assertEquals(new HashSet<>(Arrays.asList(
                "MINOR_COMPUTER_SCIENCE", "MINOR_MATHEMATICS", "OPT_DATA_ANALYTICS")), ids);
    }

    @Test
    public void healthStudentGetsHealthSciencesFirst() {
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(
                onlyTags(4, "SCIENCE", "HEALTH"), samplePrograms());
        assertEquals("MINOR_HEALTH_SCIENCES", ranked.get(0).programId);
        assertEquals(100, ranked.get(0).matchPercent);
    }

    @Test
    public void tiesBreakOnFirstTagInterestBeforeAlphabet() {
        int[] r = uniform(0);
        for (Item i : QuizQuestionBank.itemsForTag("DESIGN")) r[i.id] = 4;   // 100
        for (Item i : QuizQuestionBank.itemsForTag("ARTS"))   r[i.id] = 2;   // 50
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(r, Arrays.asList(
                program("ZZ_DESIGN_FIRST", "DESIGN,ARTS"),
                program("AA_ARTS_FIRST",   "ARTS,DESIGN")));
        assertEquals(75, ranked.get(0).matchPercent);
        assertEquals(75, ranked.get(1).matchPercent);
        assertEquals("ZZ_DESIGN_FIRST", ranked.get(0).programId);
    }

    @Test
    public void identicalTagsFallBackToProgramId() {
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(uniform(3),
                Arrays.asList(program("ZZ_LATER", "ARTS"), program("AA_FIRST", "ARTS")));
        assertEquals("AA_FIRST", ranked.get(0).programId);
    }

    @Test
    public void rankingIsDeterministic() {
        int[] r = onlyTags(4, "TECH", "DATA");
        assertEquals(QuizScorer.rankPrograms(r, samplePrograms()).toString(),
                QuizScorer.rankPrograms(r, samplePrograms()).toString());
    }

    @Test
    public void emptyAndNullProgramListsGiveEmptyResults() {
        int[] r = uniform(4);
        assertTrue(QuizScorer.rankPrograms(r, new ArrayList<Program>()).isEmpty());
        assertTrue(QuizScorer.rankPrograms(r, null).isEmpty());
        assertTrue(QuizScorer.rankPrograms(r, Collections.<Program>singletonList(null)).isEmpty());
    }

    // Courses

    private static List<Course> sampleCourses() {
        return Arrays.asList(
                new Course("CP470",  "Android Programming", 0.5),
                new Course("UX100",  "Design Thinking I",   0.5),
                new Course("EN101",  "Good Stories",        0.5),
                new Course("KP100",  "Physical Literacy",   0.5),
                new Course("ZZZ999", "Unknown Subject",     0.5));
    }

    @Test
    public void coursesAreScoredFromTheirSubjectPrefix() {
        List<CourseMatch> ranked = QuizScorer.rankCourses(onlyTags(4, "TECH", "DATA"), sampleCourses());
        assertEquals(5, ranked.size());
        assertEquals("CP470", ranked.get(0).courseCode);
        assertEquals(100, ranked.get(0).matchPercent);
        assertEquals("UX100", ranked.get(1).courseCode);
        assertEquals(50, ranked.get(1).matchPercent);
    }

    @Test
    public void courseWithAnUnknownSubjectScoresZeroInsteadOfCrashing() {
        for (CourseMatch m : QuizScorer.rankCourses(uniform(4), sampleCourses())) {
            if ("ZZZ999".equals(m.courseCode)) {
                assertEquals(0, m.matchPercent);
                return;
            }
        }
        fail("the unknown-subject course should still appear in the results");
    }

    @Test
    public void suggestNextCoursesSkipsCompletedOnesAndHandlesEdgeCases() {
        Set<String> completed = new HashSet<>(Collections.singletonList("CP470"));
        List<CourseMatch> next = QuizScorer.suggestNextCourses(
                onlyTags(4, "TECH", "DATA"), sampleCourses(), completed, 3);
        assertEquals(3, next.size());
        for (CourseMatch m : next) assertFalse("CP470".equals(m.courseCode));

        int[] r = uniform(4);
        assertTrue(QuizScorer.suggestNextCourses(r, sampleCourses(), null, 0).isEmpty());
        assertTrue(QuizScorer.suggestNextCourses(r, null, null, 3).isEmpty());
    }

    // What the results screen shows

    @Test
    public void strongestTagsReportsTheTopInterestsInOrder() {
        int[] r = uniform(0);
        for (Item i : QuizQuestionBank.itemsForTag("DESIGN")) r[i.id] = 4;
        for (Item i : QuizQuestionBank.itemsForTag("ARTS"))   r[i.id] = 2;
        List<String> strongest = QuizScorer.strongestTags(r, 3);
        assertEquals("DESIGN", strongest.get(0));
        assertEquals("ARTS",   strongest.get(1));
        assertTrue(QuizScorer.strongestTags(r, 0).isEmpty());
        assertEquals(7, QuizScorer.strongestTags(r, 99).size());
    }

    @Test
    public void tagPercentReadsTheInterestMap() {
        Map<String, Integer> interest = QuizScorer.toInterest(uniform(2));
        assertEquals(50, QuizScorer.tagPercent(interest, "ARTS"));
        assertEquals(0,  QuizScorer.tagPercent(interest, "NOT_A_TAG"));
        assertEquals(0,  QuizScorer.tagPercent(null, "TECH"));
    }

    @Test
    public void strongSubjectsListsStrongOrBetterStrongestFirst() {
        int[] r = uniform(0);
        r[subjectId("Physics")] = 3;
        r[subjectId("Computer Science")] = 4;
        r[subjectId("Mathematics")] = 4;
        r[subjectId("English")] = 2;                                   // not strong enough
        r[subjectId("Philosophy")] = QuizQuestionBank.NOT_TAKEN;       // never listed

        assertEquals(Arrays.asList("Mathematics", "Computer Science", "Physics"),
                QuizScorer.strongSubjects(r, 10));
        assertEquals(Arrays.asList("Mathematics", "Computer Science"),
                QuizScorer.strongSubjects(r, 2));
        assertTrue(QuizScorer.strongSubjects(uniform(2), 5).isEmpty());
    }
}
