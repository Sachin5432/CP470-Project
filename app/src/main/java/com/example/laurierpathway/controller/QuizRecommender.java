package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.MinorPairing;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;
import com.example.laurierpathway.data.model.RequirementGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Decides which programs the quiz results show.
 *
 * A future student (not enrolled yet) sees:
 *   the 3 best matching majors, and the 3 best matching minors and options.
 *
 * When two programs have the same score, the one with more students comes first.
 *
 * A current student (already in a major) sees:
 *   the 3 best matching minors and options, leaving out the minor in the subject
 *   they already major in (a Computer Science major is not offered the Computer Science Minor).
 *   The results screen also shows the minors other students in their major take.
 */
public final class QuizRecommender {

    /** How many programs to show in each list. */
    public static final int MATCH_COUNT = 3;

    private QuizRecommender() {
        // Only static methods, so no objects are needed.
    }

    /** The programs to show, split into majors and minors. */
    public static class Recommendation {
        public final List<ProgramMatch> majors = new ArrayList<>();
        public final List<ProgramMatch> minors = new ArrayList<>();

        /** Every program shown, best match first (used to save the quiz attempt). */
        public List<ProgramMatch> allByScore() {
            List<ProgramMatch> all = new ArrayList<>(majors);
            all.addAll(minors);
            Collections.sort(all, new Comparator<ProgramMatch>() {
                @Override
                public int compare(ProgramMatch a, ProgramMatch b) {
                    return Integer.compare(b.matchPercent, a.matchPercent);
                }
            });
            return all;
        }
    }

    /** Same as below, without student counts. */
    public static Recommendation recommend(int[] answers, List<Program> programs, Program enrolledMajor) {
        return recommend(answers, programs, enrolledMajor, null);
    }

    /**
     * Works out the recommendations.
     *
     * @param enrolledMajor the student's current major, or null for a future student
     * @param studentCounts students in each program, used to break ties (can be null)
     */
    public static Recommendation recommend(int[] answers, List<Program> programs, Program enrolledMajor,
                                           Map<String, Integer> studentCounts) {
        Recommendation result = new Recommendation();

        // Majors are only suggested to future students.
        if (enrolledMajor == null) {
            List<Program> majors = majorsOnly(programs);
            result.majors.addAll(QuizScorer.topPrograms(answers, majors, MATCH_COUNT, studentCounts));
        }

        List<Program> minors = new ArrayList<>();
        for (Program program : minorsAndOptions(programs)) {
            if (enrolledMajor == null || !isSameSubject(program, enrolledMajor)) {
                minors.add(program);
            }
        }
        result.minors.addAll(QuizScorer.topPrograms(answers, minors, MATCH_COUNT, studentCounts));
        return result;
    }

    /** Only the honours majors. */
    public static List<Program> majorsOnly(List<Program> programs) {
        List<Program> majors = new ArrayList<>();
        if (programs == null) {
            return majors;
        }
        for (Program program : programs) {
            if (program != null && RequirementGroup.TYPE_MAJOR.equals(program.type)) {
                majors.add(program);
            }
        }
        return majors;
    }

    /** Everything that is not a major: minors and options. */
    public static List<Program> minorsAndOptions(List<Program> programs) {
        List<Program> minors = new ArrayList<>();
        if (programs == null) {
            return minors;
        }
        for (Program program : programs) {
            if (program != null && !RequirementGroup.TYPE_MAJOR.equals(program.type)) {
                minors.add(program);
            }
        }
        return minors;
    }

    /**
     * True if a minor is in the same subject as a major, for example the
     * Psychology Minor and "Honours BA Psychology".
     */
    public static boolean isSameSubject(Program minor, Program major) {
        if (minor == null || major == null || minor.title == null || major.title == null) {
            return false;
        }
        String subject = minor.title.replace(" Minor", "").replace(" Option", "").trim().toLowerCase();
        if (subject.isEmpty()) {
            return false;
        }
        return major.title.toLowerCase().contains(subject);
    }

    /**
     * The minors other students in the same major take, most popular first.
     * Leaves out the minor in the major's own subject, and anything not in the app.
     *
     * @param pairings     from the enrollment data, most popular first
     * @param programsById every program, by id
     */
    public static List<MinorPairing> popularMinors(List<MinorPairing> pairings, Program major,
                                                   Map<String, Program> programsById, int count) {
        List<MinorPairing> result = new ArrayList<>();
        if (pairings == null || major == null || programsById == null) {
            return result;
        }
        for (MinorPairing pairing : pairings) {
            if (result.size() >= count) {
                break;
            }
            Program minor = programsById.get(pairing.minorId);
            if (minor == null || isSameSubject(minor, major)) {
                continue;
            }
            result.add(pairing);
        }
        return result;
    }
}
