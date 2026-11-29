package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.ProgramTag;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The Program Discovery Quiz item bank (Issue #4).
 *
 * <p>Items are <b>work activity statements</b>, not self-concept statements. That follows the
 * published development procedure for the O*NET Interest Profiler (US Dept. of Labor) and
 * ACT's UNIACT inventory, both of which use activity items because asking "would you like to
 * do this?" is a more reliable judgement than asking someone to summarise their own identity.
 *
 * <p>Item-writing rules applied: activity statements only; no occupational titles or implied
 * titles; nothing so occupation-specific that an inexperienced student cannot picture it;
 * roughly eighth-grade reading level; no near-duplicates within a scale. Items are original
 * to this project and are not copied from any published inventory.
 *
 * <p>Eight items per tag. Published brief activity-based interest scales use eight items per
 * scale and hold reliability in the .79-.93 range, so eight sits inside the supported range
 * while keeping the quiz finishable.
 *
 * <p>Pure Java: no Android imports, so this is unit-testable on the JVM.
 */
public final class QuizQuestionBank {

    /** Canonical tag order. Item ids are derived from it, so never reorder this array. */
    public static final String[] TAG_ORDER = {
            ProgramTag.TECH,
            ProgramTag.DESIGN,
            ProgramTag.DATA,
            ProgramTag.BUSINESS,
            ProgramTag.SCIENCE,
            ProgramTag.ARTS,
            ProgramTag.HEALTH
    };

    public static final int TAG_COUNT      = TAG_ORDER.length;   // 7
    public static final int ITEMS_PER_TAG  = 8;
    public static final int TOTAL_ITEMS    = TAG_COUNT * ITEMS_PER_TAG; // 56
    public static final int PAGE_COUNT     = ITEMS_PER_TAG;      // 8 pages of 7 items
    public static final int ITEMS_PER_PAGE = TAG_COUNT;          // 7

    /** Lowest and highest response codes. 0 = strongly dislike, 4 = strongly like. */
    public static final int MIN_RESPONSE = 0;
    public static final int MAX_RESPONSE = 4;

    /** Sentinel stored in the response array for an item the student has not answered. */
    public static final int UNANSWERED = -1;

    /** Response labels, indexed by response code 0..4. */
    public static final String[] RESPONSE_LABELS = {
            "Strongly dislike", "Dislike", "Unsure", "Like", "Strongly like"
    };

    private QuizQuestionBank() {}

    /** One quiz item. Immutable. */
    public static final class Item {
        public final int id;        // 0..55, stable
        public final String tag;    // one of TAG_ORDER
        public final String text;   // the activity statement

        Item(int id, String tag, String text) {
            this.id = id;
            this.tag = tag;
            this.text = text;
        }

        @Override
        public String toString() {
            return "Item{" + id + ", " + tag + ", \"" + text + "\"}";
        }
    }

    // Eight activity statements per tag, in TAG_ORDER order.
    private static final String[][] ITEM_TEXT = {
            { // TECH
                "Write a program that solves a problem you keep running into",
                "Track down why a piece of software keeps crashing",
                "Set up a network so several devices can share files safely",
                "Take a device apart to work out how its parts fit together",
                "Automate a boring task so a computer handles it from then on",
                "Teach a computer to recognise patterns in photos or speech",
                "Rewrite working code so it runs faster and reads more clearly",
                "Build a small website from scratch and put it online"
            },
            { // DESIGN
                "Redraw a confusing form so people stop making mistakes on it",
                "Choose the colours, lettering and spacing for a poster",
                "Watch someone use an app and note every place they hesitate",
                "Sketch several versions of a screen before picking one",
                "Turn a dense page of instructions into a clear diagram",
                "Build a rough paper model of a product to test an idea",
                "Design a sign that strangers can follow without asking for help",
                "Decide how a menu should be arranged so things are easy to find"
            },
            { // DATA
                "Clean up a messy spreadsheet so the numbers can be trusted",
                "Chart a set of measurements to see whether they are rising or falling",
                "Work out whether a gap between two groups is real or just luck",
                "Build something that predicts next month's numbers",
                "Combine several separate sources of information into one table",
                "Check whether a claim in a news story is supported by its figures",
                "Write a survey so the answers can actually be counted",
                "Find the one number in a report that changes its conclusion"
            },
            { // BUSINESS
                "Work out what a product must sell for to cover what it costs",
                "Pitch an idea to people who could pay for it",
                "Plan how a small team will split a project and hit a deadline",
                "Compare two companies' finances to judge which is healthier",
                "Work out why customers stopped buying something, and fix it",
                "Negotiate an agreement both sides are willing to sign",
                "Start something small of your own and run it",
                "Decide how to split a limited budget between competing needs"
            },
            { // SCIENCE
                "Design a test that would settle a disagreement about how something works",
                "Take careful measurements over several weeks and look for a trend",
                "Examine samples under a microscope and note how they differ",
                "Collect samples outdoors and test them for contamination",
                "Read a research paper and judge whether its conclusion holds up",
                "Work out the chemical steps behind a reaction you watched happen",
                "Track a group of animals or plants across a whole season",
                "Calculate how forces push on a structure or a moving object"
            },
            { // ARTS
                "Read a long book closely and argue for your reading of it",
                "Edit someone's writing so their argument lands harder",
                "Dig through old letters and records to reconstruct what happened",
                "Argue an ethical question where both sides have a real case",
                "Learn another language well enough to make jokes in it",
                "Work out how a film's camera work shapes what you feel",
                "Write something that changes how a reader sees an issue",
                "Compare how two cultures handle the same custom"
            },
            { // HEALTH
                "Explain a treatment plan to someone who is anxious about it",
                "Measure how a body responds to exercise and interpret the results",
                "Trace how an illness spread through a community",
                "Plan a programme that helps people build a habit that lasts",
                "Learn the names and jobs of the body's muscles and bones",
                "Sit with someone having a hard time and listen without trying to fix it",
                "Work out why one neighbourhood is less healthy than another",
                "Watch how someone moves and design exercises to correct it"
            }
    };

    private static final List<Item> ALL_ITEMS = buildAllItems();

    private static List<Item> buildAllItems() {
        List<Item> items = new ArrayList<>(TOTAL_ITEMS);
        for (int t = 0; t < TAG_COUNT; t++) {
            for (int i = 0; i < ITEMS_PER_TAG; i++) {
                items.add(new Item(t * ITEMS_PER_TAG + i, TAG_ORDER[t], ITEM_TEXT[t][i]));
            }
        }
        return Collections.unmodifiableList(items);
    }

    /** All 56 items in id order. */
    public static List<Item> allItems() {
        return ALL_ITEMS;
    }

    /** The item with this id, or null if the id is out of range. */
    public static Item itemById(int id) {
        if (id < 0 || id >= TOTAL_ITEMS) return null;
        return ALL_ITEMS.get(id);
    }

    /** The eight items belonging to one tag. Empty list for an unknown tag. */
    public static List<Item> itemsForTag(String tag) {
        List<Item> out = new ArrayList<>(ITEMS_PER_TAG);
        if (tag == null) return out;
        for (Item item : ALL_ITEMS) {
            if (item.tag.equals(tag)) out.add(item);
        }
        return out;
    }

    /** The index of a tag in TAG_ORDER, or -1. */
    public static int tagIndex(String tag) {
        if (tag == null) return -1;
        return Arrays.asList(TAG_ORDER).indexOf(tag);
    }

    /**
     * Items grouped into 8 pages of 7, each page holding exactly one item per tag.
     *
     * <p>Page p takes item index p from every tag, and the tag order within the page is
     * rotated by p. That keeps the student from ever seeing a run of same-category items,
     * which is the mixing requirement published interest inventories follow, and it means
     * 8 short pages instead of 56 separate screens.
     */
    public static List<List<Item>> pages() {
        List<List<Item>> pages = new ArrayList<>(PAGE_COUNT);
        for (int p = 0; p < PAGE_COUNT; p++) {
            List<Item> page = new ArrayList<>(ITEMS_PER_PAGE);
            for (int k = 0; k < TAG_COUNT; k++) {
                int t = (p + k) % TAG_COUNT;
                page.add(ALL_ITEMS.get(t * ITEMS_PER_TAG + p));
            }
            pages.add(Collections.unmodifiableList(page));
        }
        return Collections.unmodifiableList(pages);
    }
}
