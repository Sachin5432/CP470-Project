package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.GroupProgress;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.RequirementGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Degree Path Planner logic. It takes the courses a student has completed and works
 * out how far along they are in one program.
 *
 * A program is a list of requirement groups (rules), for example
 *   "CP104 is required"  or  "1.5 credits of CP courses at 300 level or above".
 *
 * The most important rule: each completed course counts toward ONE group only.
 * Otherwise one course could fill two requirements and the progress bar would show
 * more credits than the student really has.
 *
 * To decide which group gets which course, the strictest groups are filled first:
 *   1. REQUIRED groups (only one course can fill them)
 *   2. ONE_OF groups (shortest list first)
 *   3. CREDITS_FROM_LIST groups (shortest list first)
 *   4. CREDITS_FROM_SUBJECT groups (higher level first, so 300 level before any level)
 *   5. ELECTIVE groups last, using whatever courses are left over
 *
 * The planner does not check prerequisites. It only answers "what is left to do?".
 */
public final class ProgressCalculator {

    /** Courses numbered 200 or higher are "senior" courses at Laurier. */
    public static final int SENIOR_LEVEL = 200;

    /** The most course suggestions to show under an unfinished group. */
    public static final int MAX_SUGGESTIONS = 8;

    /** Used when comparing credit numbers, because 0.1 + 0.2 is not exactly 0.3 in Java. */
    private static final double TINY = 0.000000001;

    private ProgressCalculator() {
        // Only static methods, so no objects are needed.
    }

    /** Same as the full version below, with verified set to true. */
    public static ProgramProgress calculate(Program program,
                                            List<RequirementGroup> groups,
                                            Map<String, List<String>> groupCourses,
                                            List<Course> allCourses,
                                            Set<String> completed) {
        return calculate(program, groups, groupCourses, allCourses, completed, true);
    }

    /**
     * Works out the student's progress in one program.
     *
     * @param program      the program (its totalCreditsRequired fills the progress bar)
     * @param groups       the program's requirement groups
     * @param groupCourses for each group id, the list of courses named for that group
     * @param allCourses   every course in the catalogue
     * @param completed    the course codes the student has ticked as completed
     * @param verified     true if the requirements came from the academic calendar
     */
    public static ProgramProgress calculate(Program program,
                                            List<RequirementGroup> groups,
                                            Map<String, List<String>> groupCourses,
                                            List<Course> allCourses,
                                            Set<String> completed,
                                            boolean verified) {
        ProgramProgress result = new ProgramProgress();
        result.requirementsVerified = verified;
        if (program != null) {
            result.programId = program.programId;
            result.programTitle = program.title;
            result.creditsRequired = program.totalCreditsRequired;
        } else {
            result.programId = "";
            result.programTitle = "";
            result.creditsRequired = 0.0;
        }

        if (groupCourses == null) {
            groupCourses = new HashMap<>();
        }

        // Step 1: look up every course by its code.
        Map<String, Course> catalogue = buildCatalogue(allCourses);

        // Step 2: the completed courses that are in the catalogue, in alphabetical order.
        // "unused" starts with all of them. A course is removed once a group uses it.
        List<String> unused = completedCoursesInCatalogue(completed, catalogue);
        Set<String> allCompleted = new HashSet<>(unused);

        // Step 3: the groups, skipping any null entries.
        List<RequirementGroup> realGroups = new ArrayList<>();
        if (groups != null) {
            for (RequirementGroup group : groups) {
                if (group != null) {
                    realGroups.add(group);
                }
            }
        }
        if (realGroups.isEmpty()) {
            result.groupsTotal = 0;
            result.unusedCompleted = new ArrayList<>(unused);
            return result;
        }

        // Step 4: fill the groups, strictest first. Electives wait until the end.
        List<RequirementGroup> fillOrder = sortByFillOrder(realGroups, groupCourses);
        Map<String, GroupProgress> progressByGroup = new HashMap<>();
        List<RequirementGroup> electives = new ArrayList<>();

        for (RequirementGroup group : fillOrder) {
            if (isElective(group)) {
                electives.add(group);
                continue;
            }
            List<String> eligible = eligibleCourses(group, groupCourses, catalogue);
            GroupProgress progress = newGroupProgress(group);
            takeCourses(progress, group, eligible, unused, catalogue, false);
            finishGroup(progress, group, eligible, allCompleted);
            progressByGroup.put(group.groupId, progress);
        }

        // Step 5: fill the elective groups with the leftover courses.
        fillElectives(electives, realGroups, groupCourses, catalogue, unused, allCompleted,
                progressByGroup);

        // Step 6: put the groups back in display order and add up the totals.
        List<RequirementGroup> displayOrder = sortByDisplayOrder(realGroups);
        double creditsEarned = 0.0;
        int groupsComplete = 0;

        for (RequirementGroup group : displayOrder) {
            GroupProgress progress = progressByGroup.get(group.groupId);
            if (progress == null) {
                continue;
            }
            result.groups.add(progress);
            creditsEarned = creditsEarned + progress.creditsEarned;
            if (progress.isComplete) {
                groupsComplete++;
            }
        }

        result.groupsTotal = result.groups.size();
        result.groupsComplete = groupsComplete;
        result.creditsEarned = Math.min(creditsEarned, result.creditsRequired);
        result.unusedCompleted = new ArrayList<>(unused);
        return result;
    }

