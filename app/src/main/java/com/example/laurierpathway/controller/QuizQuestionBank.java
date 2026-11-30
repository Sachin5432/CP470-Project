package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.ProgramTag;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The Program Discovery Quiz item bank (Issue #4): 25 items in two parts.
 *
 * <ol>
 *   <li><b>Subject strengths (11 items).</b> "How strong were you in Chemistry?" on a
 *       five-point scale from <i>Struggled</i> to <i>One of my best</i>, plus a
 *       <i>Didn't take it</i> option. Past performance in a subject is the strongest single
 *       signal of whether a student will cope with a minor built on it, so the quiz asks
 *       directly. A subject the student never took is left out of the scoring entirely
 *       rather than counted as weak.</li>
 *   <li><b>Activity interests (14 items).</b> Two work-activity statements per interest tag,
 *       on a five-point <i>Strongly dislike</i> to <i>Strongly like</i> scale. Activity
 *       statements follow the O*NET Interest Profiler / UNIACT item rules: no job titles,
 *       nothing a first-year can't picture, plain reading level.</li>
 * </ol>
 *
 * <p>Every item feeds exactly one of the seven interest tags. Tags do not all have the same
 * number of items (ARTS has three school subjects behind it, TECH has one), so
 * {@link QuizScorer} scores each tag as a percentage of the points it could have earned.
 *
 * <p>Pure Java: no Android imports, so this is unit-testable on the JVM.
 */
public final class QuizQuestionBank {

    /** Canonical tag order. Used for tie-breaks and display, so never reorder this array. */
    public static final String[] TAG_ORDER = {
            ProgramTag.TECH,
            ProgramTag.DESIGN,
            ProgramTag.DATA,
            ProgramTag.BUSINESS,
            ProgramTag.SCIENCE,
            ProgramTag.ARTS,
            ProgramTag.HEALTH
    };

    public static final int TAG_COUNT = TAG_ORDER.length;        // 7

    /** The two kinds of item. They use different response scales. */
    public enum Kind { SUBJECT, ACTIVITY }

    public static final int SUBJECT_ITEM_COUNT     = 11;
    public static final int ACTIVITIES_PER_TAG     = 2;
    public static final int ACTIVITY_ITEM_COUNT    = TAG_COUNT * ACTIVITIES_PER_TAG;     // 14
    public static final int TOTAL_ITEMS            = SUBJECT_ITEM_COUNT + ACTIVITY_ITEM_COUNT; // 25
    public static final int PAGE_COUNT             = 4;   // 2 subject pages + 2 activity pages

    /** Lowest and highest scored response codes on both scales. */
    public static final int MIN_RESPONSE = 0;
    public static final int MAX_RESPONSE = 4;

    /** Sentinel for an item the student has not answered yet. */
    public static final int UNANSWERED = -1;

    /** "Didn't take it". Valid for SUBJECT items only; excluded from scoring. */
    public static final int NOT_TAKEN = -2;

    /** Activity scale labels, indexed by response code 0..4. */
    public static final String[] RESPONSE_LABELS = {
            "Strongly dislike", "Dislike", "Unsure", "Like", "Strongly like"
    };

    /** Subject-strength scale labels, indexed by response code 0..4. */
    public static final String[] STRENGTH_LABELS = {
            "Struggled", "Below average", "Average", "Strong", "One of my best"
    };

    private QuizQuestionBank() {}

    /** One quiz item. Immutable. */
    public static final class Item {
        public final int id;        // 0..24, stable
        public final Kind kind;
        public final String tag;    // one of TAG_ORDER
        public final String text;   // subject name, or the activity statement

        Item(int id, Kind kind, String tag, String text) {
            this.id = id;
            this.kind = kind;
            this.tag = tag;
            this.text = text;
        }

        public boolean isSubject() {
            return kind == Kind.SUBJECT;
        }

        /** The five labels for this item's scale, indexed 0..4. */
        public String[] labels() {
            return isSubject() ? STRENGTH_LABELS : RESPONSE_LABELS;
        }

        /** Whether {@code response} is a legal final answer for this item. */
        public boolean accepts(int response) {
            if (response >= MIN_RESPONSE && response <= MAX_RESPONSE) return true;
            return isSubject() && response == NOT_TAKEN;
        }

        @Override
        public String toString() {
            return "Item{" + id + ", " + kind + ", " + tag + ", \"" + text + "\"}";
        }
    }

    /**
     * Subject items, ids 0..10, in the order they are shown. Sciences and humanities
     * alternate so no page is a run of one kind of subject.
     */
    private static final String[][] SUBJECTS = {
            {"Mathematics",                      ProgramTag.DATA},
            {"English",                          ProgramTag.ARTS},
            {"Chemistry",                        ProgramTag.SCIENCE},
            {"History",                          ProgramTag.ARTS},
            {"Computer Science",                 ProgramTag.TECH},
            {"Visual Arts or Design",            ProgramTag.DESIGN},
            {"Physics",                          ProgramTag.SCIENCE},
            {"Philosophy",                       ProgramTag.ARTS},
            {"Biology",                          ProgramTag.HEALTH},
            {"Business or Economics",            ProgramTag.BUSINESS},
            {"Health and Physical Education",    ProgramTag.HEALTH},
    };

    /** Two activity statements per tag, in TAG_ORDER order. Ids 11..24. */
    private static final String[][] ACTIVITIES = {
            { // TECH
                "Write a program that solves a problem you keep running into",
                "Build a small website from scratch and put it online"
            },
            { // DESIGN
                "Redraw a confusing form so people stop making mistakes on it",
                "Sketch several versions of a screen before picking one"
            },
            { // DATA
                "Clean up a messy spreadsheet so the numbers can be trusted",
                "Work out whether a gap between two groups is real or just luck"
            },
            { // BUSINESS
                "Pitch an idea to people who could pay for it",
                "Start something small of your own and run it"
            },
            { // SCIENCE
                "Design a test that would settle a disagreement about how something works",
                "Examine samples under a microscope and note how they differ"
            },
            { // ARTS
                "Read a long book closely and argue for your reading of it",
                "Argue an ethical question where both sides have a real case"
            },
            { // HEALTH
                "Explain a treatment plan to someone who is anxious about it",
                "Measure how a body responds to exercise and interpret the results"
            }
    };

    private static final List<Item> ALL_ITEMS = buildAllItems();

    private static List<Item> buildAllItems() {
        List<Item> items = new ArrayList<>(TOTAL_ITEMS);
        for (int s = 0; s < SUBJECTS.length; s++) {
            items.add(new Item(s, Kind.SUBJECT, SUBJECTS[s][1], SUBJECTS[s][0]));
        }
        for (int t = 0; t < TAG_COUNT; t++) {
            for (int i = 0; i < ACTIVITIES_PER_TAG; i++) {
                int id = SUBJECT_ITEM_COUNT + t * ACTIVITIES_PER_TAG + i;
                items.add(new Item(id, Kind.ACTIVITY, TAG_ORDER[t], ACTIVITIES[t][i]));
            }
        }
        return Collections.unmodifiableList(items);
    }

    /** All 25 items in id order. */
    public static List<Item> allItems() {
        return ALL_ITEMS;
    }

    /** The item with this id, or null if the id is out of range. */
    public static Item itemById(int id) {
        if (id < 0 || id >= TOTAL_ITEMS) return null;
        return ALL_ITEMS.get(id);
    }

    /** Every item (both kinds) that feeds one tag. Empty list for an unknown tag. */
    public static List<Item> itemsForTag(String tag) {
        List<Item> out = new ArrayList<>();
        if (tag == null) return out;
        for (Item item : ALL_ITEMS) {
            if (item.tag.equals(tag)) out.add(item);
        }
        return out;
    }

    /** Every item of one kind, in id order. */
    public static List<Item> itemsOfKind(Kind kind) {
        List<Item> out = new ArrayList<>();
        for (Item item : ALL_ITEMS) {
            if (item.kind == kind) out.add(item);
        }
        return out;
    }

    /** The index of a tag in TAG_ORDER, or -1. */
    public static int tagIndex(String tag) {
        if (tag == null) return -1;
        return Arrays.asList(TAG_ORDER).indexOf(tag);
    }

    /**
     * The quiz as 4 pages, each holding a single kind of item so one question stem and one
     * scale fit the whole page:
     *
     * <ul>
     *   <li>pages 1-2: subject strengths (6, then 5)</li>
     *   <li>pages 3-4: activities, one per tag on each page (7 and 7); page 4 rotates the
     *       tag order by one so consecutive pages don't start on the same tag</li>
     * </ul>
     */
    public static List<List<Item>> pages() {
        List<List<Item>> pages = new ArrayList<>(PAGE_COUNT);

        List<Item> subjects = itemsOfKind(Kind.SUBJECT);
        pages.add(Collections.unmodifiableList(new ArrayList<>(subjects.subList(0, 6))));
        pages.add(Collections.unmodifiableList(new ArrayList<>(subjects.subList(6, SUBJECT_ITEM_COUNT))));

        for (int p = 0; p < ACTIVITIES_PER_TAG; p++) {
            List<Item> page = new ArrayList<>(TAG_COUNT);
            for (int k = 0; k < TAG_COUNT; k++) {
                int t = (p + k) % TAG_COUNT;
                page.add(ALL_ITEMS.get(SUBJECT_ITEM_COUNT + t * ACTIVITIES_PER_TAG + p));
            }
            pages.add(Collections.unmodifiableList(page));
        }
        return Collections.unmodifiableList(pages);
    }
}
