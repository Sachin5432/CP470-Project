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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Degree Path Planner: turns a student's completed courses into a per-program
 * checklist with completed/remaining credits and courses.
 *
 * Pure Java. No Android imports, so it is unit-testable with plain JUnit.
 *
 * <h3>How the matching works</h3>
 * A program is a list of {@link RequirementGroup} rules. Each completed course is
 * allocated to <b>at most one</b> group. That single rule is what keeps the totals
 * honest: without it, a course like PS260 would count once as a "senior Psychology"
 * credit and again as a "Brain and Behaviour" credit, and a student with 2.0 credits
 * could show 3.0 of progress.
 *
 * Allocation is greedy, most-constrained-group-first:
 * <ol>
 *   <li>REQUIRED groups - exactly one course can satisfy them, so they go first.</li>
 *   <li>ONE_OF groups, smallest course list first.</li>
 *   <li>CREDITS_FROM_LIST groups, smallest course list first.</li>
 *   <li>CREDITS_FROM_SUBJECT groups, highest minLevel first (a 300-level
 *       requirement is harder to fill than an any-level one).</li>
 * </ol>
 * Ties break on groupId so the result is deterministic.
 *
 * Greedy is not guaranteed optimal in the general case, but it is optimal for every
 * program shape in the Laurier calendar, because the explicit-list groups are
 * disjoint from each other and the subject groups are nested (any-level is a
 * superset of senior). Processing the tighter group first therefore never starves
 * the looser one. {@code ProgressCalculatorTest} pins this with the Psychology
 * minor, which is the only program where the pools genuinely overlap.
 *
 * There is deliberately no prerequisite graph. Prerequisites tell a student what
 * order to take courses in; a checklist only answers what is left.
 */
public final class ProgressCalculator {

    /** Course numbers at or above this are "senior" in Laurier's terms. */
    public static final int SENIOR_LEVEL = 200;

    /** How many suggestions to list for an unfinished open-ended group. */
    public static final int MAX_SUGGESTIONS = 8;

    private ProgressCalculator() {}

