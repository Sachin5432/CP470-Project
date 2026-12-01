package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;

import com.example.laurierpathway.controller.RequirementText;
import com.example.laurierpathway.data.model.RequirementGroup;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** Tests for the text on Degree Path Planner rows. */
public class RequirementTextTest {

    private static RequirementGroup group(String rule, double credits, String subject, int min, int max) {
        return new RequirementGroup("G1", "P1", 1, rule, credits, subject, min, max, "Label");
    }

    @Test
    public void creditsUseOneDecimalUnlessAQuarterNeedsTwo() {
        assertEquals("3.0", RequirementText.credits(3.0));
        assertEquals("1.5", RequirementText.credits(1.5));
        assertEquals("0.25", RequirementText.credits(0.25));
        assertEquals("1.75", RequirementText.credits(1.75));
        assertEquals("0.0", RequirementText.credits(-2));
    }

    @Test
    public void listRulesNameTheirCourses() {
        assertEquals("Required: CP104", RequirementText.describe(
                group(RequirementGroup.RULE_REQUIRED, 0.5, "", 0, 0), Collections.singletonList("CP104")));
        assertEquals("One of MA101 or MA103", RequirementText.describe(
                group(RequirementGroup.RULE_ONE_OF, 0.5, "", 0, 0), Arrays.asList("MA101", "MA103")));
        assertEquals("a one-of whose alternative is not in the catalogue",
                "Required: CP164", RequirementText.describe(
                group(RequirementGroup.RULE_ONE_OF, 0.5, "", 0, 0), Collections.singletonList("CP164")));
        assertEquals("1.5 credits from a list of 6 courses", RequirementText.describe(
                group(RequirementGroup.RULE_CREDITS_FROM_LIST, 1.5, "", 0, 0),
                Arrays.asList("A1", "A2", "A3", "A4", "A5", "A6")));
    }

    @Test
    public void subjectRulesDescribeTheirLevelWindow() {
        assertEquals("1.5 credits in CP at 200-level or above", RequirementText.describe(
                group(RequirementGroup.RULE_CREDITS_FROM_SUBJECT, 1.5, "CP", 200, 0), null));
        assertEquals("2.0 credits in MA or ST at 200-level or above", RequirementText.describe(
                group(RequirementGroup.RULE_CREDITS_FROM_SUBJECT, 2.0, "MA|ST", 200, 0), null));
        assertEquals("1.0 credits in EN at 100-level only", RequirementText.describe(
                group(RequirementGroup.RULE_CREDITS_FROM_SUBJECT, 1.0, "EN", 0, 199), null));
        assertEquals("1.0 credits in PP, any level", RequirementText.describe(
                group(RequirementGroup.RULE_CREDITS_FROM_SUBJECT, 1.0, "PP", 0, 0), null));
        assertEquals("0.5 credits in GG, SY or AN, any level", RequirementText.describe(
                group(RequirementGroup.RULE_CREDITS_FROM_SUBJECT, 0.5, "GG|SY|AN", 0, 0), null));
        assertEquals("0.5 credits in NO at 200- to 300-level", RequirementText.describe(
                group(RequirementGroup.RULE_CREDITS_FROM_SUBJECT, 0.5, "NO", 200, 399), null));
    }

    @Test
    public void yearComesFromTheCourseNumber() {
        assertEquals(1, RequirementText.yearOf("CP104"));
        assertEquals(2, RequirementText.yearOf("CP213"));
        assertEquals(3, RequirementText.yearOf("ST362"));
        assertEquals(4, RequirementText.yearOf("CP493"));
        assertEquals("graduate-level numbers fold into year 4", 4, RequirementText.yearOf("HI590"));
        assertEquals("four-digit codes", 1, RequirementText.yearOf("BU1000"));
        assertEquals(0, RequirementText.yearOf("ABC"));
        assertEquals(0, RequirementText.yearOf(null));
    }

    @Test
    public void nullGroupIsBlank() {
        assertEquals("", RequirementText.describe(null, null));
    }
}
