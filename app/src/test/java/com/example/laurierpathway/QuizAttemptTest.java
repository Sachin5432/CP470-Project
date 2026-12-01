package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.controller.QuizInsightsCalculator;
import com.example.laurierpathway.controller.QuizPresets;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.model.ProgramMatch;
import com.example.laurierpathway.data.model.QuizAttempt;
import com.example.laurierpathway.data.model.QuizInsights;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tests for saved quiz attempts and the admin dashboard's quiz insights. */
public class QuizAttemptTest {

    private static Map<String, Integer> scores(int tech, int design, int data, int business,
                                               int science, int arts, int health) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("TECH", tech);
        m.put("DESIGN", design);
        m.put("DATA", data);
        m.put("BUSINESS", business);
        m.put("SCIENCE", science);
        m.put("ARTS", arts);
        m.put("HEALTH", health);
        return m;
    }

    private static QuizAttempt attempt(long at, Map<String, Integer> scores, String preset,
                                       String... topIds) {
        List<ProgramMatch> top = new ArrayList<>();
        for (String id : topIds) top.add(new ProgramMatch(id, 80));
        return new QuizAttempt(at, new int[] {4, 3, -2}, scores, top, preset);
    }

    // Saving an attempt as text

    @Test
    public void attemptStoresEverythingAsReadableText() {
        QuizAttempt a = new QuizAttempt(1000L, new int[] {4, 3, -2},
                scores(92, 40, 67, 10, 20, 30, 50),
                Arrays.asList(new ProgramMatch("MINOR_COMPUTER_SCIENCE", 80),
                        new ProgramMatch("OPT_DATA_ANALYTICS", 77)),
                null);
        assertEquals(1000L, a.takenAt);
        assertEquals("4,3,-2", a.responses);
        assertEquals("TECH:92,DESIGN:40,DATA:67,BUSINESS:10,SCIENCE:20,ARTS:30,HEALTH:50",
                a.tagScores);
        assertEquals("MINOR_COMPUTER_SCIENCE,OPT_DATA_ANALYTICS", a.topProgramIds);
        assertEquals("80,77", a.topScores);
        assertEquals(QuizAttempt.SOURCE_MANUAL, a.source);
        assertFalse(a.isPreset());
    }

    @Test
    public void storedTextDecodesBackToTheSameValues() {
        Map<String, Integer> in = scores(92, 40, 67, 10, 20, 30, 50);
        QuizAttempt a = attempt(1L, in, null, "A", "B");
        assertEquals(in, a.tagScoreMap());
        assertEquals(Arrays.asList("A", "B"), a.topProgramIdList());
    }

    @Test
    public void presetAttemptsAreMarked() {
        QuizAttempt a = attempt(1L, scores(1, 1, 1, 1, 1, 1, 1), "TECH", "A");
        assertEquals("preset:TECH", a.source);
        assertTrue(a.isPreset());
    }

    @Test
    public void damagedOrEmptyTextDecodesSafely() {
        QuizAttempt a = new QuizAttempt();
        assertTrue(a.tagScoreMap().isEmpty());
        assertTrue(a.topProgramIdList().isEmpty());
        a.tagScores = "TECH:90,garbage,DATA:x,:5,ARTS:40";
        Map<String, Integer> decoded = a.tagScoreMap();
        assertEquals(2, decoded.size());
        assertEquals(90, (int) decoded.get("TECH"));
        assertEquals(40, (int) decoded.get("ARTS"));
    }

    @Test
    public void realQuizAnswersRoundTripThroughAnAttempt() {
        int[] r = QuizPresets.responsesFor(QuizPresets.byKey("HEALTH"), null);
        Map<String, Integer> interest = QuizScorer.toInterest(r);
        QuizAttempt a = new QuizAttempt(5L, r, interest, Collections.<ProgramMatch>emptyList(), "HEALTH");
        assertEquals(interest, a.tagScoreMap());
        assertEquals(r.length, a.responses.split(",").length);
    }

    // Quiz insights for the admin dashboard

    @Test
    public void noAttemptsGiveAnEmptyDashboard() {
        QuizInsights empty = QuizInsightsCalculator.calculate(new ArrayList<QuizAttempt>());
        assertTrue(empty.isEmpty());
        assertNull(empty.mostCommonStrongestTag);
        assertNull(empty.mostCommonTopProgramId);
        assertEquals(7, empty.averageTagScores.size());
        assertEquals(0, (int) empty.averageTagScores.get("TECH"));
        assertTrue(QuizInsightsCalculator.calculate(null).isEmpty());
    }

    @Test
    public void insightsCountAverageAndFindTheMostCommonResults() {
        List<QuizAttempt> attempts = Arrays.asList(
                attempt(100L, scores(90, 10, 60, 0, 0, 0, 0), null, "CS", "DATA"),
                attempt(300L, scores(80, 20, 70, 0, 0, 0, 0), "TECH", "CS"),
                attempt(200L, scores(10, 0, 0, 0, 0, 95, 0), null, "ENGLISH"));
        QuizInsights i = QuizInsightsCalculator.calculate(attempts);

        assertEquals(3, i.totalAttempts);
        assertEquals(1, i.presetAttempts);
        assertEquals(300L, i.lastTakenAt);
        // TECH (90 + 80 + 10) / 3 = 60; DATA (60 + 70 + 0) / 3 = 43.3 -> 43;
        // DESIGN (10 + 20 + 0) / 3 = 10; ARTS 95 / 3 = 31.7 -> 32
        assertEquals(60, (int) i.averageTagScores.get("TECH"));
        assertEquals(43, (int) i.averageTagScores.get("DATA"));
        assertEquals(10, (int) i.averageTagScores.get("DESIGN"));
        assertEquals(32, (int) i.averageTagScores.get("ARTS"));
        assertEquals("TECH", i.mostCommonStrongestTag);
        assertEquals(2, i.mostCommonStrongestTagCount);
        assertEquals("CS", i.mostCommonTopProgramId);
        assertEquals(2, i.mostCommonTopProgramCount);
    }

    @Test
    public void tiesBreakOnTagOrderAndProgramId() {
        List<QuizAttempt> attempts = Arrays.asList(
                attempt(1L, scores(50, 50, 0, 0, 0, 0, 0), null, "ZZ"),   // TECH wins its tie
                attempt(2L, scores(0, 90, 0, 0, 0, 0, 0), null, "AA"));
        QuizInsights i = QuizInsightsCalculator.calculate(attempts);
        assertEquals("TECH", i.mostCommonStrongestTag);   // TECH and DESIGN 1 each: TECH first
        assertEquals("AA", i.mostCommonTopProgramId);     // AA and ZZ once each: AA first
    }
}