    /**
     * Evaluates one program.
     *
     * @param program      the program; {@code totalCreditsRequired} drives the bar
     * @param groups       its requirement groups, any order
     * @param groupCourses groupId to the explicit course codes for that group
     * @param allCourses   the full course catalogue, for subject/level pools
     * @param completed    course codes the student has marked complete
     * @param verified     whether these requirements came from the calendar
     */
    public static ProgramProgress calculate(Program program,
                                            List<RequirementGroup> groups,
                                            Map<String, List<String>> groupCourses,
                                            List<Course> allCourses,
                                            Set<String> completed,
                                            boolean verified) {
        ProgramProgress out = new ProgramProgress();
        out.programId = program != null ? program.programId : "";
        out.programTitle = program != null ? program.title : "";
        out.creditsRequired = program != null ? program.totalCreditsRequired : 0.0;
        out.requirementsVerified = verified;

        Map<String, Course> byCode = new HashMap<>();
        if (allCourses != null) {
            for (Course c : allCourses) {
                if (c != null && c.courseCode != null) {
                    byCode.put(c.courseCode.trim().toUpperCase(), c);
                }
            }
        }

        // Completed courses that exist in the catalogue, deduplicated, stable order.
        Set<String> pool = new LinkedHashSet<>();
        if (completed != null) {
            List<String> sorted = new ArrayList<>();
            for (String code : completed) {
                if (code == null) continue;
                String k = code.trim().toUpperCase();
                if (!k.isEmpty() && byCode.containsKey(k)) sorted.add(k);
            }
            Collections.sort(sorted);
            pool.addAll(sorted);
        }
        // The pool is consumed during allocation; keep the full set for the suggestions.
        final Set<String> completedKnown = new HashSet<>(pool);

        List<RequirementGroup> ordered = new ArrayList<>();
        if (groups != null) {
            for (RequirementGroup g : groups) if (g != null) ordered.add(g);
        }
        if (ordered.isEmpty()) {
            out.groupsTotal = 0;
            out.unusedCompleted = new ArrayList<>(pool);
            return out;
        }

        final Map<String, List<String>> gc = groupCourses != null
                ? groupCourses : new HashMap<String, List<String>>();

        // ---- allocation order ----
        List<RequirementGroup> alloc = new ArrayList<>(ordered);
        Collections.sort(alloc, new Comparator<RequirementGroup>() {
            @Override public int compare(RequirementGroup a, RequirementGroup b) {
                int ra = rank(a), rb = rank(b);
                if (ra != rb) return ra - rb;
                if (ra <= 2) {
                    int sa = size(gc, a), sb = size(gc, b);
                    if (sa != sb) return sa - sb;
                } else if (ra == 3) {
                    if (a.minLevel != b.minLevel) return b.minLevel - a.minLevel;
                } else {
                    int ya = a.year == 0 ? Integer.MAX_VALUE : a.year;
                    int yb = b.year == 0 ? Integer.MAX_VALUE : b.year;
                    if (ya != yb) return ya < yb ? -1 : 1;
                }
                return safe(a.groupId).compareTo(safe(b.groupId));
            }
        });

        Map<String, GroupProgress> results = new HashMap<>();
        List<RequirementGroup> electives = new ArrayList<>();

        for (RequirementGroup g : alloc) {
            if (isElective(g)) {
                electives.add(g);   // filled after every other rule, below
                continue;
            }
            GroupProgress gp = new GroupProgress();
            gp.groupId = g.groupId;
            gp.label = g.label;
            gp.ruleType = g.ruleType;
            gp.creditsNeeded = g.creditsNeeded;

            List<String> eligible = eligibleCourses(g, gc, byCode);

            // Pull from the shared pool until the group is filled.
            for (String code : eligible) {
                if (gp.creditsEarned >= g.creditsNeeded - 1e-9) break;
                if (!pool.contains(code)) continue;
                Course c = byCode.get(code);
                double credits = c != null ? c.credits : 0.0;
                if (credits <= 0) continue;
                pool.remove(code);
                gp.satisfiedBy.add(code);
                gp.creditsEarned += credits;
            }
            // A course bigger than the group's need must not inflate the total.
            if (gp.creditsEarned > g.creditsNeeded) gp.creditsEarned = g.creditsNeeded;
            gp.isComplete = gp.creditsEarned >= g.creditsNeeded - 1e-9;

            if (!gp.isComplete) {
                for (String code : eligible) {
                    if (gp.remainingOptions.size() >= MAX_SUGGESTIONS) break;
                    // Never suggest a course the student already has. Any completed course
                    // eligible here was taken by a stricter group (or this one), so
                    // listing it under "still need" would be wrong.
                    if (!completedKnown.contains(code)) gp.remainingOptions.add(code);
                }
            }
            results.put(g.groupId, gp);
        }

        // ---- free electives: two passes ----
        // Pass 1: each year's elective slot takes only courses of its own year, so a Year 1
        // slot cannot swallow a 200-level course that Year 2's slot needs. Pass 2: whatever
        // is left goes to any slot with room, any-year remainder last.
        Map<String, GroupProgress> electiveProgress = new HashMap<>();
        for (RequirementGroup g : electives) {
            GroupProgress gp = new GroupProgress();
            gp.groupId = g.groupId;
            gp.label = g.label;
            gp.ruleType = g.ruleType;
            gp.creditsNeeded = g.creditsNeeded;
            electiveProgress.put(g.groupId, gp);
        }
        for (int pass = 0; pass < 2; pass++) {
            for (RequirementGroup g : electives) {
                if (pass == 0 && g.year == 0) continue;
                GroupProgress gp = electiveProgress.get(g.groupId);
                for (String code : electiveAllocationOrder(g, byCode)) {
                    if (gp.creditsEarned >= g.creditsNeeded - 1e-9) break;
                    if (!pool.contains(code)) continue;
                    if (pass == 0 && yearOf(code) != g.year) continue;
                    Course c = byCode.get(code);
                    double credits = c != null ? c.credits : 0.0;
                    if (credits <= 0) continue;
                    pool.remove(code);
                    gp.satisfiedBy.add(code);
                    gp.creditsEarned += credits;
                }
            }
        }
        for (RequirementGroup g : electives) {
            GroupProgress gp = electiveProgress.get(g.groupId);
            if (gp.creditsEarned > g.creditsNeeded) gp.creditsEarned = g.creditsNeeded;
            gp.isComplete = gp.creditsEarned >= g.creditsNeeded - 1e-9;
            if (!gp.isComplete) {
                for (String code : electiveSuggestions(g, ordered, gc, byCode)) {
                    if (gp.remainingOptions.size() >= MAX_SUGGESTIONS) break;
                    if (!completedKnown.contains(code)) gp.remainingOptions.add(code);
                }
            }
            results.put(g.groupId, gp);
        }

        // ---- assemble in display order ----
        List<RequirementGroup> display = new ArrayList<>(ordered);
        Collections.sort(display, new Comparator<RequirementGroup>() {
            @Override public int compare(RequirementGroup a, RequirementGroup b) {
                if (a.sortOrder != b.sortOrder) return a.sortOrder - b.sortOrder;
                return safe(a.groupId).compareTo(safe(b.groupId));
            }
        });

        double earned = 0.0;
        int done = 0;
        for (RequirementGroup g : display) {
            GroupProgress gp = results.get(g.groupId);
            if (gp == null) continue;
            out.groups.add(gp);
            earned += gp.creditsEarned;
            if (gp.isComplete) done++;
        }
        out.groupsTotal = out.groups.size();
        out.groupsComplete = done;
        out.creditsEarned = Math.min(earned, out.creditsRequired);
        out.unusedCompleted = new ArrayList<>(pool);
        return out;
    }

