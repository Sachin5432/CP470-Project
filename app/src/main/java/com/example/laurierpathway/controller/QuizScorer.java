package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.CourseMatch;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramMatch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Scores the Program Discovery Quiz and ranks programs and courses.
 *
 * How it works:
 *
 * Step 1. Give each interest tag a score from 0 to 100.
 *   Every question belongs to one tag and is answered from 0 to 4.
 *   tag score = points earned / points possible * 100
 *   A subject marked "didn't take it" is skipped, so it does not count against the student.
 *
 * Step 2. Give each program a match score.
 *   A program has one or more tags, for example "TECH,DATA".
 *   match score = the average of the student's scores for those tags
 *
 * Step 3. Sort the programs from best match to worst.
 *   If two programs have the same score, the one whose first tag the student
 *   scored higher on comes first. If they are still tied, the program with more
 *   students comes first (when student counts are given), then sort by program id.
 *
 * Courses are scored the same way. A course gets its tags from its subject code
 * (see CourseTagMap), for example every CP course is TECH and DATA.
 */
public final class QuizScorer {

    /** How many answers a finished quiz has (one per question). */
    public static final int ITEM_COUNT = QuizQuestionBank.TOTAL_ITEMS;

    private QuizScorer() {
        // Only static methods, so no objects are needed.
    }

    // Step 1

    /**
     * Step 1: works out the student's score (0 to 100) for every tag.
     *
     * @param responses one answer per question, indexed by question id.
     *                  Each answer is 0 to 4, or NOT_TAKEN for a skipped subject.
     * @return a map from tag name to score, in the same order as TAG_ORDER
     */
    public static Map<String, Integer> toInterest(int[] responses) {
        checkResponses(responses);

        // Start every tag at zero.
        Map<String, Integer> pointsEarned = new HashMap<>();
        Map<String, Integer> pointsPossible = new HashMap<>();
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            pointsEarned.put(tag, 0);
            pointsPossible.put(tag, 0);
        }

        // Add up the points for each tag.
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            int answer = responses[item.id];

            if (answer == QuizQuestionBank.NOT_TAKEN) {
                continue; // a subject the student never took is not counted at all
            }

