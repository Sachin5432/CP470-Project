package com.example.laurierpathway.data.model;

import com.example.laurierpathway.controller.ProgressCalculator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything the planner screen needs for one program, loaded from the database at once.
 *
 * When the student ticks a course, the screen runs the calculator again on this data,
 * so the checklist updates straight away without reading the database again.
 */
public class PlannerData {

    public Program program;
    public List<RequirementGroup> groups = new ArrayList<>();
    /** For each group id, the course codes the group names. */
    public Map<String, List<String>> groupCourses = new HashMap<>();
    /** Every course in the catalogue. */
    public List<Course> allCourses = new ArrayList<>();
    /** Every course the student has marked complete, in any program. */
    public Set<String> completed = new HashSet<>();
    /** Prerequisites, corequisites and exclusions for each course code. */
    public Map<String, CourseRequirements> courseRequirements = new HashMap<>();
    /** Extra notes from the calendar for this program. */
    public List<ProgramNote> programNotes = new ArrayList<>();

    /** How many students are in this program (from the Registrar's Report). 0 if unknown. */
    public int programStudents;

    /** Course registrations this term for each subject, for example CP to 5048. */
    public Map<String, Integer> subjectRegistrations = new HashMap<>();

    /** Course code to Course. Built the first time it is needed. */
    private Map<String, Course> byCode;

    /** True when the program has requirement groups from the calendar. */
    public boolean requirementsVerified() {
        return !groups.isEmpty();
    }

    /** Works out the student's progress with the current data. */
    public ProgramProgress calculate() {
        return ProgressCalculator.calculate(program, groups, groupCourses, allCourses,
                completed, requirementsVerified());
    }

    /** A map from upper case course code to Course. */
    public Map<String, Course> coursesByCode() {
        if (byCode != null) {
            return byCode;
        }
        byCode = new HashMap<>();
        for (Course course : allCourses) {
            if (course != null && course.courseCode != null) {
                String code = course.courseCode.trim().toUpperCase();
                byCode.put(code, course);
            }
        }
        return byCode;
    }

    /** Every course that can count toward one group. */
    public List<String> eligibleCourses(RequirementGroup group) {
        return ProgressCalculator.eligibleCourses(group, groupCourses, coursesByCode());
    }

    /** True if any group belongs to a specific year (honours majors are laid out by year). */
    public boolean hasYears() {
        for (RequirementGroup group : groups) {
            if (group.year > 0) {
                return true;
            }
        }
        return false;
    }

    /** True if the program is an honours major. */
    public boolean isMajor() {
        return program != null && RequirementGroup.TYPE_MAJOR.equals(program.type);
    }

    /**
     * The courses to list under a checklist row.
     * For most groups that is every course that can count toward it.
     * For an elective group (where any course counts) it is a list of related
     * courses in the major's own subjects.
     */
    public List<String> displayCourses(RequirementGroup group) {
        if (ProgressCalculator.isElective(group)) {
            return ProgressCalculator.electiveSuggestions(group, groups, groupCourses, coursesByCode());
        }
        return eligibleCourses(group);
    }

    /** Every course this program names in one of its groups. */
    public Set<String> namedCourses() {
        Set<String> named = new HashSet<>();
        for (List<String> list : groupCourses.values()) {
            named.addAll(list);
        }
        return named;
    }

    /** The prerequisites and other rules for a course, or null if there are none. */
    public CourseRequirements requirementsFor(String courseCode) {
        if (courseCode == null) {
            return null;
        }
        return courseRequirements.get(courseCode.toUpperCase());
    }

    /** The group with this id, or null. */
    public RequirementGroup group(String groupId) {
        for (RequirementGroup group : groups) {
            if (group.groupId.equals(groupId)) {
                return group;
            }
        }
        return null;
    }
}