    /** Convenience overload: assumes requirements are verified. */
    public static ProgramProgress calculate(Program program,
                                            List<RequirementGroup> groups,
                                            Map<String, List<String>> groupCourses,
                                            List<Course> allCourses,
                                            Set<String> completed) {
        return calculate(program, groups, groupCourses, allCourses, completed, true);
    }

    /**
     * Every catalogue course that could satisfy this group, in a stable order.
     * For explicit-list rules that is the stored list; for subject rules it is
     * derived from the catalogue by prefix and level window.
     */
    public static List<String> eligibleCourses(RequirementGroup g,
                                               Map<String, List<String>> groupCourses,
                                               Map<String, Course> byCode) {
        List<String> out = new ArrayList<>();
        if (g == null) return out;

        if (isElective(g)) {
            return electiveAllocationOrder(g, byCode);
        }

        if (RequirementGroup.RULE_CREDITS_FROM_SUBJECT.equals(g.ruleType)) {
            Set<String> subjects = new HashSet<>();
            for (String s : safe(g.subject).split("\\|")) {
                String t = s.trim().toUpperCase();
                if (!t.isEmpty()) subjects.add(t);
            }
            List<String> hits = new ArrayList<>();
            for (String code : byCode.keySet()) {
                if (!subjects.contains(subjectOf(code))) continue;
                int lvl = levelOf(code);
                if (lvl <= 0) continue;
                if (g.minLevel > 0 && lvl < g.minLevel) continue;
                if (g.maxLevel > 0 && lvl > g.maxLevel) continue;
                hits.add(code);
            }
            Collections.sort(hits);
            return hits;
        }

        List<String> listed = groupCourses.get(g.groupId);
        if (listed != null) {
            for (String code : listed) {
                if (code == null) continue;
                String k = code.trim().toUpperCase();
                if (!k.isEmpty() && byCode.containsKey(k) && !out.contains(k)) out.add(k);
            }
        }
        return out;
    }

    /** True for a free-elective group (any course counts). */
    public static boolean isElective(RequirementGroup g) {
        return g != null && RequirementGroup.RULE_ELECTIVE.equals(g.ruleType);
    }

    /** The year band a course is normally taken in: 1..4 from its number, 400+ is 4, 0 if none. */
    public static int yearOf(String courseCode) {
        int level = levelOf(courseCode);
        return level <= 0 ? 0 : Math.min(4, level / 100);
    }

    /**
     * Allocation order for a free-elective group: every catalogue course inside its level
     * window, with courses of the group's own year first so a Year 2 elective slot takes
     * a 200-level course before a 100-level one.
     */
    static List<String> electiveAllocationOrder(RequirementGroup g, Map<String, Course> byCode) {
        List<String> same = new ArrayList<>(), other = new ArrayList<>();
        for (String code : byCode.keySet()) {
            int lvl = levelOf(code);
            if (g.minLevel > 0 && lvl < g.minLevel) continue;
            if (g.maxLevel > 0 && lvl > g.maxLevel) continue;
            (g.year > 0 && yearOf(code) == g.year ? same : other).add(code);
        }
        Collections.sort(same);
        Collections.sort(other);
        same.addAll(other);
        return same;
    }

