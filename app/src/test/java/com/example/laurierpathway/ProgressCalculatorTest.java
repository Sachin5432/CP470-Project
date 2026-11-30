package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.controller.ProgressCalculator;
import com.example.laurierpathway.data.db.CsvReader;
import com.example.laurierpathway.data.db.DatabaseSeeder;
import com.example.laurierpathway.data.model.Course;
import com.example.laurierpathway.data.model.GroupProgress;
import com.example.laurierpathway.data.model.Program;
import com.example.laurierpathway.data.model.ProgramProgress;
import com.example.laurierpathway.data.model.RequirementGroup;

import org.junit.BeforeClass;
import org.junit.Test;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Degree Path Planner algorithm, against the real calendar data in {@code assets/}.
 *
 * <p>JUnit port of the 116-assertion harness that shipped with the planner spec. The cases
 * that matter most for regressions are the Psychology overlap tests (no course counted
 * twice) and the two global loops over every program (invariants and reachability).
 */
public class ProgressCalculatorTest {

    private static final double EPS = 1e-9;

    private static final List<Course> courses = new ArrayList<>();
    private static final Map<String, Course> byCode = new HashMap<>();
    private static final Map<String, Program> programs = new HashMap<>();
    private static final Map<String, List<RequirementGroup>> groupsByProgram = new HashMap<>();
    private static final Map<String, List<String>> groupCourses = new HashMap<>();

    // ------------------------------------------------------------ loading

    private static InputStream asset(String name) throws IOException {
        for (String path : new String[]{"src/main/assets/" + name, "app/src/main/assets/" + name}) {
            File f = new File(path);
            if (f.isFile()) return new FileInputStream(f);
        }
        throw new IOException("asset not found: " + name);
    }

    @BeforeClass
    public static void load() throws IOException {
        for (List<String> r : CsvReader.readRows(asset(DatabaseSeeder.FILE_COURSES))) {
            Course c = new Course(r.get(0), r.get(1), Double.parseDouble(r.get(2)));
            courses.add(c);
            byCode.put(c.courseCode, c);
        }
        for (List<String> r : CsvReader.readRows(asset(DatabaseSeeder.FILE_PROGRAMS))) {
            programs.put(r.get(0), new Program(r.get(0), r.get(1), r.get(2), r.get(3), r.get(4),
                    r.get(5), Double.parseDouble(r.get(6)), 0, 0, 0));
        }
        for (List<String> r : CsvReader.readRows(asset(DatabaseSeeder.FILE_REQUIREMENT_GROUPS))) {
            RequirementGroup g = new RequirementGroup(r.get(1), r.get(0),
                    Integer.parseInt(r.get(2)), r.get(3), Double.parseDouble(r.get(4)), r.get(5),
                    Integer.parseInt(r.get(6)), Integer.parseInt(r.get(7)), r.get(8),
                    r.size() > 9 ? Integer.parseInt(r.get(9)) : 0);
            if (!groupsByProgram.containsKey(g.programId)) {
                groupsByProgram.put(g.programId, new ArrayList<RequirementGroup>());
            }
            groupsByProgram.get(g.programId).add(g);
        }
        for (List<String> r : CsvReader.readRows(asset(DatabaseSeeder.FILE_REQUIREMENT_GROUP_COURSES))) {
            if (!groupCourses.containsKey(r.get(0))) groupCourses.put(r.get(0), new ArrayList<String>());
            groupCourses.get(r.get(0)).add(r.get(1));
        }
    }

    private static Set<String> set(String... codes) {
        return new LinkedHashSet<>(Arrays.asList(codes));
    }

    private static ProgramProgress calc(String pid, Set<String> completed) {
        List<RequirementGroup> groups = groupsByProgram.containsKey(pid)
                ? groupsByProgram.get(pid) : new ArrayList<RequirementGroup>();
        return ProgressCalculator.calculate(programs.get(pid), groups, groupCourses, courses,
                completed, !groups.isEmpty());
    }

    private static GroupProgress g(ProgramProgress p, int i) {
        return p.groups.get(i);
    }

    private static boolean noDuplicates(ProgramProgress p) {
        Set<String> seen = new HashSet<>();
        for (GroupProgress gp : p.groups) {
            for (String c : gp.satisfiedBy) if (!seen.add(c)) return false;
        }
        return true;
    }

    private static int countAllocated(ProgramProgress p) {
        int n = 0;
        for (GroupProgress gp : p.groups) n += gp.satisfiedBy.size();
        return n;
    }

