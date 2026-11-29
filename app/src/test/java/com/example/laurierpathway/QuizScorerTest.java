package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.example.laurierpathway.controller.QuizQuestionBank;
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
 * Tests for the quiz matching logic (Issue #4).
 *
 * <p>Reference worked example used throughout: all 8 TECH items and all 8 DATA items
 * answered 4 ("strongly like"), everything else 0. That gives interest TECH=32, DATA=32 and
 * 0 for the other five tags, so a TECH,DATA program scores 100%, a DESIGN,TECH program
 * scores 50%, and an ARTS program scores 0%.
 */
public class QuizScorerTest {

    // ------------------------------------------------------------ helpers

    private static int[] uniform(int value) {
        int[] responses = new int[QuizScorer.ITEM_COUNT];
        Arrays.fill(responses, value);
        return responses;
    }

    /** Sets every item of the named tags to {@code value}, leaving the rest at 0. */
    private static int[] onlyTags(int value, String... tags) {
        int[] responses = new int[QuizScorer.ITEM_COUNT];
        for (String tag : tags) {
            for (QuizQuestionBank.Item item : QuizQuestionBank.itemsForTag(tag)) {
                responses[item.id] = value;
            }
        }
        return responses;
    }

    private static Program program(String id, String tags) {
        return new Program(id, id, "MINOR", "Dept", "Desc", tags, 3.0, 0, 0, 0);
    }

    /** The eight programs DatabaseSeeder actually loads. */
    private static List<Program> seededPrograms() {
        return Arrays.asList(
                program("MINOR_DATA_ANALYTICS", "DATA,TECH"),
                program("MINOR_UX",             "DESIGN,TECH,ARTS"),
                program("CONC_AI_ML",           "TECH,DATA"),
                program("CONC_SOFTWARE_ENG",    "TECH"),
                program("MINOR_MATH",           "DATA,SCIENCE"),
                program("MINOR_PSYCHOLOGY",     "SCIENCE,HEALTH"),
                program("OPT_ENTREPRENEURSHIP", "BUSINESS,DESIGN"),
                program("OPT_LEADERSHIP",       "BUSINESS,ARTS"));
    }

    // ------------------------------------------------------------ step 1

    @Test
    public void maxResponsesGiveFullInterestOnEveryTag() {
        Map<String, Integer> interest = QuizScorer.toInterest(uniform(4));
        assertEquals(7, interest.size());
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            assertEquals("wrong total for " + tag, 32, (int) interest.get(tag));
        }
        assertEquals(32, QuizScorer.MAX_PER_TAG);
    }

    @Test
    public void minResponsesGiveZeroInterest() {
        Map<String, Integer> interest = QuizScorer.toInterest(uniform(0));
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            assertEquals(0, (int) interest.get(tag));
        }
    }

    @Test
    public void midpointResponsesGiveHalfInterest() {
        Map<String, Integer> interest = QuizScorer.toInterest(uniform(2));
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            assertEquals(16, (int) interest.get(tag));
        }
    }

    @Test
    public void interestIsTalliedPerTagNotGlobally() {
        Map<String, Integer> interest = QuizScorer.toInterest(onlyTags(4, "TECH", "DATA"));
        assertEquals(32, (int) interest.get("TECH"));
        assertEquals(32, (int) interest.get("DATA"));
        assertEquals(0,  (int) interest.get("DESIGN"));
        assertEquals(0,  (int) interest.get("BUSINESS"));
        assertEquals(0,  (int) interest.get("SCIENCE"));
        assertEquals(0,  (int) interest.get("ARTS"));
        assertEquals(0,  (int) interest.get("HEALTH"));
    }

    // ------------------------------------------------------------ step 2

    @Test
    public void workedExampleMatchesTheDocumentedPercentages() {
        int[] r = onlyTags(4, "TECH", "DATA");
        assertEquals(100, QuizScorer.matchPercent(r, "TECH,DATA"));
        assertEquals(100, QuizScorer.matchPercent(r, "DATA,TECH"));
        assertEquals(100, QuizScorer.matchPercent(r, "TECH"));
        assertEquals(50,  QuizScorer.matchPercent(r, "DESIGN,TECH"));
        assertEquals(33,  QuizScorer.matchPercent(r, "DESIGN,TECH,ARTS"));
        assertEquals(0,   QuizScorer.matchPercent(r, "ARTS"));
        assertEquals(0,   QuizScorer.matchPercent(r, "SCIENCE,HEALTH"));
    }

    @Test
    public void halfStrengthOnOneTagHalvesThatTagsContribution() {
        int[] r = onlyTags(2, "TECH");
        assertEquals(50, QuizScorer.matchPercent(r, "TECH"));
        assertEquals(25, QuizScorer.matchPercent(r, "TECH,DATA"));
    }

    @Test
    public void everySeededProgramScoresOneHundredFiftyAndZeroOnUniformInput() {
        for (Program p : seededPrograms()) {
            assertEquals(p.programId + " on all-max", 100, QuizScorer.matchPercent(uniform(4), p.tags));
            assertEquals(p.programId + " on midpoint", 50, QuizScorer.matchPercent(uniform(2), p.tags));
            assertEquals(p.programId + " on all-min",   0, QuizScorer.matchPercent(uniform(0), p.tags));
        }
    }

    @Test
    public void tagStringParsingIsForgiving() {
        int[] r = onlyTags(4, "TECH", "DATA");
        assertEquals("comma",     100, QuizScorer.matchPercent(r, "TECH,DATA"));
        assertEquals("semicolon", 100, QuizScorer.matchPercent(r, "TECH;DATA"));
        assertEquals("spaces",    100, QuizScorer.matchPercent(r, " TECH , DATA "));
        assertEquals("lowercase", 100, QuizScorer.matchPercent(r, "tech,data"));
        assertEquals("trailing separator", 100, QuizScorer.matchPercent(r, "TECH,"));
        assertEquals("duplicate tag counted once", 100, QuizScorer.matchPercent(r, "TECH,TECH"));
    }

    @Test
    public void unusableTagStringsScoreZeroWithoutThrowing() {
        int[] r = uniform(4);
        assertEquals(0, QuizScorer.matchPercent(r, null));
        assertEquals(0, QuizScorer.matchPercent(r, ""));
        assertEquals(0, QuizScorer.matchPercent(r, "   "));
        assertEquals(0, QuizScorer.matchPercent(r, "GARBAGE"));
        assertEquals(0, QuizScorer.matchPercent(r, ",,;,"));
        // a mix of known and unknown uses only the known tag
        assertEquals(100, QuizScorer.matchPercent(r, "TECH,NOT_A_TAG"));
    }

    // ------------------------------------------------------------ validation

    @Test(expected = IllegalArgumentException.class)
    public void nullResponsesThrow() {
        QuizScorer.toInterest(null);
    }

    @Test(expected = IllegalArgumentException.class)
    public void tooFewResponsesThrow() {
        QuizScorer.toInterest(new int[55]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void tooManyResponsesThrow() {
        QuizScorer.toInterest(new int[57]);
    }

    @Test(expected = IllegalArgumentException.class)
    public void negativeResponseThrows() {
        int[] r = uniform(0);
        r[7] = -1;
        QuizScorer.toInterest(r);
    }

    @Test(expected = IllegalArgumentException.class)
    public void responseAboveFourThrows() {
        int[] r = uniform(0);
        r[55] = 5;
        QuizScorer.toInterest(r);
    }

    @Test
    public void unansweredSentinelIsRejected() {
        int[] r = uniform(2);
        r[0] = QuizQuestionBank.UNANSWERED;
        try {
            QuizScorer.toInterest(r);
            fail("an unanswered item should be rejected rather than scored");
        } catch (IllegalArgumentException expected) {
            // correct
        }
    }

    // ------------------------------------------------------------ step 3

    @Test
    public void rankProgramsReturnsEveryProgramSortedDescending() {
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(onlyTags(4, "TECH", "DATA"), seededPrograms());
        assertEquals(8, ranked.size());
        for (int i = 0; i + 1 < ranked.size(); i++) {
            assertTrue("not sorted descending at " + i,
                    ranked.get(i).matchPercent >= ranked.get(i + 1).matchPercent);
        }
    }

    @Test
    public void topProgramsRespectsItsLimit() {
        int[] r = onlyTags(4, "TECH", "DATA");
        assertEquals(3, QuizScorer.topPrograms(r, seededPrograms(), 3).size());
        assertEquals(0, QuizScorer.topPrograms(r, seededPrograms(), 0).size());
        assertEquals(0, QuizScorer.topPrograms(r, seededPrograms(), -5).size());
        assertEquals(8, QuizScorer.topPrograms(r, seededPrograms(), 99).size());
    }

    @Test
    public void techAndDataStudentGetsTheTechProgramsFirst() {
        List<ProgramMatch> top3 = QuizScorer.topPrograms(
                onlyTags(4, "TECH", "DATA"), seededPrograms(), 3);
        Set<String> ids = new HashSet<>();
        for (ProgramMatch m : top3) {
            ids.add(m.programId);
            assertEquals("expected a perfect match", 100, m.matchPercent);
        }
        assertTrue(ids.contains("CONC_AI_ML"));
        assertTrue(ids.contains("CONC_SOFTWARE_ENG"));
        assertTrue(ids.contains("MINOR_DATA_ANALYTICS"));
    }

    @Test
    public void healthStudentGetsPsychologyFirst() {
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(
                onlyTags(4, "SCIENCE", "HEALTH"), seededPrograms());
        assertEquals("MINOR_PSYCHOLOGY", ranked.get(0).programId);
        assertEquals(100, ranked.get(0).matchPercent);
    }

    @Test
    public void tiesBreakOnFirstTagInterestBeforeAlphabet() {
        // DESIGN maxed (32), ARTS at half (16). Both programs sum 48 over 2 tags = 75%.
        int[] r = new int[QuizScorer.ITEM_COUNT];
        for (QuizQuestionBank.Item i : QuizQuestionBank.itemsForTag("DESIGN")) r[i.id] = 4;
        for (QuizQuestionBank.Item i : QuizQuestionBank.itemsForTag("ARTS"))   r[i.id] = 2;

        List<Program> tied = Arrays.asList(
                program("ZZ_DESIGN_FIRST", "DESIGN,ARTS"),
                program("AA_ARTS_FIRST",   "ARTS,DESIGN"));
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(r, tied);

        assertEquals("the two should tie on match", ranked.get(0).matchPercent, ranked.get(1).matchPercent);
        assertEquals("first-tag interest should win, not the alphabet",
                "ZZ_DESIGN_FIRST", ranked.get(0).programId);
    }

    @Test
    public void identicalTagsFallBackToProgramId() {
        int[] r = uniform(3);
        List<Program> same = Arrays.asList(program("ZZ_LATER", "ARTS"), program("AA_FIRST", "ARTS"));
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(r, same);
        assertEquals(ranked.get(0).matchPercent, ranked.get(1).matchPercent);
        assertEquals("AA_FIRST", ranked.get(0).programId);
    }

    @Test
    public void rankingIsDeterministic() {
        int[] r = onlyTags(4, "TECH", "DATA");
        String first  = QuizScorer.rankPrograms(r, seededPrograms()).toString();
        String second = QuizScorer.rankPrograms(r, seededPrograms()).toString();
        assertEquals(first, second);
    }

    @Test
    public void emptyAndNullProgramListsGiveEmptyResults() {
        int[] r = uniform(4);
        assertTrue(QuizScorer.rankPrograms(r, new ArrayList<Program>()).isEmpty());
        assertTrue(QuizScorer.rankPrograms(r, null).isEmpty());
        assertTrue(QuizScorer.rankPrograms(r, Collections.<Program>singletonList(null)).isEmpty());
    }

    // ------------------------------------------------------------ courses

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
        List<CourseMatch> ranked = QuizScorer.rankCourses(uniform(4), sampleCourses());
        for (CourseMatch m : ranked) {
            if ("ZZZ999".equals(m.courseCode)) {
                assertEquals(0, m.matchPercent);
                return;
            }
        }
        fail("the unknown-subject course should still appear in the results");
    }

    @Test
    public void suggestNextCoursesSkipsCompletedOnes() {
        Set<String> completed = new HashSet<>(Arrays.asList("CP470"));
        List<CourseMatch> next = QuizScorer.suggestNextCourses(
                onlyTags(4, "TECH", "DATA"), sampleCourses(), completed, 3);
        assertEquals(3, next.size());
        for (CourseMatch m : next) {
            assertFalse("a completed course was suggested", "CP470".equals(m.courseCode));
        }
    }

    @Test
    public void suggestNextCoursesHandlesEdgeCases() {
        int[] r = uniform(4);
        assertTrue(QuizScorer.suggestNextCourses(r, sampleCourses(), null, 0).isEmpty());
        assertTrue(QuizScorer.suggestNextCourses(r, null, null, 3).isEmpty());
        assertEquals(3, QuizScorer.suggestNextCourses(r, sampleCourses(), null, 3).size());
    }

    // ------------------------------------------------------------ reporting

    @Test
    public void strongestTagsReportsTheTopInterestsInOrder() {
        int[] r = new int[QuizScorer.ITEM_COUNT];
        for (QuizQuestionBank.Item i : QuizQuestionBank.itemsForTag("DESIGN")) r[i.id] = 4;  // 32
        for (QuizQuestionBank.Item i : QuizQuestionBank.itemsForTag("ARTS"))   r[i.id] = 2;  // 16

        List<String> strongest = QuizScorer.strongestTags(r, 3);
        assertEquals(3, strongest.size());
        assertEquals("DESIGN", strongest.get(0));
        assertEquals("ARTS",   strongest.get(1));
        assertTrue(QuizScorer.strongestTags(r, 0).isEmpty());
        assertEquals(7, QuizScorer.strongestTags(r, 99).size());
    }

    @Test
    public void tagPercentConvertsOutOfThirtyTwo() {
        Map<String, Integer> interest = QuizScorer.toInterest(uniform(4));
        assertEquals(100, QuizScorer.tagPercent(interest, "TECH"));
        assertEquals(0,   QuizScorer.tagPercent(interest, "NOT_A_TAG"));
        assertEquals(0,   QuizScorer.tagPercent(null, "TECH"));
        assertEquals(50,  QuizScorer.tagPercent(QuizScorer.toInterest(uniform(2)), "ARTS"));
    }
}