    // Calculate() steps

    /** Makes a map from upper case course code to Course. */
    private static Map<String, Course> buildCatalogue(List<Course> allCourses) {
        Map<String, Course> catalogue = new HashMap<>();
        if (allCourses == null) {
            return catalogue;
        }
        for (Course course : allCourses) {
            if (course != null && course.courseCode != null) {
                String code = course.courseCode.trim().toUpperCase();
                catalogue.put(code, course);
            }
        }
        return catalogue;
    }

    /** The completed course codes that exist in the catalogue, upper case, sorted, no repeats. */
    private static List<String> completedCoursesInCatalogue(Set<String> completed,
                                                            Map<String, Course> catalogue) {
        List<String> codes = new ArrayList<>();
        if (completed == null) {
            return codes;
        }
        for (String code : completed) {
            if (code == null) {
                continue;
            }
            String cleanCode = code.trim().toUpperCase();
            boolean known = catalogue.containsKey(cleanCode);
            if (!cleanCode.isEmpty() && known && !codes.contains(cleanCode)) {
                codes.add(cleanCode);
            }
        }
        Collections.sort(codes);
        return codes;
    }

    /** A new, empty progress record for one group. */
    private static GroupProgress newGroupProgress(RequirementGroup group) {
        GroupProgress progress = new GroupProgress();
        progress.groupId = group.groupId;
        progress.label = group.label;
        progress.ruleType = group.ruleType;
        progress.creditsNeeded = group.creditsNeeded;
        return progress;
    }

    /**
     * Moves courses from "unused" into a group until the group has enough credits.
     *
     * @param onlyGroupYear if true, only courses from the group's own year are taken
     */
    private static void takeCourses(GroupProgress progress, RequirementGroup group,
                                    List<String> candidates, List<String> unused,
                                    Map<String, Course> catalogue, boolean onlyGroupYear) {
        for (String code : candidates) {
            boolean groupIsFull = progress.creditsEarned >= group.creditsNeeded - TINY;
            if (groupIsFull) {
                break;
            }
            if (!unused.contains(code)) {
                continue;   // not completed, or already used by another group
            }
            if (onlyGroupYear && yearOf(code) != group.year) {
                continue;
            }

            Course course = catalogue.get(code);
            double credits = 0.0;
            if (course != null) {
                credits = course.credits;
            }
            if (credits <= 0) {
                continue;
            }

            unused.remove(code);
            progress.satisfiedBy.add(code);
            progress.creditsEarned = progress.creditsEarned + credits;
        }
    }