    // ------------------------------------------------------------ data shape

    private static boolean isMajor(String programId) {
        return programId.startsWith("MAJ_");
    }

    @Test
    public void assetsHoldTheScrapedRequirements() {
        int minorGroups = 0, majorGroups = 0, minorPrograms = 0, majorPrograms = 0;
        for (Map.Entry<String, List<RequirementGroup>> e : groupsByProgram.entrySet()) {
            if (isMajor(e.getKey())) { majorGroups += e.getValue().size(); majorPrograms++; }
            else { minorGroups += e.getValue().size(); minorPrograms++; }
        }
        int minorRows = 0;
        for (Map.Entry<String, List<String>> e : groupCourses.entrySet()) {
            if (e.getKey().startsWith("G")) minorRows += e.getValue().size();
        }
        // minors, options and concentrations: the planner spec's 44 + the Physics Minor
        assertEquals(161, minorGroups);
        assertEquals(452, minorRows);
        assertEquals(45, minorPrograms);
        // honours majors parsed from the calendar's program pages
        assertEquals(80, majorPrograms);
        assertTrue(majorGroups > 1000);
        assertEquals(2365, courses.size());
    }

    // ------------------------------------------------------------ honours majors

    private static final String CS_MAJOR = "MAJ_HBSC_COMPUTER_SCIENCE";

    @Test
    public void csMajorIsInTheCatalogueYearByYear() {
        Program p = programs.get(CS_MAJOR);
        assertEquals("Honours BSc Computer Science", p.title);
        assertEquals("MAJOR", p.type);
        assertEquals(20.0, p.totalCreditsRequired, EPS);

        double sum = 0;
        Set<String> year1Required = new HashSet<>(), year2Required = new HashSet<>();
        for (RequirementGroup g : groupsByProgram.get(CS_MAJOR)) {
            sum += g.creditsNeeded;
            List<String> listed = groupCourses.get(g.groupId);
            if (RequirementGroup.RULE_REQUIRED.equals(g.ruleType) && listed != null) {
                if (g.year == 1) year1Required.addAll(listed);
                if (g.year == 2) year2Required.addAll(listed);
            }
        }
        assertEquals("rules add up to the degree total", 20.0, sum, EPS);
        assertTrue(year1Required.containsAll(Arrays.asList("CP104", "CP164", "MA103")));
        assertTrue(year2Required.containsAll(Arrays.asList("CP213", "CP214", "CP216", "CP220", "CP264")));
    }

    private static RequirementGroup electiveOfYear(String programId, int year) {
        for (RequirementGroup g : groupsByProgram.get(programId)) {
            if (ProgressCalculator.isElective(g) && g.year == year) return g;
        }
        throw new AssertionError("no year " + year + " elective in " + programId);
    }

    private static GroupProgress progressOf(ProgramProgress p, String groupId) {
        for (GroupProgress gp : p.groups) if (gp.groupId.equals(groupId)) return gp;
        throw new AssertionError("no group " + groupId);
    }

    @Test
    public void electivesTakeAnyCourseButRequiredCoursesGoToTheirRow() {
        ProgramProgress p = calc(CS_MAJOR, set("CP104", "CP213", "HI132"));
        RequirementGroup y1 = electiveOfYear(CS_MAJOR, 1);
        // HI132 (a history course) is not named by the CS major: it fills a Year 1 elective.
        assertEquals(Collections.singletonList("HI132"), progressOf(p, y1.groupId).satisfiedBy);
        // CP213 is a Year 2 required course, so it never lands in an elective.
        for (GroupProgress gp : p.groups) {
            if (gp.satisfiedBy.contains("CP213")) {
                assertEquals(RequirementGroup.RULE_REQUIRED, gp.ruleType);
            }
        }
        assertTrue(p.unusedCompleted.isEmpty());
    }

    @Test
    public void yearElectivesPreferCoursesOfTheirOwnYear() {
        // CP202 is a 200-level CP course the major does not require.
        ProgramProgress p = calc(CS_MAJOR, set("CP202"));
        RequirementGroup y2 = electiveOfYear(CS_MAJOR, 2);
        assertEquals(Collections.singletonList("CP202"), progressOf(p, y2.groupId).satisfiedBy);
    }