    /**
     * Related courses to suggest for a free-elective group: courses in the major's own
     * subjects ({@code g.subject}), in the group's year when it has one, that the program
     * does not already require or list elsewhere - "electives related to the major".
     */
    public static List<String> electiveSuggestions(RequirementGroup g,
                                                   List<RequirementGroup> programGroups,
                                                   Map<String, List<String>> groupCourses,
                                                   Map<String, Course> byCode) {
        List<String> out = new ArrayList<>();
        if (g == null) return out;
        // Ordered: the major's main subject first (g.subject lists it first).
        final List<String> subjects = new ArrayList<>();
        for (String s : safe(g.subject).split("\\|")) {
            String t = s.trim().toUpperCase();
            if (!t.isEmpty() && !subjects.contains(t)) subjects.add(t);
        }
        if (subjects.isEmpty()) return out;
        Set<String> listedElsewhere = new HashSet<>();
        if (programGroups != null && groupCourses != null) {
            for (RequirementGroup other : programGroups) {
                List<String> l = groupCourses.get(other.groupId);
                if (l != null) for (String c : l) listedElsewhere.add(c.trim().toUpperCase());
            }
        }
        for (String code : byCode.keySet()) {
            if (!subjects.contains(subjectOf(code))) continue;
            if (listedElsewhere.contains(code)) continue;
            int lvl = levelOf(code);
            if (lvl <= 0) continue;
            if (g.minLevel > 0 && lvl < g.minLevel) continue;
            if (g.maxLevel > 0 && lvl > g.maxLevel) continue;
            if (g.year > 0 && yearOf(code) != g.year) continue;
            out.add(code);
        }
        Collections.sort(out, new Comparator<String>() {
            @Override public int compare(String a, String b) {
                int sa = subjects.indexOf(subjectOf(a)), sb = subjects.indexOf(subjectOf(b));
                if (sa != sb) return sa - sb;
                return a.compareTo(b);
            }
        });
        return out;
    }

    /** Leading letters of a course code: "CP104" to "CP", "SOJE100" to "SOJE". */
    public static String subjectOf(String courseCode) {
        if (courseCode == null) return "";
        String s = courseCode.trim().toUpperCase();
        int i = 0;
        while (i < s.length() && Character.isLetter(s.charAt(i))) i++;
        return s.substring(0, i);
    }

    /**
     * Level band of a course: "CP104" to 100, "ST362" to 300.
     * Returns 0 when the code carries no number.
     */
    public static int levelOf(String courseCode) {
        if (courseCode == null) return 0;
        String s = courseCode.trim().toUpperCase();
        int i = 0;
        while (i < s.length() && Character.isLetter(s.charAt(i))) i++;
        int j = i;
        while (j < s.length() && Character.isDigit(s.charAt(j))) j++;
        if (j == i) return 0;
        try {
            int n = Integer.parseInt(s.substring(i, j));
            if (n <= 0) return 0;
            while (n >= 1000) n /= 10;
            return (n / 100) * 100;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** True when the course number is 200 or above. */
    public static boolean isSenior(String courseCode) {
        return levelOf(courseCode) >= SENIOR_LEVEL;
    }

    private static int rank(RequirementGroup g) {
        String t = safe(g.ruleType);
        if (RequirementGroup.RULE_REQUIRED.equals(t)) return 0;
        if (RequirementGroup.RULE_ONE_OF.equals(t)) return 1;
        if (RequirementGroup.RULE_CREDITS_FROM_LIST.equals(t)) return 2;
        if (RequirementGroup.RULE_ELECTIVE.equals(t)) return 4;
        return 3;
    }

    private static int size(Map<String, List<String>> gc, RequirementGroup g) {
        List<String> l = gc.get(g.groupId);
        return l == null ? Integer.MAX_VALUE : l.size();
    }

    private static String safe(String s) {
        return s == null ? "" : s;
    }
}
