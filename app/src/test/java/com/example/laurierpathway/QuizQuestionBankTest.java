package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.controller.QuizQuestionBank;
import com.example.laurierpathway.controller.QuizQuestionBank.Item;
import com.example.laurierpathway.controller.QuizQuestionBank.Kind;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Checks that the 35 quiz questions are set up right (Issue #4). */
public class QuizQuestionBankTest {

    @Test
    public void bankHasThirtyFiveItems() {
        assertEquals(35, QuizQuestionBank.TOTAL_ITEMS);
        assertEquals(35, QuizQuestionBank.allItems().size());
    }

    @Test
    public void fourteenSubjectItemsAndTwentyOneActivityItems() {
        assertEquals(14, QuizQuestionBank.itemsOfKind(Kind.SUBJECT).size());
        assertEquals(21, QuizQuestionBank.itemsOfKind(Kind.ACTIVITY).size());
    }

    @Test
    public void itemIdsAreZeroToThirtyFourWithNoGapsOrDuplicates() {
        Set<Integer> ids = new HashSet<>();
        for (Item item : QuizQuestionBank.allItems()) {
            assertTrue("duplicate id " + item.id, ids.add(item.id));
        }
        for (int i = 0; i < 35; i++) {
            assertTrue("missing id " + i, ids.contains(i));
            assertEquals(i, QuizQuestionBank.itemById(i).id);
        }
        assertNull(QuizQuestionBank.itemById(-1));
        assertNull(QuizQuestionBank.itemById(35));
    }

    @Test
    public void quizAsksAboutTheCoreSchoolSubjects() {
        Set<String> subjects = new HashSet<>();
        for (Item item : QuizQuestionBank.itemsOfKind(Kind.SUBJECT)) subjects.add(item.text);
        for (String expected : Arrays.asList("Mathematics", "Computer Science", "Physics",
                "Chemistry", "Biology", "English", "Philosophy", "History")) {
            assertTrue("missing subject " + expected, subjects.contains(expected));
        }
    }

    @Test
    public void subjectsMapToTheExpectedTags() {
        assertEquals("DATA",    tagOfSubject("Mathematics"));
        assertEquals("TECH",    tagOfSubject("Computer Science"));
        assertEquals("SCIENCE", tagOfSubject("Physics"));
        assertEquals("SCIENCE", tagOfSubject("Chemistry"));
        assertEquals("ARTS",    tagOfSubject("English"));
        assertEquals("ARTS",    tagOfSubject("Philosophy"));
        assertEquals("DATA",    tagOfSubject("Data Management or Statistics"));
        assertEquals("TECH",    tagOfSubject("Engineering or Technology"));
        assertEquals("BUSINESS", tagOfSubject("Accounting"));
    }

    @Test
    public void originalSubjectIdsStayStable() {
        // Ids 0 to 10 are the original subjects. The new ones were added after them.
        assertEquals("Mathematics", QuizQuestionBank.itemById(0).text);
        assertEquals("Health and Physical Education", QuizQuestionBank.itemById(10).text);
        assertEquals("Data Management or Statistics", QuizQuestionBank.itemById(11).text);
        assertFalse(QuizQuestionBank.itemById(14).isSubject());
    }

    private static String tagOfSubject(String name) {
        for (Item item : QuizQuestionBank.itemsOfKind(Kind.SUBJECT)) {
            if (item.text.equals(name)) return item.tag;
        }
        throw new AssertionError("no subject " + name);
    }

    @Test
    public void everyTagHasThreeActivitiesAndAtLeastOneSubject() {
        int total = 0;
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            int activities = 0, subjects = 0;
            for (Item item : QuizQuestionBank.itemsForTag(tag)) {
                if (item.isSubject()) subjects++; else activities++;
            }
            assertEquals("activities for " + tag, 3, activities);
            assertTrue("no subject feeds " + tag, subjects >= 1);
            total += activities + subjects;
        }
        assertEquals(35, total);
    }

    @Test
    public void everyItemCarriesAKnownTagAndNonBlankUniqueText() {
        Set<String> seen = new HashSet<>();
        for (Item item : QuizQuestionBank.allItems()) {
            assertTrue("unknown tag " + item.tag, QuizQuestionBank.tagIndex(item.tag) >= 0);
            assertNotNull(item.text);
            assertFalse(item.text.trim().isEmpty());
            assertTrue("duplicate text: " + item.text, seen.add(item.text));
        }
    }

    @Test
    public void notTakenIsAcceptedOnlyOnSubjectItems() {
        for (Item item : QuizQuestionBank.allItems()) {
            for (int r = 0; r <= 4; r++) assertTrue(item.accepts(r));
            assertFalse(item.accepts(QuizQuestionBank.UNANSWERED));
            assertFalse(item.accepts(5));
            assertEquals(item.isSubject(), item.accepts(QuizQuestionBank.NOT_TAKEN));
        }
    }

    @Test
    public void eachKindHasItsOwnFiveLabelScale() {
        assertEquals(5, QuizQuestionBank.RESPONSE_LABELS.length);
        assertEquals(5, QuizQuestionBank.STRENGTH_LABELS.length);
        Item subject = QuizQuestionBank.itemsOfKind(Kind.SUBJECT).get(0);
        Item activity = QuizQuestionBank.itemsOfKind(Kind.ACTIVITY).get(0);
        assertEquals("Struggled", subject.labels()[0]);
        assertEquals("Strongly like", activity.labels()[4]);
    }

    @Test
    public void fivePagesOfSevenEachOfASingleKind() {
        List<List<Item>> pages = QuizQuestionBank.pages();
        assertEquals(5, QuizQuestionBank.PAGE_COUNT);
        assertEquals(QuizQuestionBank.PAGE_COUNT, pages.size());
        for (List<Item> page : pages) assertEquals(7, page.size());
        for (List<Item> page : pages) {
            Kind kind = page.get(0).kind;
            for (Item item : page) assertEquals(kind, item.kind);
        }
        assertTrue(pages.get(0).get(0).isSubject());
        assertTrue(pages.get(1).get(0).isSubject());
        assertFalse(pages.get(2).get(0).isSubject());
        assertFalse(pages.get(4).get(0).isSubject());
    }

    @Test
    public void pagesCoverEveryItemExactlyOnce() {
        Set<Integer> flattened = new HashSet<>();
        for (List<Item> page : QuizQuestionBank.pages()) {
            for (Item item : page) {
                assertTrue("item on two pages: " + item.id, flattened.add(item.id));
            }
        }
        assertEquals(35, flattened.size());
    }

    @Test
    public void activityPagesCoverAllSevenTagsAndStartOnDifferentTags() {
        List<List<Item>> pages = QuizQuestionBank.pages();
        for (int p = 2; p < 5; p++) {
            Set<String> tags = new HashSet<>();
            for (Item item : pages.get(p)) assertTrue(tags.add(item.tag));
            assertEquals(7, tags.size());
        }
        assertFalse(pages.get(2).get(0).tag.equals(pages.get(3).get(0).tag));
        assertFalse(pages.get(3).get(0).tag.equals(pages.get(4).get(0).tag));
    }

    @Test
    public void itemsForUnknownOrNullTagAreEmpty() {
        assertTrue(QuizQuestionBank.itemsForTag("NOPE").isEmpty());
        assertTrue(QuizQuestionBank.itemsForTag(null).isEmpty());
        assertEquals(-1, QuizQuestionBank.tagIndex("NOPE"));
        assertEquals(-1, QuizQuestionBank.tagIndex(null));
    }
}
