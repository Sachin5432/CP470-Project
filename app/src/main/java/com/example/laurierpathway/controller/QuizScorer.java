package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.CourseMatch;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Scores the Program Discovery Quiz and ranks programs and courses (Issue #4).
 *
 * <p><b>How the matching works, in three steps.</b>
 *
 * <ol>
 *   <li><b>Score each tag 0-100.</b> Every one of the 25 items feeds one interest tag and is
 *       answered 0-4 (subject strength: struggled .. one of my best; activity: strongly
 *       dislike .. strongly like). A tag's score is the points it earned as a percentage of
 *       the points it could have earned:
 *       <pre>tag% = round(100 * sum(responses for the tag) / (scoredItems * 4))</pre>
 *       A subject marked "didn't take it" is left out of both sums, so not having taken
 *       Philosophy neither helps nor hurts ARTS. Tags have different item counts (ARTS has
 *       five, TECH three), which is why this step works in percentages.</li>
 *   <li><b>Score each program.</b> A program lists the tags it covers, e.g. "TECH,DATA".
 *       Its match is the average of those tag scores:
 *       <pre>match% = round(sum(tag% for the program's tags) / tagCount)</pre>
 *       Averaging is what makes a one-tag program comparable with a three-tag one.</li>
 *   <li><b>Sort.</b> Highest match first. Ties break on the student's score for the
 *       program's <i>first</i> tag, then alphabetically by programId - so the ordering is
 *       fully deterministic and the unit tests can rely on it.</li>
 * </ol>
 *
 * <p>Courses are scored with the identical formula, using tags looked up from the course's
 * subject prefix by {@link CourseTagMap}.
 *
 * <p><b>Known limitation</b> (documented rather than worked around): programs that list the
 * same set of tags score identically and are separated only by the alphabetical tie-break.
 * The quiz identifies the <i>field</i> a student fits, not the single best program inside
 * that field.
 *
 * <p>All rounding is integer half-up, so results are exact and platform-independent.
 *
 * <p>Pure Java - no Android imports - so this whole class runs under plain JUnit.
 */
public final class QuizScorer {

    public static final int ITEM_COUNT = QuizQuestionBank.TOTAL_ITEMS;   // 25

    private QuizScorer() {}

    /** round(100 * num / den), half-up, for non-negative ints. den must be positive. */
    private static int percent(int num, int den) {
        return (200 * num + den) / (2 * den);
    }

    // ---------------------------------------------------------------- step 1

    /**
     * Step 1: score each tag 0..100 from the student's responses.
     *
     * @param responses length-25 array indexed by {@code Item.id}. Each value is 0..4, or
     *                  {@link QuizQuestionBank#NOT_TAKEN} on a subject item
     * @return tag to score (0..100), iteration order matching {@link QuizQuestionBank#TAG_ORDER}
     * @throws IllegalArgumentException if responses is null, the wrong length, or holds a
     *         value the item does not accept (including UNANSWERED)
     */
    public static Map<String, Integer> toInterest(int[] responses) {
        validate(responses);
        Map<String, Integer> points = new LinkedHashMap<>();
        Map<String, Integer> possible = new LinkedHashMap<>();
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            points.put(tag, 0);
            possible.put(tag, 0);
        }
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            int r = responses[item.id];
            if (r == QuizQuestionBank.NOT_TAKEN) continue;     // not scored at all
            points.put(item.tag, points.get(item.tag) + r);
            possible.put(item.tag, possible.get(item.tag) + QuizQuestionBank.MAX_RESPONSE);
        }
        Map<String, Integer> interest = new LinkedHashMap<>();
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            int max = possible.get(tag);
            interest.put(tag, max == 0 ? 0 : percent(points.get(tag), max));
        }
        return interest;
    }

    private static void validate(int[] responses) {
        if (responses == null) {
            throw new IllegalArgumentException("responses must not be null");
        }
        if (responses.length != ITEM_COUNT) {
            throw new IllegalArgumentException(
                    "responses must have length " + ITEM_COUNT + " but was " + responses.length);
        }
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            int r = responses[item.id];
            if (!item.accepts(r)) {
                throw new IllegalArgumentException("response for item " + item.id + " ("
                        + item.kind + ") was " + r);
            }
        }
    }

    // ---------------------------------------------------------------- step 2

    /**
     * Splits a tag string into clean tag names. Accepts commas or semicolons as separators,
     * trims whitespace, upper-cases, drops blanks and anything not a known tag.
     */
    public static List<String> parseTags(String tagString) {
        List<String> out = new ArrayList<>();
        if (tagString == null) return out;
        for (String raw : tagString.split("[,;]")) {
            String tag = raw.trim().toUpperCase();
            if (tag.isEmpty()) continue;
            if (QuizQuestionBank.tagIndex(tag) < 0) continue;   // unknown tag: ignore
            if (!out.contains(tag)) out.add(tag);               // ignore duplicates
        }
        return out;
    }

    /**
     * Step 2 for one tag string, given an already-computed interest map.
     * Returns 0..100; returns 0 when the tag string is empty or holds no recognised tag.
     */
    public static int matchPercent(Map<String, Integer> interest, String tagString) {
        if (interest == null) return 0;
        List<String> tags = parseTags(tagString);
        if (tags.isEmpty()) return 0;
        int sum = 0;
        for (String tag : tags) {
            Integer v = interest.get(tag);
            if (v != null) sum += v;
        }
        return (2 * sum + tags.size()) / (2 * tags.size());   // round(sum / n), half-up
    }

    /** Step 2 straight from raw responses. */
    public static int matchPercent(int[] responses, String tagString) {
        return matchPercent(toInterest(responses), tagString);
    }

    // ---------------------------------------------------------------- step 3

    /** Interest in a tag string's first recognised tag. Used only for tie-breaking. */
    private static int primaryInterest(Map<String, Integer> interest, String tagString) {
        List<String> tags = parseTags(tagString);
        if (tags.isEmpty()) return -1;
        Integer v = interest.get(tags.get(0));
        return v == null ? -1 : v;
    }

    /**
     * Every program, best match first. Never returns null. Programs with an empty or
     * unrecognised tag string score 0 and sort last.
     */
    public static List<ProgramMatch> rankPrograms(int[] responses, List<Program> programs) {
        final Map<String, Integer> interest = toInterest(responses);
        List<ProgramMatch> out = new ArrayList<>();
        if (programs == null) return out;

        // Keep the data needed for the tie-break alongside each result.
        final Map<String, Integer> primary = new LinkedHashMap<>();
        for (Program p : programs) {
            if (p == null || p.programId == null) continue;
            out.add(new ProgramMatch(p.programId, matchPercent(interest, p.tags)));
            primary.put(p.programId, primaryInterest(interest, p.tags));
        }

        Collections.sort(out, new Comparator<ProgramMatch>() {
            @Override
            public int compare(ProgramMatch a, ProgramMatch b) {
                if (a.matchPercent != b.matchPercent) {
                    return Integer.compare(b.matchPercent, a.matchPercent);  // match desc
                }
                int pa = primary.get(a.programId), pb = primary.get(b.programId);
                if (pa != pb) {
                    return Integer.compare(pb, pa);                          // primary desc
                }
                return a.programId.compareTo(b.programId);                   // id asc
            }
        });
        return out;
    }

    /** {@link #rankPrograms} truncated to topN. topN &lt;= 0 gives an empty list. */
    public static List<ProgramMatch> topPrograms(int[] responses, List<Program> programs, int topN) {
        List<ProgramMatch> all = rankPrograms(responses, programs);
        if (topN <= 0) return new ArrayList<>();
        if (topN >= all.size()) return all;
        return new ArrayList<>(all.subList(0, topN));
    }

    // ---------------------------------------------------------------- courses

    /**
     * Every course, best match first. Course tags come from the subject prefix via
     * {@link CourseTagMap}, so courses need no tag column of their own.
     */
    public static List<CourseMatch> rankCourses(int[] responses, List<Course> courses) {
        final Map<String, Integer> interest = toInterest(responses);
        List<CourseMatch> out = new ArrayList<>();
        if (courses == null) return out;

        for (Course c : courses) {
            if (c == null || c.courseCode == null) continue;
            String tags = CourseTagMap.tagsForCourse(c.courseCode);
            out.add(new CourseMatch(c.courseCode, c.title, matchPercent(interest, tags)));
        }

        Collections.sort(out, new Comparator<CourseMatch>() {
            @Override
            public int compare(CourseMatch a, CourseMatch b) {
                if (a.matchPercent != b.matchPercent) {
                    return Integer.compare(b.matchPercent, a.matchPercent);
                }
                return a.courseCode.compareTo(b.courseCode);
            }
        });
        return out;
    }

    /** {@link #rankCourses} truncated to topN. */
    public static List<CourseMatch> topCourses(int[] responses, List<Course> courses, int topN) {
        List<CourseMatch> all = rankCourses(responses, courses);
        if (topN <= 0) return new ArrayList<>();
        if (topN >= all.size()) return all;
        return new ArrayList<>(all.subList(0, topN));
    }

    /**
     * Courses inside one program that the student has not finished yet, best match first.
     * Used for the "take these next" strip on the program detail screen.
     *
     * @param completed course codes already ticked off; null is treated as empty
     * @param limit     maximum results; &lt;= 0 gives an empty list
     */
    public static List<CourseMatch> suggestNextCourses(int[] responses,
                                                       List<Course> programCourses,
                                                       Set<String> completed,
                                                       int limit) {
        if (limit <= 0) return new ArrayList<>();
        List<Course> remaining = new ArrayList<>();
        if (programCourses != null) {
            for (Course c : programCourses) {
                if (c == null || c.courseCode == null) continue;
                if (completed != null && completed.contains(c.courseCode)) continue;
                remaining.add(c);
            }
        }
        return topCourses(responses, remaining, limit);
    }

    // ---------------------------------------------------------------- reporting

    /**
     * The student's tags ordered strongest first, for the "your strongest interests" strip
     * on the results screen. Ties break on {@link QuizQuestionBank#TAG_ORDER} position so
     * the output is deterministic.
     */
    public static List<String> strongestTags(int[] responses, int limit) {
        final Map<String, Integer> interest = toInterest(responses);
        List<String> tags = new ArrayList<>(interest.keySet());
        Collections.sort(tags, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int cmp = Integer.compare(interest.get(b), interest.get(a));
                if (cmp != 0) return cmp;
                return Integer.compare(QuizQuestionBank.tagIndex(a), QuizQuestionBank.tagIndex(b));
            }
        });
        if (limit <= 0) return new ArrayList<>();
        if (limit >= tags.size()) return tags;
        return new ArrayList<>(tags.subList(0, limit));
    }

    /** Convenience for the UI: a tag's 0..100 score from an interest map. */
    public static int tagPercent(Map<String, Integer> interest, String tag) {
        if (interest == null) return 0;
        Integer v = interest.get(tag);
        return v == null ? 0 : v;
    }

    /**
     * The subjects the student rated Strong (3) or better, strongest first, ties in quiz
     * order. Shown on the results screen so the student sees their own record reflected.
     */
    public static List<String> strongSubjects(int[] responses, int limit) {
        validate(responses);
        List<String> out = new ArrayList<>();
        if (limit <= 0) return out;
        for (int level = QuizQuestionBank.MAX_RESPONSE; level >= 3; level--) {
            for (QuizQuestionBank.Item item
                    : QuizQuestionBank.itemsOfKind(QuizQuestionBank.Kind.SUBJECT)) {
                if (responses[item.id] == level) {
                    out.add(item.text);
                    if (out.size() == limit) return out;
                }
            }
        }
        return out;
    }
}