    /**
     * Caps the group's credits, marks it complete or not, and for an unfinished group
     * lists some courses that could still fill it.
     */
    private static void finishGroup(GroupProgress progress, RequirementGroup group,
                                    List<String> suggestions, Set<String> allCompleted) {
        // A 1.0 credit course in a 0.5 credit group must not count as 1.0.
        if (progress.creditsEarned > group.creditsNeeded) {
            progress.creditsEarned = group.creditsNeeded;
        }
        progress.isComplete = progress.creditsEarned >= group.creditsNeeded - TINY;

        if (progress.isComplete) {
            return;
        }
        for (String code : suggestions) {
            if (progress.remainingOptions.size() >= MAX_SUGGESTIONS) {
                break;
            }
            // Never suggest a course the student has already completed.
            if (!allCompleted.contains(code)) {
                progress.remainingOptions.add(code);
            }
        }
    }

    /**
     * Fills the elective groups in two rounds.
     * Round 1: a group for a specific year only takes courses from that year, so the
     *          Year 1 electives cannot use up a 200 level course that Year 2 needs.
     * Round 2: any course still left goes to any elective group that has room.
     */
    private static void fillElectives(List<RequirementGroup> electives,
                                      List<RequirementGroup> allGroups,
                                      Map<String, List<String>> groupCourses,
                                      Map<String, Course> catalogue,
                                      List<String> unused,
                                      Set<String> allCompleted,
                                      Map<String, GroupProgress> progressByGroup) {
        Map<String, GroupProgress> electiveProgress = new HashMap<>();
        for (RequirementGroup group : electives) {
            electiveProgress.put(group.groupId, newGroupProgress(group));
        }

        // Round 1: same year only (groups with no year are skipped here).
        for (RequirementGroup group : electives) {
            if (group.year == 0) {
                continue;
            }
            List<String> candidates = electiveAllocationOrder(group, catalogue);
            takeCourses(electiveProgress.get(group.groupId), group, candidates, unused,
                    catalogue, true);
        }

        // Round 2: any year.
        for (RequirementGroup group : electives) {
            List<String> candidates = electiveAllocationOrder(group, catalogue);
            takeCourses(electiveProgress.get(group.groupId), group, candidates, unused,
                    catalogue, false);
        }

        for (RequirementGroup group : electives) {
            GroupProgress progress = electiveProgress.get(group.groupId);
            List<String> suggestions = electiveSuggestions(group, allGroups, groupCourses, catalogue);
            finishGroup(progress, group, suggestions, allCompleted);
            progressByGroup.put(group.groupId, progress);
        }
    }

    /** The groups sorted strictest first (see the class comment). */
    private static List<RequirementGroup> sortByFillOrder(List<RequirementGroup> groups,
                                                          final Map<String, List<String>> groupCourses) {
        List<RequirementGroup> sorted = new ArrayList<>(groups);
        Collections.sort(sorted, new Comparator<RequirementGroup>() {
            @Override
            public int compare(RequirementGroup a, RequirementGroup b) {
                int rankA = fillRank(a);
                int rankB = fillRank(b);
                if (rankA != rankB) {
                    return rankA - rankB;
                }

                if (rankA <= 2) {
                    // REQUIRED, ONE_OF, CREDITS_FROM_LIST: shorter course list first.
                    int sizeA = listSize(groupCourses, a);
                    int sizeB = listSize(groupCourses, b);
                    if (sizeA != sizeB) {
                        return Integer.compare(sizeA, sizeB);
                    }
                } else if (rankA == 3) {
                    // CREDITS_FROM_SUBJECT: higher minimum level first.
                    if (a.minLevel != b.minLevel) {
                        return b.minLevel - a.minLevel;
                    }
                } else {
                    // ELECTIVE: earlier year first, "any year" (0) last.
                    int yearA = a.year;
                    int yearB = b.year;
                    if (yearA == 0) {
                        yearA = Integer.MAX_VALUE;
                    }
                    if (yearB == 0) {
                        yearB = Integer.MAX_VALUE;
                    }
                    if (yearA != yearB) {
                        return Integer.compare(yearA, yearB);
                    }
                }
                return notNull(a.groupId).compareTo(notNull(b.groupId));
            }
        });
        return sorted;
    }

    /** The groups in the order the program lists them. */
    private static List<RequirementGroup> sortByDisplayOrder(List<RequirementGroup> groups) {
        List<RequirementGroup> sorted = new ArrayList<>(groups);
        Collections.sort(sorted, new Comparator<RequirementGroup>() {
            @Override
            public int compare(RequirementGroup a, RequirementGroup b) {
                if (a.sortOrder != b.sortOrder) {
                    return a.sortOrder - b.sortOrder;
                }
                return notNull(a.groupId).compareTo(notNull(b.groupId));
            }
        });
        return sorted;
    }

