package com.example.laurierpathway.controller;

import com.example.laurierpathway.data.model.ProgramTag;

import java.util.ArrayList;
import java.util.List;

/**
 * All the questions in the Program Discovery Quiz (35 in total).
 *
 * There are two kinds of question:
 *
 * 1. Subject questions (14). "How strong were you in Chemistry?"
 *    Answers go from Struggled (0) to One of my best (4).
 *    The student can also tick "I didn't take this subject", which is not scored.
 *
 * 2. Activity questions (21, three for each interest).
 *    "Write a program that solves a problem you keep running into"
 *    Answers go from Strongly dislike (0) to Strongly like (4).
 *    These follow the style of career interest tests such as the O*NET Interest
 *    Profiler: a short, concrete activity with no job titles.
 *
 * Every question belongs to one of the seven interest tags (TECH, DESIGN, ...).
 */
public final class QuizQuestionBank {

    /** The seven interest tags. This order is used for display and to break ties. */
    public static final String[] TAG_ORDER = {
            ProgramTag.TECH,
            ProgramTag.DESIGN,
            ProgramTag.DATA,
            ProgramTag.BUSINESS,
            ProgramTag.SCIENCE,
            ProgramTag.ARTS,
            ProgramTag.HEALTH
    };

    public static final int TAG_COUNT = 7;

    /** The two kinds of question. Each kind uses its own answer labels. */
    public enum Kind { SUBJECT, ACTIVITY }

    public static final int SUBJECT_ITEM_COUNT = 14;
    public static final int ACTIVITIES_PER_TAG = 3;
    public static final int ACTIVITY_ITEM_COUNT = 21;   // 7 tags x 3 activities
    public static final int TOTAL_ITEMS = 35;           // 14 subjects + 21 activities

    /** The quiz is shown 7 questions per page. */
    public static final int SUBJECTS_PER_PAGE = 7;
    public static final int SUBJECT_PAGE_COUNT = 2;     // 14 subjects / 7 per page
    public static final int PAGE_COUNT = 5;             // 2 subject pages + 3 activity pages

    /** The lowest and highest answer a question can have. */
    public static final int MIN_RESPONSE = 0;
    public static final int MAX_RESPONSE = 4;

    /** Stored for a question the student has not answered yet. */
    public static final int UNANSWERED = -1;

    /** Stored when the student ticks "I didn't take this subject". Not scored. */
    public static final int NOT_TAKEN = -2;

    /** Labels for activity answers 0 to 4. */
    public static final String[] RESPONSE_LABELS = {
            "Strongly dislike", "Dislike", "Unsure", "Like", "Strongly like"
    };

    /** Labels for subject answers 0 to 4. */
    public static final String[] STRENGTH_LABELS = {
            "Struggled", "Below average", "Average", "Strong", "One of my best"
    };

    private QuizQuestionBank() {
        // Only static methods, so no objects are needed.
    }

    /** One quiz question. */
    public static final class Item {
        public final int id;        // 0 to 34, also the index into the answers array
        public final Kind kind;
        public final String tag;    // which interest this question counts toward
        public final String text;   // the subject name or the activity sentence

        Item(int id, Kind kind, String tag, String text) {
            this.id = id;
            this.kind = kind;
            this.tag = tag;
            this.text = text;
        }

        public boolean isSubject() {
            return kind == Kind.SUBJECT;
        }

        /** The five answer labels for this question. */
        public String[] labels() {
            if (isSubject()) {
                return STRENGTH_LABELS;
            }
            return RESPONSE_LABELS;
        }

        /** True if answer is a valid final answer for this question. */
        public boolean accepts(int answer) {
            if (answer >= MIN_RESPONSE && answer <= MAX_RESPONSE) {
                return true;
            }
            // Only subject questions can be skipped with "I didn't take this subject".
            if (isSubject() && answer == NOT_TAKEN) {
                return true;
            }
            return false;
        }

        @Override
        public String toString() {
            return "Item{" + id + ", " + kind + ", " + tag + ", \"" + text + "\"}";
        }
    }

