package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.controller.QuizPresets;
import com.example.laurierpathway.controller.QuizRecommender;
import com.example.laurierpathway.controller.QuizScorer;
import com.example.laurierpathway.data.model.MinorPairing;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Tests for which majors and minors the quiz results show. */
public class QuizRecommenderTest {

    private static Program program(String id, String title, String type, String tags) {
        return new Program(id, title, type, "Dept", "", tags, 3.0, 0, 0, 0);
    }

    private static final Program CS_MAJOR =
            program("MAJ_HBSC_COMPUTER_SCIENCE", "Honours BSc Computer Science", "MAJOR", "TECH,DATA");
    private static final Program BA_CS_MAJOR =
            program("MAJ_HBA_COMPUTER_SCIENCE", "Honours BA Computer Science", "MAJOR", "TECH,DATA");
    private static final Program ENGLISH_MAJOR =
            program("MAJ_HBA_ENGLISH", "Honours BA English", "MAJOR", "ARTS");
    private static final Program PSYCH_MAJOR =
            program("MAJ_HBA_PSYCHOLOGY", "Honours BA Psychology", "MAJOR", "HEALTH,SCIENCE");
    private static final Program CS_MINOR =
            program("MINOR_COMPUTER_SCIENCE", "Computer Science Minor", "MINOR", "TECH,DATA");
    private static final Program MATH_MINOR =
            program("MINOR_MATHEMATICS", "Mathematics Minor", "MINOR", "DATA,TECH");
    private static final Program UX_MINOR =
            program("MINOR_UX", "User Experience Design Minor", "MINOR", "DESIGN,TECH");
    private static final Program DATA_OPTION =
            program("OPT_DATA_ANALYTICS", "Data Analytics Option", "OPTION", "DATA,TECH");

    private static List<Program> allPrograms() {
        return Arrays.asList(CS_MAJOR, BA_CS_MAJOR, ENGLISH_MAJOR, PSYCH_MAJOR,
                CS_MINOR, MATH_MINOR, UX_MINOR, DATA_OPTION);
    }

    private static int[] techAnswers() {
        return QuizPresets.responsesFor(QuizPresets.byKey("TECH"), null);
    }

    private static List<String> ids(List<ProgramMatch> matches) {
        List<String> ids = new ArrayList<>();
        for (ProgramMatch match : matches) {
            ids.add(match.programId);
        }
        return ids;
    }

    @Test
    public void futureStudentGetsMajorsAndMinors() {
        QuizRecommender.Recommendation result =
                QuizRecommender.recommend(techAnswers(), allPrograms(), null);

        assertEquals(3, result.majors.size());
        assertEquals(3, result.minors.size());
        for (String id : ids(result.majors)) {
            assertTrue(id + " should be a major", id.startsWith("MAJ_"));
        }
        for (String id : ids(result.minors)) {
            assertFalse(id + " should not be a major", id.startsWith("MAJ_"));
        }
    }

    @Test
    public void currentStudentGetsNoMajorsAndNotTheMinorInTheirOwnSubject() {
        QuizRecommender.Recommendation result =
                QuizRecommender.recommend(techAnswers(), allPrograms(), CS_MAJOR);

        assertTrue(result.majors.isEmpty());
        assertFalse(ids(result.minors).contains("MINOR_COMPUTER_SCIENCE"));
        assertEquals(3, result.minors.size());
    }

    @Test
    public void tiesAreBrokenByNumberOfStudents() {
        // Both Computer Science majors have the same tags, so they tie on score.
        Map<String, Integer> students = new HashMap<>();
        students.put("MAJ_HBSC_COMPUTER_SCIENCE", 1166);
        students.put("MAJ_HBA_COMPUTER_SCIENCE", 91);

        QuizRecommender.Recommendation withCounts =
                QuizRecommender.recommend(techAnswers(), allPrograms(), null, students);
        assertEquals("MAJ_HBSC_COMPUTER_SCIENCE", withCounts.majors.get(0).programId);

        // Without counts, the tie falls back to alphabetical order (HBA before HBSC).
        QuizRecommender.Recommendation without =
                QuizRecommender.recommend(techAnswers(), allPrograms(), null);
        assertEquals("MAJ_HBA_COMPUTER_SCIENCE", without.majors.get(0).programId);
    }

    @Test
    public void allByScoreListsEveryShownProgramBestFirst() {
        QuizRecommender.Recommendation result =
                QuizRecommender.recommend(techAnswers(), allPrograms(), null);
        List<ProgramMatch> all = result.allByScore();

        assertEquals(6, all.size());
        for (int i = 0; i + 1 < all.size(); i++) {
            assertTrue(all.get(i).matchPercent >= all.get(i + 1).matchPercent);
        }
    }

    @Test
    public void sameSubjectChecksTheMinorNameInsideTheMajorTitle() {
        assertTrue(QuizRecommender.isSameSubject(CS_MINOR, CS_MAJOR));
        assertFalse(QuizRecommender.isSameSubject(MATH_MINOR, CS_MAJOR));
        assertFalse(QuizRecommender.isSameSubject(UX_MINOR, ENGLISH_MAJOR));
        assertFalse(QuizRecommender.isSameSubject(null, CS_MAJOR));
    }

    @Test
    public void popularMinorsSkipTheMajorsOwnSubjectAndUnknownPrograms() {
        Map<String, Program> byId = new HashMap<>();
        for (Program program : allPrograms()) {
            byId.put(program.programId, program);
        }
        List<MinorPairing> pairings = Arrays.asList(
                pairing("MINOR_UX", 74),
                pairing("MINOR_COMPUTER_SCIENCE", 60),   // same subject as the major
                pairing("MINOR_NOT_IN_APP", 50),         // unknown program
                pairing("MINOR_MATHEMATICS", 23),
                pairing("OPT_DATA_ANALYTICS", 5));

        List<MinorPairing> popular = QuizRecommender.popularMinors(pairings, CS_MAJOR, byId, 2);

        assertEquals(2, popular.size());
        assertEquals("MINOR_UX", popular.get(0).minorId);
        assertEquals("MINOR_MATHEMATICS", popular.get(1).minorId);
    }

    @Test
    public void majorsOnlyAndMinorsAndOptionsSplitTheList() {
        assertEquals(4, QuizRecommender.majorsOnly(allPrograms()).size());
        assertEquals(4, QuizRecommender.minorsAndOptions(allPrograms()).size());
        assertTrue(QuizRecommender.majorsOnly(null).isEmpty());
    }

    @Test
    public void studentCountTieBreakDoesNotChangeTheScores() {
        Map<String, Integer> students = new HashMap<>();
        students.put("MINOR_MATHEMATICS", 46);
        List<ProgramMatch> ranked = QuizScorer.rankPrograms(techAnswers(),
                Arrays.asList(CS_MINOR, MATH_MINOR), students);
        assertEquals(ranked.get(0).matchPercent, ranked.get(1).matchPercent);
    }

    private static MinorPairing pairing(String minorId, int students) {
        MinorPairing pairing = new MinorPairing();
        pairing.majorId = "MAJ_HBSC_COMPUTER_SCIENCE";
        pairing.minorId = minorId;
        pairing.students = students;
        return pairing;
    }
}
