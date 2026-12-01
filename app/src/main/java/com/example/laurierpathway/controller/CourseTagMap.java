package com.example.laurierpathway.controller;

import java.util.HashMap;
import java.util.Map;

/**
 * Gives every course its interest tags based on the letters in its course code.
 * For example every CP course is TECH and DATA, and every KP course is HEALTH and SCIENCE.
 *
 * Doing it by subject means we do not have to tag 2,000+ courses one by one.
 * The first tag listed is the subject's main area.
 * A subject that is not in the list gets no tags, so it is never recommended.
 */
public final class CourseTagMap {

    /** Subject letters to tags, for example "CP" to "TECH,DATA". */
    private static final Map<String, String> SUBJECT_TAGS = buildMap();

    private CourseTagMap() {
        // Only static methods, so no objects are needed.
    }

    private static Map<String, String> buildMap() {
        Map<String, String> m = new HashMap<>();

        // Technology and computing
        m.put("CP", "TECH,DATA");
        m.put("DATA", "DATA,TECH");
        m.put("MA", "DATA,TECH");
        m.put("ST", "DATA,SCIENCE");
        m.put("PC", "SCIENCE,TECH");
        // Design
        m.put("UX", "DESIGN,TECH");
        m.put("DH", "DESIGN,TECH");
        // Business
        m.put("BU", "BUSINESS,DATA");
        m.put("EC", "BUSINESS,DATA");
        m.put("OL", "BUSINESS,ARTS");
        m.put("SE", "BUSINESS,ARTS");
        m.put("MUBU", "BUSINESS,ARTS");
        // Natural science and environment
        m.put("BI", "SCIENCE,HEALTH");
        m.put("CH", "SCIENCE,HEALTH");
        m.put("ENVX", "SCIENCE");
        m.put("WASC", "SCIENCE");
        m.put("GG", "SCIENCE,DATA");
        m.put("GESC", "SCIENCE,DATA");
        m.put("PS", "SCIENCE,HEALTH");
        // Health
        m.put("HN", "HEALTH,SCIENCE");
        m.put("KP", "HEALTH,SCIENCE");
        m.put("HE", "HEALTH,SCIENCE");
        m.put("HS", "HEALTH,SCIENCE");
        // Humanities, social science, arts
        m.put("EN", "ARTS");
        m.put("HI", "ARTS");
        m.put("PP", "ARTS");
        m.put("RE", "ARTS");
        m.put("GC", "ARTS");
        m.put("MZ", "ARTS");
        m.put("SKRT", "ARTS");
        m.put("FR", "ARTS");
        m.put("SP", "ARTS");
        m.put("LL", "ARTS");
        m.put("ML", "ARTS");
        m.put("NO", "ARTS");
        m.put("GS", "ARTS");
        m.put("WS", "ARTS");
        m.put("ID", "ARTS");
        m.put("PO", "ARTS");
        m.put("LY", "ARTS");
        m.put("CC", "ARTS");
        m.put("HR", "ARTS");
        m.put("SOJE", "ARTS");
        m.put("IP", "ARTS");
        m.put("INED", "ARTS");
        m.put("CMEG", "ARTS,BUSINESS");
        m.put("AR", "ARTS,SCIENCE");
        m.put("AN", "ARTS,SCIENCE");
        m.put("SY", "ARTS,SCIENCE");
        m.put("FS", "ARTS,DESIGN");
        m.put("KS", "ARTS,DESIGN");
        m.put("CS", "ARTS,DESIGN");
        m.put("MX", "ARTS,DESIGN");
        m.put("DMJN", "ARTS,DESIGN");   // Digital Media and Journalism
        m.put("YC", "ARTS,HEALTH");
        m.put("PD", "ARTS,HEALTH");
        m.put("SAFE", "ARTS,TECH");
        m.put("UU", "ARTS,HEALTH");
        // Music
        m.put("MU", "ARTS");
        m.put("MUMI", "ARTS");   // Music minor courses
        m.put("GL", "SCIENCE");   // Geology (GL102, Water Science)
        m.put("EM", "ARTS");   // Education and media (EM101)
        m.put("SK", "HEALTH,ARTS");   // Social Work (SK212)
        m.put("WORK", "BUSINESS,ARTS");   // Work and labour studies (WORK320)
        m.put("MUAC", "ARTS");
        m.put("MUCE", "ARTS");
        m.put("MUCP", "ARTS");
        m.put("MUEN", "ARTS");
        m.put("MUPS", "ARTS");
        m.put("MUST", "ARTS");
        m.put("MUMT", "ARTS,HEALTH");

        return m;
    }

    /** The letters at the start of a course code: "CP104" gives "CP", "SOJE100" gives "SOJE". */
    public static String subjectOf(String courseCode) {
        if (courseCode == null) {
            return "";
        }
        String letters = "";
        for (int i = 0; i < courseCode.length(); i++) {
            char c = courseCode.charAt(i);
            if (!Character.isLetter(c)) {
                break;
            }
            letters = letters + Character.toUpperCase(c);
        }
        return letters;
    }

    /** The tags for a course code, for example "TECH,DATA". Empty if the subject is unknown. */
    public static String tagsForCourse(String courseCode) {
        String subject = subjectOf(courseCode);
        return tagsForSubject(subject);
    }

    /** The tags for a subject such as "CP". Empty if the subject is unknown. */
    public static String tagsForSubject(String subject) {
        if (subject == null) {
            return "";
        }
        String tags = SUBJECT_TAGS.get(subject.toUpperCase());
        if (tags == null) {
            return "";
        }
        return tags;
    }

    /** True if this subject is in the list. */
    public static boolean isKnownSubject(String subject) {
        if (subject == null) {
            return false;
        }
        return SUBJECT_TAGS.containsKey(subject.toUpperCase());
    }

    /** How many subjects are in the list. */
    public static int size() {
        return SUBJECT_TAGS.size();
    }
}