    @Test
    public void electiveSuggestionsAreRelatedCoursesTheMajorDoesNotRequire() {
        RequirementGroup y2 = electiveOfYear(CS_MAJOR, 2);
        List<String> suggestions = ProgressCalculator.electiveSuggestions(
                y2, groupsByProgram.get(CS_MAJOR), groupCourses, byCode);
        assertFalse(suggestions.isEmpty());
        assertTrue(suggestions.contains("CP202"));
        for (String code : suggestions) {
            assertEquals(code + " is not a Year 2 course", 2, ProgressCalculator.yearOf(code));
            String subject = ProgressCalculator.subjectOf(code);
            assertTrue(code + " is not a CS/math course", subject.equals("CP") || subject.equals("MA"));
        }
        assertFalse("required courses are not offered as electives", suggestions.contains("CP213"));
        assertFalse(suggestions.contains("CP264"));
    }

    // ------------------------------------------------------------ helpers

    @Test
    public void levelAndSubjectAreDerivedFromTheCode() {
        assertEquals(100, ProgressCalculator.levelOf("CP104"));
        assertEquals(300, ProgressCalculator.levelOf("ST362"));
        assertEquals(100, ProgressCalculator.levelOf("cp104"));
        assertEquals(100, ProgressCalculator.levelOf("SOJE100"));
        assertEquals(200, ProgressCalculator.levelOf("MUAC255"));
        assertEquals(0, ProgressCalculator.levelOf("ABC"));
        assertEquals(0, ProgressCalculator.levelOf(null));
        assertEquals(0, ProgressCalculator.levelOf(""));
        assertEquals(100, ProgressCalculator.levelOf("BU1000"));
        assertEquals("CP", ProgressCalculator.subjectOf("CP104"));
        assertEquals("SOJE", ProgressCalculator.subjectOf("SOJE100"));
        assertEquals("", ProgressCalculator.subjectOf(null));
        assertTrue(ProgressCalculator.isSenior("CP213"));
        assertFalse(ProgressCalculator.isSenior("CP104"));
    }

    // ------------------------------------------------------------ Computer Science Minor

    @Test
    public void csMinorWithNothingDone() {
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE", set());
        assertEquals(3.0, p.creditsRequired, EPS);
        assertEquals(0.0, p.creditsEarned, EPS);
        assertEquals(3.0, p.creditsRemaining(), EPS);
        assertEquals(0, p.percent());
        assertEquals(4, p.groupsTotal);
        assertEquals(0, p.groupsComplete);
        assertFalse(p.isComplete());
        assertTrue(p.requirementsVerified);
        assertTrue(g(p, 0).remainingOptions.contains("CP104"));
    }

    @Test
    public void csMinorWithTheThreeCoreCoursesDone() {
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE", set("CP104", "CP164", "CP213"));
        assertEquals(1.5, p.creditsEarned, EPS);
        assertEquals(1.5, p.creditsRemaining(), EPS);
        assertEquals(50, p.percent());
        assertEquals(3, p.groupsComplete);
        assertTrue(g(p, 0).isComplete);
        assertEquals(Collections.singletonList("CP104"), g(p, 0).satisfiedBy);
        assertTrue(g(p, 1).isComplete);
        assertEquals(Collections.singletonList("CP164"), g(p, 1).satisfiedBy);
        assertFalse(g(p, 3).isComplete);
        assertEquals(1.5, g(p, 3).creditsRemaining(), EPS);
    }

    @Test
    public void phantomCourseCodesAreNeverCredited() {
        // The calendar lists "CP164 (or CP114)" but CP114 has no row in courses.csv.
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE", set("CP104", "CP114", "CP213"));
        assertEquals(1.0, p.creditsEarned, EPS);
        assertTrue(g(p, 1).satisfiedBy.isEmpty());
        assertFalse(g(p, 1).isComplete);
        assertFalse(p.unusedCompleted.contains("CP114"));
    }

