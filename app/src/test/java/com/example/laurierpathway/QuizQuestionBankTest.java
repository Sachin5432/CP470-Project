package com.example.laurierpathway;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.example.laurierpathway.controller.QuizQuestionBank;

import org.junit.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Structural tests for the quiz item bank (Issue #4). */
public class QuizQuestionBankTest {

    @Test
    public void bankHasFiftySixItems() {
        assertEquals(56, QuizQuestionBank.TOTAL_ITEMS);
        assertEquals(56, QuizQuestionBank.allItems().size());
    }

    @Test
    public void itemIdsAreZeroToFiftyFiveWithNoGapsOrDuplicates() {
        Set<Integer> ids = new HashSet<>();
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            assertTrue("duplicate id " + item.id, ids.add(item.id));
        }
        assertEquals(56, ids.size());
        for (int i = 0; i < 56; i++) {
            assertTrue("missing id " + i, ids.contains(i));
        }
    }

    @Test
    public void everyTagHasExactlyEightItems() {
        for (String tag : QuizQuestionBank.TAG_ORDER) {
            assertEquals("wrong count for " + tag, 8, QuizQuestionBank.itemsForTag(tag).size());
        }
    }

    @Test
    public void everyItemCarriesAKnownTag() {
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            assertTrue("unknown tag " + item.tag, QuizQuestionBank.tagIndex(item.tag) >= 0);
        }
    }

    @Test
    public void noTwoItemsShareTheSameText() {
        Set<String> seen = new HashSet<>();
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            assertTrue("duplicate text: " + item.text, seen.add(item.text));
        }
    }

    @Test
    public void itemTextIsNeverBlank() {
        for (QuizQuestionBank.Item item : QuizQuestionBank.allItems()) {
            assertNotNull(item.text);
            assertFalse(item.text.trim().isEmpty());
        }
    }

    @Test
    public void itemByIdRoundTripsAndRejectsOutOfRange() {
        for (int i = 0; i < 56; i++) {
            assertEquals(i, QuizQuestionBank.itemById(i).id);
        }
        assertNull(QuizQuestionBank.itemById(-1));
        assertNull(QuizQuestionBank.itemById(56));
    }

    @Test
    public void thereAreEightPagesOfSevenItems() {
        List<List<QuizQuestionBank.Item>> pages = QuizQuestionBank.pages();
        assertEquals(8, pages.size());
        for (List<QuizQuestionBank.Item> page : pages) {
            assertEquals(7, page.size());
        }
    }

    @Test
    public void eachPageCoversAllSevenTagsExactlyOnce() {
        for (List<QuizQuestionBank.Item> page : QuizQuestionBank.pages()) {
            Set<String> tags = new HashSet<>();
            for (QuizQuestionBank.Item item : page) {
                assertTrue("tag repeated on a page: " + item.tag, tags.add(item.tag));
            }
            assertEquals(7, tags.size());
        }
    }

    @Test
    public void pagesCoverEveryItemExactlyOnce() {
        Set<Integer> flattened = new HashSet<>();
        for (List<QuizQuestionBank.Item> page : QuizQuestionBank.pages()) {
            for (QuizQuestionBank.Item item : page) {
                assertTrue("item appears on two pages: " + item.id, flattened.add(item.id));
            }
        }
        assertEquals(56, flattened.size());
    }

    @Test
    public void consecutivePagesDoNotStartOnTheSameTag() {
        List<List<QuizQuestionBank.Item>> pages = QuizQuestionBank.pages();
        for (int p = 0; p + 1 < pages.size(); p++) {
            assertFalse("pages " + p + " and " + (p + 1) + " start on the same tag",
                    pages.get(p).get(0).tag.equals(pages.get(p + 1).get(0).tag));
        }
    }

    @Test
    public void responseScaleHasFiveLabels() {
        assertEquals(0, QuizQuestionBank.MIN_RESPONSE);
        assertEquals(4, QuizQuestionBank.MAX_RESPONSE);
        assertEquals(5, QuizQuestionBank.RESPONSE_LABELS.length);
    }

    @Test
    public void itemsForUnknownOrNullTagAreEmpty() {
        assertTrue(QuizQuestionBank.itemsForTag("NOPE").isEmpty());
        assertTrue(QuizQuestionBank.itemsForTag(null).isEmpty());
        assertEquals(-1, QuizQuestionBank.tagIndex("NOPE"));
        assertEquals(-1, QuizQuestionBank.tagIndex(null));
    }
}