    /** 0 = REQUIRED, 1 = ONE_OF, 2 = CREDITS_FROM_LIST, 3 = CREDITS_FROM_SUBJECT, 4 = ELECTIVE. */
    private static int fillRank(RequirementGroup group) {
        String type = notNull(group.ruleType);
        if (type.equals(RequirementGroup.RULE_REQUIRED)) {
            return 0;
        }
        if (type.equals(RequirementGroup.RULE_ONE_OF)) {
            return 1;
        }
        if (type.equals(RequirementGroup.RULE_CREDITS_FROM_LIST)) {
            return 2;
        }
        if (type.equals(RequirementGroup.RULE_ELECTIVE)) {
            return 4;
        }
        return 3;
    }

    /** How many courses a group names (a very large number if it names none). */
    private static int listSize(Map<String, List<String>> groupCourses, RequirementGroup group) {
        List<String> list = groupCourses.get(group.groupId);
        if (list == null) {
            return Integer.MAX_VALUE;
        }
        return list.size();
    }

    // Which courses fit a group

    /**
     * Every catalogue course that could count toward this group, in a fixed order.
     * For a group with a named list, that is the list.
     * For a subject group, it is every course in the subject within the level limits.
     */
    public static List<String> eligibleCourses(RequirementGroup group,
                                               Map<String, List<String>> groupCourses,
                                               Map<String, Course> catalogue) {
        List<String> result = new ArrayList<>();
        if (group == null) {
            return result;
        }

        if (isElective(group)) {
            return electiveAllocationOrder(group, catalogue);
        }

        if (RequirementGroup.RULE_CREDITS_FROM_SUBJECT.equals(group.ruleType)) {
            List<String> subjects = splitSubjects(group.subject);
            for (String code : catalogue.keySet()) {
                boolean rightSubject = subjects.contains(subjectOf(code));
                int level = levelOf(code);
                if (rightSubject && level > 0 && isInLevelRange(level, group)) {
                    result.add(code);
                }
            }
            Collections.sort(result);
            return result;
        }

        // A group with a named list of courses.
        List<String> listed = groupCourses.get(group.groupId);
        if (listed == null) {
            return result;
        }
        for (String code : listed) {
            if (code == null) {
                continue;
            }
            String cleanCode = code.trim().toUpperCase();
            boolean known = catalogue.containsKey(cleanCode);
            if (!cleanCode.isEmpty() && known && !result.contains(cleanCode)) {
                result.add(cleanCode);
            }
        }
        return result;
    }

    /** True for a free elective group (any course counts). */
    public static boolean isElective(RequirementGroup group) {
        return group != null && RequirementGroup.RULE_ELECTIVE.equals(group.ruleType);
    }

    /**
     * The order an elective group takes courses in: every course within its level limits,
     * with courses from the group's own year first.
     */
    static List<String> electiveAllocationOrder(RequirementGroup group, Map<String, Course> catalogue) {
        List<String> sameYear = new ArrayList<>();
        List<String> otherYears = new ArrayList<>();

        for (String code : catalogue.keySet()) {
            int level = levelOf(code);
            if (!isInLevelRange(level, group)) {
                continue;
            }
            if (group.year > 0 && yearOf(code) == group.year) {
                sameYear.add(code);
            } else {
                otherYears.add(code);
            }
        }

        Collections.sort(sameYear);
        Collections.sort(otherYears);

        List<String> result = new ArrayList<>(sameYear);
        result.addAll(otherYears);
        return result;
    }

