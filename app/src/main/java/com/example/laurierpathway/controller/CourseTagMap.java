package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.ProgramTag;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Maps a course's subject-code prefix to interest tags, e.g. every CP course is TECH;DATA
 * and every KP course is HEALTH;SCIENCE.
 *
 * <p>Why this exists as a lookup rather than a column on {@code Course}: one rule tags the
 * entire Laurier catalogue with no per-course hand-labelling and, more practically, it means
 * the quiz can score courses without adding fields to the Course entity or bumping the Room
 * schema version. Nothing in the data layer has to change.
 *
 * <p>The first tag listed is the subject's main area; {@link QuizScorer} uses it only to
 * break ties. Prefixes not listed here return an empty string, which scores 0 - so an
 * unrecognised course is simply never recommended, rather than crashing anything.
 *
 * <p>Pure Java: unit-testable on the JVM.
 */
public final class CourseTagMap {

    private static final Map<String, String> SUBJECT_TAGS = buildMap();

    private CourseTagMap() {}

    private static Map<String, String> buildMap() {
        Map<String, String> m = new HashMap<>();
        final String TECH = ProgramTag.TECH, DESIGN = ProgramTag.DESIGN, DATA = ProgramTag.DATA;
        final String BUS  = ProgramTag.BUSINESS, SCI = ProgramTag.SCIENCE;
        final String ARTS = ProgramTag.ARTS, HEALTH = ProgramTag.HEALTH;

        // Technology and computing
        m.put("CP",   TECH + "," + DATA);
        m.put("DATA", DATA + "," + TECH);
        m.put("MA",   DATA + "," + TECH);
        m.put("ST",   DATA + "," + SCI);
        m.put("PC",   SCI + "," + TECH);
        // Design
        m.put("UX",   DESIGN + "," + TECH);
        m.put("DH",   DESIGN + "," + TECH);
        // Business
        m.put("BU",   BUS + "," + DATA);
        m.put("EC",   BUS + "," + DATA);
        m.put("OL",   BUS + "," + ARTS);
        m.put("SE",   BUS + "," + ARTS);
        m.put("MUBU", BUS + "," + ARTS);
        // Natural science and environment
        m.put("BI",   SCI + "," + HEALTH);
        m.put("CH",   SCI + "," + HEALTH);
        m.put("ENVX", SCI);
        m.put("WASC", SCI);
        m.put("GG",   SCI + "," + DATA);
        m.put("GESC", SCI + "," + DATA);
        m.put("PS",   SCI + "," + HEALTH);
        // Health
        m.put("HN",   HEALTH + "," + SCI);
        m.put("KP",   HEALTH + "," + SCI);
        m.put("HE",   HEALTH + "," + SCI);
        m.put("HS",   HEALTH + "," + SCI);
        // Humanities, social science, arts
        m.put("EN",   ARTS);
        m.put("HI",   ARTS);
        m.put("PP",   ARTS);
        m.put("RE",   ARTS);
        m.put("GC",   ARTS);
        m.put("MZ",   ARTS);
        m.put("SKRT", ARTS);
        m.put("FR",   ARTS);
        m.put("SP",   ARTS);
        m.put("LL",   ARTS);
        m.put("ML",   ARTS);
        m.put("NO",   ARTS);
        m.put("GS",   ARTS);
        m.put("WS",   ARTS);
        m.put("ID",   ARTS);
        m.put("PO",   ARTS);
        m.put("LY",   ARTS);
        m.put("CC",   ARTS);
        m.put("HR",   ARTS);
        m.put("SOJE", ARTS);
        m.put("IP",   ARTS);
        m.put("INED", ARTS);
        m.put("CMEG", ARTS + "," + BUS);
        m.put("AR",   ARTS + "," + SCI);
        m.put("AN",   ARTS + "," + SCI);
        m.put("SY",   ARTS + "," + SCI);
        m.put("FS",   ARTS + "," + DESIGN);
        m.put("KS",   ARTS + "," + DESIGN);
        m.put("CS",   ARTS + "," + DESIGN);
        m.put("MX",   ARTS + "," + DESIGN);
        m.put("DMJN", ARTS + "," + DESIGN);   // Digital Media and Journalism, as MX
        m.put("YC",   ARTS + "," + HEALTH);
        m.put("PD",   ARTS + "," + HEALTH);
        m.put("SAFE", ARTS + "," + TECH);
        m.put("UU",   ARTS + "," + HEALTH);
        // Music
        m.put("MU",   ARTS);
        m.put("MUMI", ARTS);                  // Music minor courses
        m.put("GL",   SCI);                   // Geology (GL102, Water Science)
        m.put("EM",   ARTS);                  // Education and media (EM101)
        m.put("SK",   HEALTH + "," + ARTS);   // Social Work (SK212)
        m.put("WORK", BUS + "," + ARTS);      // Work and labour studies (WORK320)
        m.put("MUAC", ARTS);
        m.put("MUCE", ARTS);
        m.put("MUCP", ARTS);
        m.put("MUEN", ARTS);
        m.put("MUPS", ARTS);
        m.put("MUST", ARTS);
        m.put("MUMT", ARTS + "," + HEALTH);

        return Collections.unmodifiableMap(m);
    }

    /**
     * The leading letters of a course code: "CP104" -> "CP", "SOJE100" -> "SOJE".
     * Returns "" for null, empty, or codes that do not start with a letter.
     */
    public static String subjectOf(String courseCode) {
        if (courseCode == null) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < courseCode.length(); i++) {
            char c = courseCode.charAt(i);
            if (Character.isLetter(c)) sb.append(Character.toUpperCase(c));
            else break;
        }
        return sb.toString();
    }

    /** Tags for a course code, as a comma-separated string. "" if the subject is unknown. */
    public static String tagsForCourse(String courseCode) {
        String tags = SUBJECT_TAGS.get(subjectOf(courseCode));
        return tags == null ? "" : tags;
    }

    /** Tags for a bare subject prefix. "" if unknown. */
    public static String tagsForSubject(String subject) {
        if (subject == null) return "";
        String tags = SUBJECT_TAGS.get(subject.toUpperCase());
        return tags == null ? "" : tags;
    }

    /** True if this subject prefix is recognised. */
    public static boolean isKnownSubject(String subject) {
        return subject != null && SUBJECT_TAGS.containsKey(subject.toUpperCase());
    }

    /** How many subject prefixes are mapped. */
    public static int size() {
        return SUBJECT_TAGS.size();
    }
}