    /**
     * The subject questions, ids 0 to 13, in the order they are shown.
     * Each row is {subject name, tag}.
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
            {"Data Management or Statistics",    ProgramTag.DATA},
            {"Engineering or Technology",        ProgramTag.TECH},
            {"Accounting",                       ProgramTag.BUSINESS},
    };

    /**
     * The activity questions, three per tag, in TAG_ORDER order.
     * They get ids 14 to 34.
     */
    private static final String[][] ACTIVITIES = {
            { // TECH
                "Write a program that solves a problem you keep running into",
                "Build a small website from scratch and put it online",
                "Figure out why an app keeps crashing and fix it"
            },
            { // DESIGN
                "Redraw a confusing form so people stop making mistakes on it",
                "Sketch several versions of a screen before picking one",
                "Watch people use an app and note where they get stuck"
            },
            { // DATA
                "Clean up a messy spreadsheet so the numbers can be trusted",
                "Work out whether a gap between two groups is real or just luck",
                "Turn a big table of numbers into a chart that tells a clear story"
            },
            { // BUSINESS
                "Pitch an idea to people who could pay for it",
                "Start something small of your own and run it",
                "Lead a team and keep a project on time and on budget"
            },
            { // SCIENCE
                "Design a test that would settle a disagreement about how something works",
                "Examine samples under a microscope and note how they differ",
                "Collect water or soil samples outdoors and test them"
            },
            { // ARTS
                "Read a long book closely and argue for your reading of it",
                "Argue an ethical question where both sides have a real case",
                "Interview people about their lives and write up what you learned"
            },
            { // HEALTH
                "Explain a treatment plan to someone who is anxious about it",
                "Measure how a body responds to exercise and interpret the results",
                "Teach a group how to eat or live more healthily"
            }
    };

    /** Every question, built once when the class loads. */
    private static final List<Item> ALL_ITEMS = buildAllItems();

    private static List<Item> buildAllItems() {
        List<Item> items = new ArrayList<>();

        // Subjects first: ids 0 to 13.
        int id = 0;
        for (String[] subject : SUBJECTS) {
            String name = subject[0];
            String tag = subject[1];
            items.add(new Item(id, Kind.SUBJECT, tag, name));
            id++;
        }

        // Then activities: ids 14 to 34, three for each tag.
        for (int t = 0; t < TAG_ORDER.length; t++) {
            String tag = TAG_ORDER[t];
            for (String sentence : ACTIVITIES[t]) {
                items.add(new Item(id, Kind.ACTIVITY, tag, sentence));
                id++;
            }
        }
        return items;
    }

    /** All 35 questions in id order. */
    public static List<Item> allItems() {
        return new ArrayList<>(ALL_ITEMS);
    }

    /** The question with this id, or null if there is none. */
    public static Item itemById(int id) {
        if (id < 0 || id >= TOTAL_ITEMS) {
            return null;
        }
        return ALL_ITEMS.get(id);
    }

    /** Every question (both kinds) that counts toward one tag. */
    public static List<Item> itemsForTag(String tag) {
        List<Item> result = new ArrayList<>();
        if (tag == null) {
            return result;
        }
        for (Item item : ALL_ITEMS) {
            if (item.tag.equals(tag)) {
                result.add(item);
            }
        }
        return result;
    }

    /** Every question of one kind, in id order. */
    public static List<Item> itemsOfKind(Kind kind) {
        List<Item> result = new ArrayList<>();
        for (Item item : ALL_ITEMS) {
            if (item.kind == kind) {
                result.add(item);
            }
        }
        return result;
    }

    /** The position of a tag in TAG_ORDER, or -1 if it is not a tag. */
    public static int tagIndex(String tag) {
        if (tag == null) {
            return -1;
        }
        for (int i = 0; i < TAG_ORDER.length; i++) {
            if (TAG_ORDER[i].equals(tag)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Splits the quiz into 5 pages of 7 questions.
     *
     * Pages 1 and 2 hold the subjects.
     * Pages 3 to 5 hold the activities, one for each tag per page.
     * Each activity page starts on a different tag so the pages do not all look the same.
     */
    public static List<List<Item>> pages() {
        List<List<Item>> pages = new ArrayList<>();

        // Subject pages.
        List<Item> subjects = itemsOfKind(Kind.SUBJECT);
        for (int page = 0; page < SUBJECT_PAGE_COUNT; page++) {
            List<Item> items = new ArrayList<>();
            int start = page * SUBJECTS_PER_PAGE;
            for (int i = start; i < start + SUBJECTS_PER_PAGE; i++) {
                items.add(subjects.get(i));
            }
            pages.add(items);
        }

        // Activity pages. Page p uses activity number p of every tag.
        for (int p = 0; p < ACTIVITIES_PER_TAG; p++) {
            List<Item> items = new ArrayList<>();
            for (int k = 0; k < TAG_COUNT; k++) {
                int tagNumber = (p + k) % TAG_COUNT;   // shift the starting tag on each page
                int id = SUBJECT_ITEM_COUNT + tagNumber * ACTIVITIES_PER_TAG + p;
                items.add(ALL_ITEMS.get(id));
            }
            pages.add(items);
        }
        return pages;
    }
}
