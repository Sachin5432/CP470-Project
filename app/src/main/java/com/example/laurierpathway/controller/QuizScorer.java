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
 *   <li><b>Total each tag.</b> The student answers 8 activity items per tag on a 0-4 scale
 *       (0 = strongly dislike, 4 = strongly like). Adding up one tag's 8 responses gives an
 *       interest score of 0..32 for that tag.</li>
 *   <li><b>Score each program.</b> A program lists the tags it covers, e.g. "TECH,DATA".
 *       Its match is the student's average interest across those tags, as a percentage of
 *       the maximum:
 *       <pre>match% = round(100 * sum(interest in the program's tags) / (tagCount * 32))</pre>
 *       In plain English: <i>of the subjects this program covers, how interested is the
 *       student on average?</i> Dividing by the number of tags is what makes a one-tag
 *       program comparable with a three-tag one.</li>
 *   <li><b>Sort.</b> Highest match first. Ties break on the student's interest in the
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
 * that field. That is the accepted cost of keeping the logic to three explainable steps.
 *
 * <p>Pure Java - no Android imports - so this whole class runs under plain JUnit.
 */
public final class QuizScorer {

    public static final int ITEM_COUNT  = QuizQuestionBank.TOTAL_ITEMS;              // 56
    public static final int MAX_PER_TAG = QuizQuestionBank.ITEMS_PER_TAG
                                        * QuizQuestionBank.MAX_RESPONSE;             // 32

    private QuizScorer() {}

    // ---------------------------------------------------------------- step 1

    /**
     * Step 1: total the student's responses for each tag.
     *
     * @param responses length-56 array, each value 0..4, indexed by {@code Item.id}
     * @return tag to interest score (0..32), iteration order matching
     *         {@link QuizQuestionBank#TAG_ORDER}
     * @throws IllegalArgumentException if responses is null, the wrong length, or holds a
     *         value outside 0..4
     */
    public static Map<String, Integer> toInterest(int[] responses) {
        validate(responses);
        Map<String, Integer> interest = new LinkedHashMap<>();
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            interest.put(tag, 0);
        }
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            interest.put(item.tag, interest.get(item.tag) + responses[item.id]);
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
        for (int i = 0; i < responses.length; i++) {
            int r = responses[i];
            if (r < QuizQuestionBank.MIN_RESPONSE || r > QuizQuestionBank.MAX_RESPONSE) {
                throw new IllegalArgumentException("response at index " + i + " was " + r
                        + ", must be " + QuizQuestionBank.MIN_RESPONSE
                        + ".." + QuizQuestionBank.MAX_RESPONSE);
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
        int max = tags.size() * MAX_PER_TAG;
        if (max <= 0) return 0;
        return Math.round(100f * sum / max);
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

    /** Convenience for the UI: a tag's interest as a percentage of 32. */
    public static int tagPercent(Map<String, Integer> interest, String tag) {
        if (interest == null) return 0;
        Integer v = interest.get(tag);
        if (v == null) return 0;
        return Math.round(100f * v / MAX_PER_TAG);
    }
}