    @Test
    public void juniorCoursesDoNotFillASeniorGroup() {
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE",
                set("CP104", "CP164", "CP213", "CP102", "CP103"));
        assertEquals(1.5, p.creditsEarned, EPS);
        assertTrue(p.unusedCompleted.contains("CP102"));
        assertTrue(p.unusedCompleted.contains("CP103"));
    }

    @Test
    public void suggestionsNeverIncludeACourseAlreadyCompleted() {
        // CP213 fills the required OOP row; it is also a senior CP course, but the senior
        // row must not then list it under "still need".
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE", set("CP104", "CP164", "CP213", "CP264"));
        assertEquals(Collections.singletonList("CP213"), g(p, 2).satisfiedBy);
        assertFalse(g(p, 3).isComplete);
        assertFalse(g(p, 3).remainingOptions.contains("CP213"));
        assertFalse(g(p, 3).remainingOptions.contains("CP264"));
        assertEquals(ProgressCalculator.MAX_SUGGESTIONS, g(p, 3).remainingOptions.size());
    }

    @Test
    public void csMinorFullyComplete() {
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE",
                set("CP104", "CP164", "CP213", "CP264", "CP312", "CP317"));
        assertEquals(3.0, p.creditsEarned, EPS);
        assertEquals(0.0, p.creditsRemaining(), EPS);
        assertEquals(100, p.percent());
        assertTrue(p.isComplete());
        assertEquals(0, p.unusedCompleted.size());
    }

    @Test
    public void aGroupNeverOvershootsAndExtrasAreReportedUnused() {
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE", set("CP104", "CP164", "CP213",
                "CP264", "CP312", "CP317", "CP320", "CP372", "CP411"));
        assertEquals(3.0, p.creditsEarned, EPS);
        assertEquals(1.5, g(p, 3).creditsEarned, EPS);
        assertEquals(100, p.percent());
        assertTrue(p.unusedCompleted.size() >= 3);
    }

    // ------------------------------------------------------------ other shapes

    @Test
    public void uxMinorIsSevenRequiredCourses() {
        ProgramProgress p = calc("MINOR_UX",
                set("UX100", "UX103", "UX115", "UX205", "UX215", "UX230", "UX306"));
        assertEquals(3.5, p.creditsRequired, EPS);
        assertEquals(3.5, p.creditsEarned, EPS);
        assertEquals(100, p.percent());
        assertEquals(7, p.groupsTotal);
        assertTrue(p.isComplete());

        p = calc("MINOR_UX", set("UX100", "UX103", "UX115"));
        assertEquals(1.5, p.creditsEarned, EPS);
        assertEquals(43, p.percent());
    }

    @Test
    public void psychologyOverlapNeverCountsACourseTwice() {
        // PS101 + PS102 (1.0) + PS260 + PS270 + PS280 (1.5) = 2.5 credits actually held.
        ProgramProgress p = calc("MINOR_PSYCHOLOGY", set("PS101", "PS102", "PS260", "PS270", "PS280"));
        assertEquals(2.5, p.creditsEarned, EPS);
        assertTrue(g(p, 2).isComplete);
        assertTrue(g(p, 3).isComplete);
        assertTrue(g(p, 4).isComplete);
        assertFalse(g(p, 5).isComplete);
        assertEquals(5, countAllocated(p));
        assertTrue(noDuplicates(p));
    }

    @Test
    public void psychologyFullThreeCredits() {
        ProgramProgress p = calc("MINOR_PSYCHOLOGY",
                set("PS101", "PS102", "PS260", "PS270", "PS280", "PS261"));
        assertEquals(3.0, p.creditsEarned, EPS);
        assertEquals(100, p.percent());
        assertTrue(p.isComplete());
        assertTrue(noDuplicates(p));
    }

    @Test
    public void psychologyCreditsWithoutTheDistributionCountTwoNotThree() {
        // 3.0 credits held, but four are brain-area: social and applied breadth stay empty.
        ProgramProgress p = calc("MINOR_PSYCHOLOGY",
                set("PS101", "PS102", "PS260", "PS261", "PS262", "PS263"));
        assertTrue(g(p, 2).isComplete);
        assertFalse(g(p, 3).isComplete);
        assertFalse(g(p, 4).isComplete);
        assertTrue(noDuplicates(p));
        assertEquals(2.0, p.creditsEarned, EPS);
        assertEquals(2, p.unusedCompleted.size());
        assertTrue(g(p, 3).remainingOptions.contains("PS270"));
    }

    @Test
    public void historyIsFreeChoiceWithinTheSubject() {
        assertEquals(1, calc("MINOR_HISTORY", set()).groupsTotal);
        ProgramProgress p = calc("MINOR_HISTORY",
                set("HI102", "HI128", "HI201", "HI205", "HI290", "HI301"));
        assertEquals(3.0, p.creditsEarned, EPS);
        assertTrue(p.isComplete());
        p = calc("MINOR_HISTORY", set("HI102", "HI128"));
        assertEquals(1.0, p.creditsEarned, EPS);
        assertEquals(33, p.percent());
    }

    @Test
    public void englishHundredLevelWindowIsEnforced() {
        ProgramProgress p = calc("MINOR_ENGLISH",
                set("EN200", "EN201", "EN206", "EN209", "EN210", "EN211"));
        assertFalse(g(p, 0).isComplete);
        assertTrue(g(p, 1).isComplete);
        assertEquals(2.0, p.creditsEarned, EPS);
        p = calc("MINOR_ENGLISH", set("EN101", "EN107", "EN200", "EN201", "EN206", "EN209"));
        assertEquals(3.0, p.creditsEarned, EPS);
        assertTrue(p.isComplete());
    }

    @Test
    public void philosophyNestedGroupsCompleteWithAllSeniorCourses() {
        ProgramProgress p = calc("MINOR_PHILOSOPHY",
                set("PP201", "PP203", "PP204", "PP207", "PP209", "PP211"));
        assertEquals(3.0, p.creditsEarned, EPS);
        assertTrue(p.isComplete());
        assertTrue(g(p, 0).isComplete);
        assertTrue(g(p, 1).isComplete);
        assertTrue(noDuplicates(p));
    }

    @Test
    public void mathMinorDrawsOnAMultiSubjectPool() {
        ProgramProgress p = calc("MINOR_MATHEMATICS",
                set("MA103", "MA122", "ST259", "ST260", "MA200", "MA201"));
        assertEquals(3.0, p.creditsEarned, EPS);
        assertTrue(p.isComplete());
        assertTrue(g(p, 2).isComplete);
    }

    @Test
    public void dataAnalyticsOptionIsFiveCredits() {
        ProgramProgress p = calc("OPT_DATA_ANALYTICS", set());
        assertEquals(5.0, p.creditsRequired, EPS);
        assertEquals(10, p.groupsTotal);

        p = calc("OPT_DATA_ANALYTICS", set("CP104", "DATA100", "DATA200", "MA103", "MA122",
                "MA200", "ST259", "ST260", "ST362", "ST344"));
        assertEquals(5.0, p.creditsEarned, EPS);
        assertEquals(100, p.percent());
        assertTrue(p.isComplete());

        p = calc("OPT_DATA_ANALYTICS", set("CP104", "DATA100", "DATA200", "MA103", "MA122",
                "MA200", "ST259", "ST260", "ST362", "ST230"));
        assertFalse("200-level ST must not fill the 300-level group", g(p, 9).isComplete);
    }

    // ------------------------------------------------------------ edge cases

    @Test
    public void unknownCodesAndNullsAreIgnored() {
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE", set("NOTACOURSE", "ZZ999", "CP104"));
        assertEquals(0.5, p.creditsEarned, EPS);
        assertEquals(0, p.unusedCompleted.size());

        p = ProgressCalculator.calculate(programs.get("MINOR_COMPUTER_SCIENCE"),
                groupsByProgram.get("MINOR_COMPUTER_SCIENCE"), groupCourses, courses, null, true);
        assertEquals(0.0, p.creditsEarned, EPS);

        p = ProgressCalculator.calculate(programs.get("MINOR_COMPUTER_SCIENCE"),
                null, groupCourses, courses, set("CP104"), true);
        assertEquals(0, p.groupsTotal);
        assertEquals(0, p.percent());
    }

    @Test
    public void lowercaseAndDuplicateCompletionsCountOnce() {
        ProgramProgress p = calc("MINOR_COMPUTER_SCIENCE", set("cp104", "CP104", " CP104 "));
        assertEquals(0.5, p.creditsEarned, EPS);
        assertTrue(noDuplicates(p));
    }

    @Test
    public void minorsTheCalendarLacksAreGoneAndEveryProgramHasRequirements() {
        for (String pid : Arrays.asList("MINOR_KINESIOLOGY", "MINOR_HEALTH_SCIENCES",
                "MINOR_INTERNATIONAL_EDUCATION")) {
            assertFalse(pid + " is not a 2026/27 program", programs.containsKey(pid));
        }
        for (String pid : programs.keySet()) {
            assertTrue(pid + " has no requirements", groupsByProgram.containsKey(pid));
        }
        ProgramProgress p = calc("MINOR_GEOGRAPHY", set("GG101", "GG102", "GG260"));
        assertTrue(p.requirementsVerified);
        assertEquals(4, p.groupsTotal);
        assertEquals(1.5, p.creditsEarned, EPS);
    }

    @Test
    public void physicsMinorFollowsTheCalendar() {
        // PC131, PC132 (or PC141, PC142); PC212; PC242; 1.0 additional senior PC credit.
        ProgramProgress p = calc("MINOR_PHYSICS", set());
        assertTrue(p.requirementsVerified);
        assertEquals(3.0, p.creditsRequired, EPS);
        assertEquals(5, p.groupsTotal);

        p = calc("MINOR_PHYSICS", set("PC141", "PC142", "PC212", "PC242", "PC234", "PC235"));
        assertEquals("the life-sciences alternatives count", 3.0, p.creditsEarned, EPS);
        assertTrue(p.isComplete());
    }

    @Test
    public void musicCreditsMatchTheCalendar() {
        assertEquals(0.25, byCode.get("MUMI151A").credits, EPS);   // A half: 0.25
        assertEquals(0.5, byCode.get("MUMI151B").credits, EPS);    // B (Fall/Winter): 0.5
        assertEquals(0.25, byCode.get("MUMI103").credits, EPS);
        assertEquals(0.25, byCode.get("MUMI104").credits, EPS);
    }

    @Test
    public void resultIsTheSameWhateverOrderCompletionsArriveIn() {
        List<String> codes = Arrays.asList("PS101", "PS102", "PS260", "PS261", "PS270", "PS280");
        ProgramProgress first = calc("MINOR_PSYCHOLOGY", new LinkedHashSet<>(codes));
        Random random = new Random(470);
        for (int i = 0; i < 25; i++) {
            List<String> shuffled = new ArrayList<>(codes);
            Collections.shuffle(shuffled, random);
            ProgramProgress again = calc("MINOR_PSYCHOLOGY", new LinkedHashSet<>(shuffled));
            assertEquals(first.creditsEarned, again.creditsEarned, EPS);
            for (int gi = 0; gi < first.groups.size(); gi++) {
                assertEquals(first.groups.get(gi).satisfiedBy, again.groups.get(gi).satisfiedBy);
            }
        }
    }

    // ------------------------------------------------------------ global invariants

    /**
     * For every program: tick every explicitly listed course, then check credits counted
     * never exceed credits actually held, never exceed the program total, and no course
     * is allocated twice.
     */
    @Test
    public void globalInvariantHoldsForEveryProgram() {
        int checked = 0;
        for (String pid : groupsByProgram.keySet()) {
            Set<String> pool = new LinkedHashSet<>();
            for (RequirementGroup rg : groupsByProgram.get(pid)) {
                List<String> l = groupCourses.get(rg.groupId);
                if (l != null) pool.addAll(l);
            }
            double held = 0;
            for (String code : pool) if (byCode.containsKey(code)) held += byCode.get(code).credits;

            ProgramProgress pp = calc(pid, pool);
            assertTrue(pid + " counted more than held", pp.creditsEarned <= held + EPS);
            assertTrue(pid + " counted more than its total", pp.creditsEarned <= pp.creditsRequired + EPS);
            assertTrue(pid + " allocated a course twice", noDuplicates(pp));
            checked++;
        }
        assertEquals(45 + 80, checked);
    }

    /** Every group can be filled from the catalogue (needs the MUMI/DMJN course additions). */
    @Test
    public void everyRequirementGroupIsReachable() {
        List<String> unreachable = new ArrayList<>();
        Set<String> phantom = new TreeSet<>();
        for (String pid : new TreeSet<>(groupsByProgram.keySet())) {
            for (RequirementGroup rg : groupsByProgram.get(pid)) {
                double available = 0;
                for (String c : ProgressCalculator.eligibleCourses(rg, groupCourses, byCode)) {
                    available += byCode.get(c).credits;
                }
                if (available < rg.creditsNeeded - EPS) {
                    unreachable.add(pid + " / " + rg.label + " needs " + rg.creditsNeeded
                            + ", catalogue offers " + available);
                }
                List<String> listed = groupCourses.get(rg.groupId);
                if (listed != null) {
                    for (String c : listed) if (!byCode.containsKey(c)) phantom.add(c);
                }
            }
        }
        assertTrue("unreachable groups: " + unreachable, unreachable.isEmpty());
        // Of the spec's 12 "phantom" codes, 8 are real 2026/27 courses now in the catalogue;
        // only these 4 have no calendar page at all.
        assertEquals(new TreeSet<>(Arrays.asList("CP114", "MB300", "HI384", "HI101")), phantom);
    }
}