            int earned = pointsEarned.get(item.tag) + answer;
            int possible = pointsPossible.get(item.tag) + QuizQuestionBank.MAX_RESPONSE;
            pointsEarned.put(item.tag, earned);
            pointsPossible.put(item.tag, possible);
        }

        // Turn the points into a percentage for each tag.
        Map<String, Integer> scores = new LinkedHashMap<>();
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            int earned = pointsEarned.get(tag);
            int possible = pointsPossible.get(tag);

            int score;
            if (possible == 0) {
                score = 0;
            } else {
                score = percent(earned, possible);
            }
            scores.put(tag, score);
        }
        return scores;
    }

    /** Returns part / whole as a percentage, rounded to a whole number (.5 rounds up). */
    private static int percent(int part, int whole) {
        double exact = 100.0 * part / whole;
        return (int) Math.round(exact);
    }

    /** Throws an exception if the answers are missing, the wrong length, or out of range. */
    private static void checkResponses(int[] responses) {
        if (responses == null) {
            throw new IllegalArgumentException("responses must not be null");
        }
        if (responses.length != ITEM_COUNT) {
            throw new IllegalArgumentException(
                    "responses must have length " + ITEM_COUNT + " but was " + responses.length);
        }
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            int answer = responses[item.id];
            if (!item.accepts(answer)) {
                throw new IllegalArgumentException(
                        "response for item " + item.id + " (" + item.kind + ") was " + answer);
            }
        }
    }

    // Step 2

    /**
     * Splits a tag string such as "TECH,DATA" into a list of tag names.
     * Commas or semicolons can separate the tags. Spaces, blanks, duplicates
     * and unknown tags are ignored, and everything is made upper case.
     */
    public static List<String> parseTags(String tagString) {
        List<String> tags = new ArrayList<>();
        if (tagString == null) {
            return tags;
        }

        String[] parts = tagString.split("[,;]");
        for (String part : parts) {
            String tag = part.trim().toUpperCase();

            boolean isBlank = tag.isEmpty();
            boolean isKnownTag = QuizQuestionBank.tagIndex(tag) >= 0;
            boolean alreadyAdded = tags.contains(tag);

            if (!isBlank && isKnownTag && !alreadyAdded) {
                tags.add(tag);
            }
        }
        return tags;
    }

    /**
     * Step 2: the match score (0 to 100) for a program or course with these tags.
     * It is the average of the student's tag scores, rounding .5 up.
     * Returns 0 if there are no usable tags.
     */
    public static int matchPercent(Map<String, Integer> tagScores, String tagString) {
        if (tagScores == null) {
            return 0;
        }

        List<String> tags = parseTags(tagString);
        if (tags.isEmpty()) {
            return 0;
        }

        int total = 0;
        for (String tag : tags) {
            Integer score = tagScores.get(tag);
            if (score != null) {
                total = total + score;
            }
        }

        double average = (double) total / tags.size();
        return (int) Math.round(average);
    }

    /** Step 2 starting from the raw quiz answers. */
    public static int matchPercent(int[] responses, String tagString) {
        Map<String, Integer> tagScores = toInterest(responses);
        return matchPercent(tagScores, tagString);
    }

    // Step 3

    /** The student's score for the first tag in the string, or -1 if there is none. */
    private static int firstTagScore(Map<String, Integer> tagScores, String tagString) {
        List<String> tags = parseTags(tagString);
        if (tags.isEmpty()) {
            return -1;
        }

        Integer score = tagScores.get(tags.get(0));
        if (score == null) {
            return -1;
        }
        return score;
    }

    /** Step 3: every program, best match first. Never returns null. */
    public static List<ProgramMatch> rankPrograms(int[] responses, List<Program> programs) {
        return rankPrograms(responses, programs, null);
    }

    /**
     * Step 3, using the number of students in each program to break ties.
     *
     * @param studentCounts students in each program, by id (null means don't use this to break ties)
     */
    public static List<ProgramMatch> rankPrograms(int[] responses, List<Program> programs,
                                                  final Map<String, Integer> studentCounts) {
        Map<String, Integer> tagScores = toInterest(responses);
        List<ProgramMatch> results = new ArrayList<>();
        if (programs == null) {
            return results;
        }

        // Remember each program's score on its first tag. We use it to break ties.
        final Map<String, Integer> firstTagScores = new HashMap<>();

        for (Program program : programs) {
            if (program == null || program.programId == null) {
                continue;
            }
            int score = matchPercent(tagScores, program.tags);
            results.add(new ProgramMatch(program.programId, score));
            firstTagScores.put(program.programId, firstTagScore(tagScores, program.tags));
        }

        Collections.sort(results, new Comparator<ProgramMatch>() {
            @Override
            public int compare(ProgramMatch a, ProgramMatch b) {
                // 1. Higher match score first.
                if (a.matchPercent != b.matchPercent) {
                    return Integer.compare(b.matchPercent, a.matchPercent);
                }
                // 2. Higher score on the program's first tag first.
                int firstA = firstTagScores.get(a.programId);
                int firstB = firstTagScores.get(b.programId);
                if (firstA != firstB) {
                    return Integer.compare(firstB, firstA);
                }
                // 3. More students first.
                int studentsA = studentsIn(studentCounts, a.programId);
                int studentsB = studentsIn(studentCounts, b.programId);
                if (studentsA != studentsB) {
                    return Integer.compare(studentsB, studentsA);
                }
                // 4. Alphabetical by program id.
                return a.programId.compareTo(b.programId);
            }
        });
        return results;
    }

    /** How many students are in a program, or 0 if we do not know. */
    private static int studentsIn(Map<String, Integer> studentCounts, String programId) {
        if (studentCounts == null) {
            return 0;
        }
        Integer students = studentCounts.get(programId);
        if (students == null) {
            return 0;
        }
        return students;
    }

    /** The best count programs. Returns an empty list if count is 0 or less. */
    public static List<ProgramMatch> topPrograms(int[] responses, List<Program> programs, int count) {
        return topPrograms(responses, programs, count, null);
    }

    /** The best count programs, using student counts to break ties. */
    public static List<ProgramMatch> topPrograms(int[] responses, List<Program> programs, int count,
                                                 Map<String, Integer> studentCounts) {
        List<ProgramMatch> ranked = rankPrograms(responses, programs, studentCounts);
        return firstFew(ranked, count);
    }

    // Courses

    /** Every course, best match first. A course's tags come from its subject code. */
    public static List<CourseMatch> rankCourses(int[] responses, List<Course> courses) {
        Map<String, Integer> tagScores = toInterest(responses);
        List<CourseMatch> results = new ArrayList<>();
        if (courses == null) {
            return results;
        }

        for (Course course : courses) {
            if (course == null || course.courseCode == null) {
                continue;
            }
            String tags = CourseTagMap.tagsForCourse(course.courseCode);
            int score = matchPercent(tagScores, tags);
            results.add(new CourseMatch(course.courseCode, course.title, score));
        }

        Collections.sort(results, new Comparator<CourseMatch>() {
            @Override
            public int compare(CourseMatch a, CourseMatch b) {
                // Higher score first, then alphabetical by course code.
                if (a.matchPercent != b.matchPercent) {
                    return Integer.compare(b.matchPercent, a.matchPercent);
                }
                return a.courseCode.compareTo(b.courseCode);
            }
        });
        return results;
    }

    /** The best count courses. */
    public static List<CourseMatch> topCourses(int[] responses, List<Course> courses, int count) {
        List<CourseMatch> ranked = rankCourses(responses, courses);
        return firstFew(ranked, count);
    }

    /**
     * Courses in a program that the student has not finished yet, best match first.
     * Used for the "courses you might like" list on the results screen.
     *
     * @param completed course codes already finished (null means none)
     * @param limit     the most courses to return
     */
    public static List<CourseMatch> suggestNextCourses(int[] responses,
                                                       List<Course> programCourses,
                                                       Set<String> completed,
                                                       int limit) {
        if (limit <= 0) {
            return new ArrayList<>();
        }

        List<Course> notDoneYet = new ArrayList<>();
        if (programCourses != null) {
            for (Course course : programCourses) {
                if (course == null || course.courseCode == null) {
                    continue;
                }
                if (completed != null && completed.contains(course.courseCode)) {
                    continue;
                }
                notDoneYet.add(course);
            }
        }
        return topCourses(responses, notDoneYet, limit);
    }

    /** Returns the first count items of a list (or all of them if the list is shorter). */
    private static <T> List<T> firstFew(List<T> list, int count) {
        List<T> result = new ArrayList<>();
        for (int i = 0; i < list.size() && i < count; i++) {
            result.add(list.get(i));
        }
        return result;
    }

    // Results screen

    /**
     * The student's tags from strongest to weakest, for the "your strongest interests" line.
     * Ties keep the order of TAG_ORDER.
     */
    public static List<String> strongestTags(int[] responses, int limit) {
        final Map<String, Integer> tagScores = toInterest(responses);

        List<String> tags = new ArrayList<>(tagScores.keySet());
        Collections.sort(tags, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int scoreA = tagScores.get(a);
                int scoreB = tagScores.get(b);
                if (scoreA != scoreB) {
                    return Integer.compare(scoreB, scoreA);
                }
                return Integer.compare(QuizQuestionBank.tagIndex(a), QuizQuestionBank.tagIndex(b));
            }
        });
        return firstFew(tags, limit);
    }

    /** A single tag's score from a score map, or 0 if it is missing. */
    public static int tagPercent(Map<String, Integer> tagScores, String tag) {
        if (tagScores == null) {
            return 0;
        }
        Integer score = tagScores.get(tag);
        if (score == null) {
            return 0;
        }
        return score;
    }

    /**
     * The subjects the student rated Strong (3) or One of my best (4).
     * The 4s come first, then the 3s, each in quiz order.
     */
    public static List<String> strongSubjects(int[] responses, int limit) {
        checkResponses(responses);
        List<String> subjects = new ArrayList<>();
        if (limit <= 0) {
            return subjects;
        }

        List<QuizQuestionBank.Item> subjectItems =
                QuizQuestionBank.itemsOfKind(QuizQuestionBank.Kind.SUBJECT);

        // First every subject rated 4, then every subject rated 3.
        for (int rating = 4; rating >= 3; rating--) {
            for (QuizQuestionBank.Item item : subjectItems) {
                if (responses[item.id] == rating) {
                    subjects.add(item.text);
                    if (subjects.size() == limit) {
                        return subjects;
                    }
                }
            }
        }
        return subjects;
    }
}
