package com.example.laurierpathway.data.model;

import com.example.laurierpathway.controller.ProgressCalculator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything the checklist screen needs for one program, loaded in one repository call.
 *
 * <p>The screen keeps this and re-runs {@link ProgressCalculator} itself after every tick,
 * so ticking a course updates the checklist immediately without another database round
 * trip. The calculation over the whole catalogue takes well under a millisecond.
 */
public class PlannerData {

    public Program program;
    public List<RequirementGroup> groups = new ArrayList<>();
    /** groupId to the explicit course codes for that group. */
    public Map<String, List<String>> groupCourses = new HashMap<>();
    /** The full catalogue: subject/level pools are derived from it. */
    public List<Course> allCourses = new ArrayList<>();
    /** Every course the student has marked complete, in any program. */
    public Set<String> completed = new HashSet<>();
    /** Calendar prerequisites / co-requisites / exclusions, by course code. */
    public Map<String, CourseRequirements> courseRequirements = new HashMap<>();
    /** Calendar lines for this program that are not checklist rules. */
    public List<ProgramNote> programNotes = new ArrayList<>();

    private Map<String, Course> byCode;

    /** Requirements are "verified" when the calendar supplied any for this program. */
    public boolean requirementsVerified() {
        return !groups.isEmpty();
    }

    /** Runs the calculator over the current state. */
    public ProgramProgress calculate() {
        return ProgressCalculator.calculate(program, groups, groupCourses, allCourses,
                completed, requirementsVerified());
    }

    /** Catalogue lookup by upper-case code. Built once, on first use. */
    public Map<String, Course> coursesByCode() {
        if (byCode == null) {
            Map<String, Course> map = new HashMap<>();
            for (Course c : allCourses) {
                if (c != null && c.courseCode != null) {
                    map.put(c.courseCode.trim().toUpperCase(), c);
                }
            }
            byCode = map;
        }
        return byCode;
    }

    /** Every catalogue course that could satisfy one group, as the calculator sees it. */
    public List<String> eligibleCourses(RequirementGroup group) {
        return ProgressCalculator.eligibleCourses(group, groupCourses, coursesByCode());
    }

    /** True for an honours major laid out year by year in the calendar. */
    public boolean hasYears() {
        for (RequirementGroup g : groups) if (g.year > 0) return true;
        return false;
    }

    /** Whether the program is an honours degree major. */
    public boolean isMajor() {
        return program != null && RequirementGroup.TYPE_MAJOR.equals(program.type);
    }

    /**
     * The courses a checklist row lists. For most rules that is every course that can
     * satisfy it; for a free-elective row (where any course counts) it is the related
     * courses in the major's own subjects that the program doesn't already require.
     */
    public List<String> displayCourses(RequirementGroup group) {
        if (ProgressCalculator.isElective(group)) {
            return ProgressCalculator.electiveSuggestions(group, groups, groupCourses, coursesByCode());
        }
        return eligibleCourses(group);
    }

    /** Every course this program names explicitly (required, one-of and list rules). */
    public java.util.Set<String> namedCourses() {
        java.util.Set<String> out = new HashSet<>();
        for (List<String> l : groupCourses.values()) out.addAll(l);
        return out;
    }

    /** What the calendar says this course requires, or null when it lists nothing. */
    public CourseRequirements requirementsFor(String courseCode) {
        return courseCode == null ? null : courseRequirements.get(courseCode.toUpperCase());
    }

    /** The group with this id, or null. */
    public RequirementGroup group(String groupId) {
        for (RequirementGroup g : groups) {
            if (g.groupId.equals(groupId)) return g;
        }
        return null;
    }
}