    /**
     * Courses to suggest for an unfinished elective group: courses in the major's own
     * subjects that the program does not already name somewhere else.
     * If the group belongs to a year, only that year's courses are suggested.
     */
    public static List<String> electiveSuggestions(RequirementGroup group,
                                                   List<RequirementGroup> programGroups,
                                                   Map<String, List<String>> groupCourses,
                                                   Map<String, Course> catalogue) {
        List<String> result = new ArrayList<>();
        if (group == null) {
            return result;
        }

        // The major's subjects, main subject first.
        final List<String> subjects = splitSubjects(group.subject);
        if (subjects.isEmpty()) {
            return result;
        }

        // Every course the program already names in one of its groups.
        Set<String> alreadyNamed = new HashSet<>();
        if (programGroups != null && groupCourses != null) {
            for (RequirementGroup other : programGroups) {
                List<String> list = groupCourses.get(other.groupId);
                if (list == null) {
                    continue;
                }
                for (String code : list) {
                    alreadyNamed.add(code.trim().toUpperCase());
                }
            }
        }

        for (String code : catalogue.keySet()) {
            if (!subjects.contains(subjectOf(code))) {
                continue;
            }
            if (alreadyNamed.contains(code)) {
                continue;
            }
            int level = levelOf(code);
            if (level <= 0 || !isInLevelRange(level, group)) {
                continue;
            }
            if (group.year > 0 && yearOf(code) != group.year) {
                continue;
            }
            result.add(code);
        }

        // Main subject first, then by course code.
        Collections.sort(result, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int subjectA = subjects.indexOf(subjectOf(a));
                int subjectB = subjects.indexOf(subjectOf(b));
                if (subjectA != subjectB) {
                    return subjectA - subjectB;
                }
                return a.compareTo(b);
            }
        });
        return result;
    }

    /** True if the level is inside the group's min and max level (0 means no limit). */
    private static boolean isInLevelRange(int level, RequirementGroup group) {
        if (group.minLevel > 0 && level < group.minLevel) {
            return false;
        }
        if (group.maxLevel > 0 && level > group.maxLevel) {
            return false;
        }
        return true;
    }

    /** Splits "MA|ST" into ["MA", "ST"], upper case, no blanks or repeats. */
    private static List<String> splitSubjects(String subjectText) {
        List<String> subjects = new ArrayList<>();
        String[] parts = notNull(subjectText).split("\\|");
        for (String part : parts) {
            String subject = part.trim().toUpperCase();
            if (!subject.isEmpty() && !subjects.contains(subject)) {
                subjects.add(subject);
            }
        }
        return subjects;
    }

    // Course code helpers

    /** The year a course is usually taken in: CP104 is 1, ST362 is 3, 400 and up is 4, 0 if unknown. */
    public static int yearOf(String courseCode) {
        int level = levelOf(courseCode);
        if (level <= 0) {
            return 0;
        }
        int year = level / 100;
        if (year > 4) {
            year = 4;
        }
        return year;
    }

    /** The letters at the start of a course code: "CP104" gives "CP", "SOJE100" gives "SOJE". */
    public static String subjectOf(String courseCode) {
        if (courseCode == null) {
            return "";
        }
        String code = courseCode.trim().toUpperCase();
        int i = 0;
        while (i < code.length() && Character.isLetter(code.charAt(i))) {
            i++;
        }
        return code.substring(0, i);
    }

    /** The level of a course: "CP104" gives 100, "ST362" gives 300. Returns 0 if there is no number. */
    public static int levelOf(String courseCode) {
        if (courseCode == null) {
            return 0;
        }
        String code = courseCode.trim().toUpperCase();

        // Skip the letters at the start.
        int start = 0;
        while (start < code.length() && Character.isLetter(code.charAt(start))) {
            start++;
        }
        // Read the digits that follow.
        int end = start;
        while (end < code.length() && Character.isDigit(code.charAt(end))) {
            end++;
        }
        if (end == start) {
            return 0;   // no number in the code
        }

        int number;
        try {
            number = Integer.parseInt(code.substring(start, end));
        } catch (NumberFormatException e) {
            return 0;
        }
        if (number <= 0) {
            return 0;
        }
        // Use only the first three digits, so 1234 is treated like 123.
        while (number >= 1000) {
            number = number / 10;
        }
        return (number / 100) * 100;
    }

    /** True when the course number is 200 or higher. */
    public static boolean isSenior(String courseCode) {
        return levelOf(courseCode) >= SENIOR_LEVEL;
    }

    private static String notNull(String text) {
        if (text == null) {
            return "";
        }
        return text;
    }
}
